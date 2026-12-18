package com.smartqueue.service;

import com.smartqueue.dto.*;
import com.smartqueue.exception.DuplicateTokenException;
import com.smartqueue.exception.InvalidQueueActionException;
import com.smartqueue.exception.ResourceNotFoundException;
import com.smartqueue.model.*;
import com.smartqueue.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Contains all core business logic for SmartQueue with independent doctor-wise queues:
 * - Doctor management (add doctors & list by specialization)
 * - Customer registration & duplicate active token prevention per doctor
 * - Independent queue ordering, token numbering & dynamic wait-time calculation per doctor
 * - Admin call-next, complete, and no-show (skip) workflows per doctor
 * - Smart rejoining within the same doctor's queue with full history preserved
 */
@Service
public class QueueService {

    private static final List<TokenStatus> ACTIVE_STATUSES = List.of(TokenStatus.WAITING, TokenStatus.SERVING);

    private final DoctorRepository doctorRepository;
    private final CustomerRepository customerRepository;
    private final QueueTokenRepository tokenRepository;
    private final TokenHistoryRepository historyRepository;
    private final QueueSettingRepository settingRepository;

    private final int defaultServiceMinutes;
    private final int maxRejoinAttempts;
    private final int rejoinOffsetPositions;

    public QueueService(
            DoctorRepository doctorRepository,
            CustomerRepository customerRepository,
            QueueTokenRepository tokenRepository,
            TokenHistoryRepository historyRepository,
            QueueSettingRepository settingRepository,
            @Value("${smartqueue.default-service-minutes:5}") int defaultServiceMinutes,
            @Value("${smartqueue.max-rejoin-attempts:2}") int maxRejoinAttempts,
            @Value("${smartqueue.rejoin-offset-positions:2}") int rejoinOffsetPositions) {
        this.doctorRepository = doctorRepository;
        this.customerRepository = customerRepository;
        this.tokenRepository = tokenRepository;
        this.historyRepository = historyRepository;
        this.settingRepository = settingRepository;
        this.defaultServiceMinutes = defaultServiceMinutes;
        this.maxRejoinAttempts = maxRejoinAttempts;
        this.rejoinOffsetPositions = rejoinOffsetPositions;
    }

    /**
     * Admin action: Adds a new doctor with name and specialization.
     */
    @Transactional
    public DoctorResponse addDoctor(DoctorRequest request) {
        String cleanName = request.getName().trim();
        String cleanSpec = request.getSpecialization().trim();

        Optional<Doctor> existing = doctorRepository.findByNameIgnoreCaseAndSpecializationIgnoreCase(
                cleanName, cleanSpec
        );
        if (existing.isPresent()) {
            throw new InvalidQueueActionException(
                    "Doctor " + cleanName + " (" + cleanSpec + ") already exists."
            );
        }

        Doctor saved = doctorRepository.save(new Doctor(cleanName, cleanSpec));
        return toDoctorResponse(saved);
    }

    /**
     * Returns all distinct doctor specializations available for patient selection.
     */
    @Transactional(readOnly = true)
    public List<String> getAllSpecializations() {
        return doctorRepository.findDistinctSpecializations();
    }

    /**
     * Returns all doctors, optionally filtered by specialization.
     */
    @Transactional(readOnly = true)
    public List<DoctorResponse> getDoctors(String specialization) {
        List<Doctor> doctors;
        if (specialization != null && !specialization.isBlank()) {
            doctors = doctorRepository.findBySpecializationIgnoreCaseOrderByNameAsc(specialization.trim());
        } else {
            doctors = doctorRepository.findAllByOrderByNameAsc();
        }
        return doctors.stream().map(this::toDoctorResponse).toList();
    }

    /**
     * Registers (or updates) a customer and issues a new digital token for the selected doctor.
     * Prevents issuing duplicate active tokens to the same customer for the same doctor.
     */
    @Transactional
    public TokenResponse registerAndGenerateToken(TokenRequest request) {
        Doctor doctor = findDoctorOrThrow(request.getDoctorId());
        String normalizedPhone = normalizePhone(request.getPhone());
        if (normalizedPhone.replaceAll("[^0-9]", "").length() < 7) {
            throw new InvalidQueueActionException("Please enter a valid phone number with at least 7 digits.");
        }
        String cleanEmail = (request.getEmail() != null && !request.getEmail().isBlank())
                ? request.getEmail().trim()
                : null;

        Customer customer = customerRepository.findByPhone(normalizedPhone)
                .map(existing -> {
                    existing.setName(request.getName().trim());
                    if (cleanEmail != null) {
                        existing.setEmail(cleanEmail);
                    }
                    return customerRepository.save(existing);
                })
                .orElseGet(() -> customerRepository.save(new Customer(
                        request.getName().trim(),
                        normalizedPhone,
                        cleanEmail
                )));

        Optional<QueueToken> existingActive = tokenRepository.findFirstByCustomerAndDoctorAndStatusIn(
                customer, doctor, ACTIVE_STATUSES
        );
        if (existingActive.isPresent()) {
            QueueToken active = existingActive.get();
            throw new DuplicateTokenException(
                    "You already have an active token (" + active.getTokenNumber() + ") for " + doctor.getName() + ".",
                    active.getTokenNumber()
            );
        }

        List<QueueToken> waitingList = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.WAITING
        );
        int nextPosition = waitingList.size() + 1;

        QueueToken token = new QueueToken();
        token.setTokenNumber(generateNextDoctorTokenNumber(doctor));
        token.setCustomer(customer);
        token.setDoctor(doctor);
        token.setServiceType(
                request.getServiceType() != null && !request.getServiceType().isBlank()
                        ? request.getServiceType().trim()
                        : doctor.getSpecialization()
        );
        token.setStatus(TokenStatus.WAITING);
        token.setQueuePosition(nextPosition);
        token.setRejoinCount(0);

        QueueToken saved = tokenRepository.save(token);
        recalculateQueueMetrics(doctor);

        QueueToken refreshed = tokenRepository.findById(saved.getId()).orElse(saved);
        recordHistory(
                refreshed,
                "CREATED",
                TokenStatus.WAITING,
                "Token generated for " + doctor.getName() + " (" + doctor.getSpecialization()
                        + ") at position #" + refreshed.getQueuePosition()
        );

        return toTokenResponse(refreshed);
    }

    /**
     * Retrieves a token by its token number (e.g., D1-001).
     */
    @Transactional(readOnly = true)
    public TokenResponse getTokenByNumber(String tokenNumber) {
        QueueToken token = findTokenOrThrow(tokenNumber);
        return toTokenResponse(token);
    }

    /**
     * Retrieves the latest token for a given customer phone number.
     */
    @Transactional(readOnly = true)
    public TokenResponse getLatestTokenByPhone(String phone) {
        String normalizedPhone = normalizePhone(phone);
        if (normalizedPhone.isBlank()) {
            throw new InvalidQueueActionException("Please enter a phone number.");
        }
        QueueToken token = tokenRepository.findFirstByCustomer_PhoneOrderByCreatedAtDescIdDesc(normalizedPhone)
                .orElseThrow(() -> new ResourceNotFoundException("No token found for phone number: " + phone));
        return toTokenResponse(token);
    }

    /**
     * Returns the live queue snapshot for a specific doctor (or the first available doctor if omitted).
     */
    @Transactional(readOnly = true)
    public QueueStatusResponse getLiveQueueStatus(Long doctorId) {
        QueueSetting setting = getOrCreateSetting();

        Doctor doctor;
        if (doctorId != null) {
            doctor = findDoctorOrThrow(doctorId);
        } else {
            List<Doctor> doctors = doctorRepository.findAllByOrderByNameAsc();
            if (doctors.isEmpty()) {
                QueueStatusResponse empty = new QueueStatusResponse();
                empty.setWaitingQueue(List.of());
                empty.setSkippedTokens(List.of());
                empty.setCompletedTokens(List.of());
                empty.setAverageServiceMinutes(setting.getAverageServiceMinutes());
                return empty;
            }
            doctor = doctors.get(0);
        }

        List<QueueToken> servingList = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.SERVING
        );
        List<QueueToken> waitingList = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.WAITING
        );
        List<QueueToken> skippedList = tokenRepository.findByDoctorAndStatusOrderByUpdatedAtDescIdDesc(
                doctor, TokenStatus.SKIPPED
        );
        List<QueueToken> completedList = tokenRepository.findByDoctorAndStatusOrderByUpdatedAtDescIdDesc(
                doctor, TokenStatus.COMPLETED
        );

        QueueStatusResponse response = new QueueStatusResponse();
        response.setDoctorId(doctor.getId());
        response.setDoctorName(doctor.getName());
        response.setSpecialization(doctor.getSpecialization());
        response.setCurrentlyServing(servingList.isEmpty() ? null : toTokenResponse(servingList.get(0)));
        response.setWaitingQueue(waitingList.stream().map(this::toTokenResponse).toList());
        response.setSkippedTokens(skippedList.stream().map(this::toTokenResponse).toList());
        response.setCompletedTokens(completedList.stream().map(this::toTokenResponse).toList());
        response.setTotalWaiting(waitingList.size());
        response.setTotalSkipped(skippedList.size());
        response.setTotalCompleted(completedList.size());
        response.setAverageServiceMinutes(setting.getAverageServiceMinutes());
        return response;
    }

    /**
     * Admin action: Calls the next waiting customer specifically in the selected doctor's queue.
     */
    @Transactional
    public TokenResponse callNextCustomer(Long doctorId) {
        Doctor doctor = findDoctorOrThrow(doctorId);

        List<QueueToken> currentlyServing = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.SERVING
        );
        if (!currentlyServing.isEmpty()) {
            QueueToken current = currentlyServing.get(0);
            throw new InvalidQueueActionException(
                    "Token " + current.getTokenNumber() + " is currently being served by "
                            + doctor.getName() + ". Complete or skip it first."
            );
        }

        List<QueueToken> waitingList = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.WAITING
        );
        if (waitingList.isEmpty()) {
            throw new InvalidQueueActionException(
                    "No patients are currently waiting for " + doctor.getName() + "."
            );
        }

        QueueToken next = waitingList.get(0);
        next.setStatus(TokenStatus.SERVING);
        next.setQueuePosition(null);
        next.setEstimatedWaitMinutes(0);
        next.setCalledAt(LocalDateTime.now());
        tokenRepository.save(next);

        recalculateQueueMetrics(doctor);
        recordHistory(next, "CALLED", TokenStatus.SERVING, "Called to consultation room for " + doctor.getName());

        return toTokenResponse(next);
    }

    /**
     * Admin action: Marks a SERVING token as COMPLETED and updates its doctor's queue wait times.
     */
    @Transactional
    public TokenResponse completeToken(String tokenNumber) {
        QueueToken token = findTokenOrThrow(tokenNumber);
        if (token.getStatus() != TokenStatus.SERVING) {
            throw new InvalidQueueActionException(
                    "Only a token with status SERVING can be completed. Current status: " + token.getStatus()
            );
        }

        token.setStatus(TokenStatus.COMPLETED);
        token.setQueuePosition(null);
        token.setEstimatedWaitMinutes(0);
        token.setCompletedAt(LocalDateTime.now());
        tokenRepository.save(token);

        recalculateQueueMetrics(token.getDoctor());
        recordHistory(
                token,
                "COMPLETED",
                TokenStatus.COMPLETED,
                "Consultation completed with " + token.getDoctor().getName()
        );

        return toTokenResponse(token);
    }

    /**
     * Admin action: Marks a SERVING or WAITING patient as absent (SKIPPED) in their doctor's queue.
     */
    @Transactional
    public TokenResponse skipToken(String tokenNumber) {
        QueueToken token = findTokenOrThrow(tokenNumber);
        if (token.getStatus() != TokenStatus.SERVING && token.getStatus() != TokenStatus.WAITING) {
            throw new InvalidQueueActionException(
                    "Only WAITING or SERVING tokens can be marked as no-show. Current status: " + token.getStatus()
            );
        }

        token.setStatus(TokenStatus.SKIPPED);
        token.setQueuePosition(null);
        token.setEstimatedWaitMinutes(0);
        tokenRepository.save(token);

        recalculateQueueMetrics(token.getDoctor());
        recordHistory(
                token,
                "SKIPPED",
                TokenStatus.SKIPPED,
                "Marked as absent / no-show in " + token.getDoctor().getName() + "'s queue"
        );

        return toTokenResponse(token);
    }

    /**
     * Smart Rejoining: Allows a SKIPPED patient to rejoin their original doctor's queue
     * while preserving token number and history.
     */
    @Transactional
    public TokenResponse rejoinQueue(String tokenNumber) {
        QueueToken token = findTokenOrThrow(tokenNumber);
        Doctor doctor = token.getDoctor();

        if (token.getStatus() != TokenStatus.SKIPPED) {
            throw new InvalidQueueActionException(
                    "Only skipped tokens can rejoin the queue. Current status: " + token.getStatus()
            );
        }

        if (!token.canRejoin(maxRejoinAttempts)) {
            throw new InvalidQueueActionException(
                    "Maximum rejoin limit (" + maxRejoinAttempts + ") reached for token " + token.getTokenNumber()
            );
        }

        Optional<QueueToken> otherActive = tokenRepository.findFirstByCustomerAndDoctorAndStatusIn(
                token.getCustomer(), doctor, ACTIVE_STATUSES
        );
        if (otherActive.isPresent()) {
            throw new DuplicateTokenException(
                    "Patient already has an active token for " + doctor.getName() + ": "
                            + otherActive.get().getTokenNumber(),
                    otherActive.get().getTokenNumber()
            );
        }

        List<QueueToken> waitingList = new ArrayList<>(
                tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(doctor, TokenStatus.WAITING)
        );

        int insertIndex = Math.min(rejoinOffsetPositions, waitingList.size());
        token.setStatus(TokenStatus.WAITING);
        token.setCalledAt(null);
        token.setRejoinCount(token.getRejoinCount() + 1);
        waitingList.add(insertIndex, token);

        for (int i = 0; i < waitingList.size(); i++) {
            waitingList.get(i).setQueuePosition(i + 1);
        }
        tokenRepository.saveAll(waitingList);

        recalculateQueueMetrics(doctor);

        QueueToken refreshed = tokenRepository.findById(token.getId()).orElse(token);
        recordHistory(
                refreshed,
                "REJOINED",
                TokenStatus.WAITING,
                "Smart rejoin #" + refreshed.getRejoinCount() + " in " + doctor.getName()
                        + "'s queue at position #" + refreshed.getQueuePosition()
        );

        return toTokenResponse(refreshed);
    }

    /**
     * Admin action: Updates average service duration and recalculates wait times for all doctors.
     */
    @Transactional
    public QueueStatusResponse updateAverageServiceDuration(int minutes, Long doctorId) {
        QueueSetting setting = getOrCreateSetting();
        setting.setAverageServiceMinutes(minutes);
        settingRepository.save(setting);

        for (Doctor doctor : doctorRepository.findAll()) {
            recalculateQueueMetrics(doctor);
        }
        return getLiveQueueStatus(doctorId);
    }

    /**
     * Returns lifecycle history for a specific token, or recent global history when tokenNumber is omitted.
     */
    @Transactional(readOnly = true)
    public List<TokenHistoryResponse> getTokenHistory(String tokenNumber) {
        List<TokenHistory> entries;
        if (tokenNumber != null && !tokenNumber.isBlank()) {
            QueueToken token = findTokenOrThrow(tokenNumber.trim());
            entries = historyRepository.findByTokenOrderByEventTimeDescIdDesc(token);
        } else {
            entries = historyRepository.findTop50ByOrderByEventTimeDescIdDesc();
        }
        return entries.stream().map(this::toHistoryResponse).toList();
    }

    /**
     * Recomputes sequential queue positions (1..N) and dynamic estimated waiting times
     * independently for a single doctor's waiting queue.
     */
    private void recalculateQueueMetrics(Doctor doctor) {
        QueueSetting setting = getOrCreateSetting();
        int avgMinutes = setting.getAverageServiceMinutes();
        boolean hasServing = !tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.SERVING
        ).isEmpty();

        List<QueueToken> waitingTokens = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.WAITING
        );
        for (int i = 0; i < waitingTokens.size(); i++) {
            QueueToken waiting = waitingTokens.get(i);
            int position = i + 1;
            int peopleAhead = i;
            int waitMinutes = (peopleAhead + (hasServing ? 1 : 0)) * avgMinutes;

            waiting.setQueuePosition(position);
            waiting.setEstimatedWaitMinutes(waitMinutes);
        }
        tokenRepository.saveAll(waitingTokens);
    }

    private QueueSetting getOrCreateSetting() {
        return settingRepository.findById(1L)
                .orElseGet(() -> settingRepository.save(new QueueSetting(defaultServiceMinutes)));
    }

    private Doctor findDoctorOrThrow(Long doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + doctorId));
    }

    private QueueToken findTokenOrThrow(String tokenNumber) {
        return tokenRepository.findByTokenNumberIgnoreCase(tokenNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Token not found: " + tokenNumber));
    }

    /**
     * Generates an independent sequential token number per doctor (e.g., D1-001, D2-001).
     */
    private String generateNextDoctorTokenNumber(Doctor doctor) {
        int seq = doctor.getNextTokenSequence();
        doctor.setNextTokenSequence(seq + 1);
        doctorRepository.save(doctor);
        return String.format("D%d-%03d", doctor.getId(), seq);
    }

    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[\\s\\-]", "").trim();
    }

    private void recordHistory(QueueToken token, String action, TokenStatus statusAfter, String notes) {
        historyRepository.save(new TokenHistory(token, action, statusAfter, notes));
    }

    private DoctorResponse toDoctorResponse(Doctor doctor) {
        DoctorResponse dto = new DoctorResponse();
        dto.setId(doctor.getId());
        dto.setName(doctor.getName());
        dto.setSpecialization(doctor.getSpecialization());
        dto.setWaitingCount(tokenRepository.countByDoctorAndStatus(doctor, TokenStatus.WAITING));

        List<QueueToken> serving = tokenRepository.findByDoctorAndStatusOrderByQueuePositionAsc(
                doctor, TokenStatus.SERVING
        );
        dto.setCurrentlyServingToken(serving.isEmpty() ? null : serving.get(0).getTokenNumber());
        return dto;
    }

    private TokenResponse toTokenResponse(QueueToken token) {
        TokenResponse dto = new TokenResponse();
        dto.setId(token.getId());
        dto.setTokenNumber(token.getTokenNumber());
        dto.setDoctorId(token.getDoctor().getId());
        dto.setDoctorName(token.getDoctor().getName());
        dto.setSpecialization(token.getDoctor().getSpecialization());
        dto.setCustomerName(token.getCustomer().getName());
        dto.setPhone(token.getCustomer().getPhone());
        dto.setEmail(token.getCustomer().getEmail());
        dto.setServiceType(token.getServiceType());
        dto.setStatus(token.getStatus());
        dto.setQueuePosition(token.getQueuePosition());
        dto.setPeopleAhead(token.getQueuePosition() != null ? Math.max(0, token.getQueuePosition() - 1) : 0);
        dto.setEstimatedWaitMinutes(token.getEstimatedWaitMinutes());
        dto.setRejoinCount(token.getRejoinCount());
        dto.setCanRejoin(token.canRejoin(maxRejoinAttempts));
        dto.setCreatedAt(token.getCreatedAt());
        dto.setCalledAt(token.getCalledAt());
        dto.setCompletedAt(token.getCompletedAt());

        applyTurnNotification(dto);
        return dto;
    }

    private void applyTurnNotification(TokenResponse dto) {
        switch (dto.getStatus()) {
            case SERVING -> {
                dto.setNotificationMessage(
                        "It's your turn now! Please proceed to " + dto.getDoctorName() + "."
                );
                dto.setNotificationLevel("SUCCESS");
            }
            case WAITING -> {
                int ahead = dto.getPeopleAhead();
                if (ahead == 0) {
                    dto.setNotificationMessage(
                            "You are next in line for " + dto.getDoctorName() + "! Please be ready."
                    );
                    dto.setNotificationLevel("WARNING");
                } else if (ahead == 1) {
                    dto.setNotificationMessage(
                            "Your turn with " + dto.getDoctorName()
                                    + " is approaching soon — only 1 patient ahead."
                    );
                    dto.setNotificationLevel("WARNING");
                } else {
                    dto.setNotificationMessage(
                            "You are at position #" + dto.getQueuePosition() + " for "
                                    + dto.getDoctorName() + ". Estimated wait: ~"
                                    + dto.getEstimatedWaitMinutes() + " min."
                    );
                    dto.setNotificationLevel("INFO");
                }
            }
            case SKIPPED -> {
                if (dto.isCanRejoin()) {
                    dto.setNotificationMessage(
                            "You missed your turn with " + dto.getDoctorName()
                                    + ". Use Smart Rejoin to get back into the queue."
                    );
                } else {
                    dto.setNotificationMessage("Token skipped and maximum rejoin attempts reached.");
                }
                dto.setNotificationLevel("DANGER");
            }
            case COMPLETED -> {
                dto.setNotificationMessage("Your consultation is complete. Thank you for visiting!");
                dto.setNotificationLevel("INFO");
            }
        }
    }

    private TokenHistoryResponse toHistoryResponse(TokenHistory history) {
        TokenHistoryResponse dto = new TokenHistoryResponse();
        dto.setId(history.getId());
        dto.setTokenNumber(history.getToken().getTokenNumber());
        dto.setDoctorName(history.getToken().getDoctor().getName());
        dto.setSpecialization(history.getToken().getDoctor().getSpecialization());
        dto.setCustomerName(history.getToken().getCustomer().getName());
        dto.setAction(history.getAction());
        dto.setStatusAfter(history.getStatusAfter());
        dto.setNotes(history.getNotes());
        dto.setEventTime(history.getEventTime());
        return dto;
    }
}
