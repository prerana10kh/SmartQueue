package com.smartqueue.service;

import com.smartqueue.dto.QueueStatusResponse;
import com.smartqueue.dto.TokenHistoryResponse;
import com.smartqueue.dto.TokenRequest;
import com.smartqueue.dto.TokenResponse;
import com.smartqueue.exception.DuplicateTokenException;
import com.smartqueue.exception.InvalidQueueActionException;
import com.smartqueue.exception.ResourceNotFoundException;
import com.smartqueue.model.*;
import com.smartqueue.repository.CustomerRepository;
import com.smartqueue.repository.QueueSettingRepository;
import com.smartqueue.repository.QueueTokenRepository;
import com.smartqueue.repository.TokenHistoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Contains all core business logic for SmartQueue:
 * - Customer registration & duplicate active token prevention
 * - Virtual queue ordering & dynamic wait-time calculation
 * - Admin call-next, complete, and no-show (skip) workflows
 * - Smart rejoining with configurable rules and history tracking
 */
@Service
public class QueueService {

    private static final List<TokenStatus> ACTIVE_STATUSES = List.of(TokenStatus.WAITING, TokenStatus.SERVING);

    private final CustomerRepository customerRepository;
    private final QueueTokenRepository tokenRepository;
    private final TokenHistoryRepository historyRepository;
    private final QueueSettingRepository settingRepository;

    private final int defaultServiceMinutes;
    private final int maxRejoinAttempts;
    private final int rejoinOffsetPositions;

    public QueueService(
            CustomerRepository customerRepository,
            QueueTokenRepository tokenRepository,
            TokenHistoryRepository historyRepository,
            QueueSettingRepository settingRepository,
            @Value("${smartqueue.default-service-minutes:5}") int defaultServiceMinutes,
            @Value("${smartqueue.max-rejoin-attempts:2}") int maxRejoinAttempts,
            @Value("${smartqueue.rejoin-offset-positions:2}") int rejoinOffsetPositions) {
        this.customerRepository = customerRepository;
        this.tokenRepository = tokenRepository;
        this.historyRepository = historyRepository;
        this.settingRepository = settingRepository;
        this.defaultServiceMinutes = defaultServiceMinutes;
        this.maxRejoinAttempts = maxRejoinAttempts;
        this.rejoinOffsetPositions = rejoinOffsetPositions;
    }

    /**
     * Registers (or updates) a customer and issues a new digital queue token.
     * Prevents issuing duplicate active tokens to the same customer.
     */
    @Transactional
    public TokenResponse registerAndGenerateToken(TokenRequest request) {
        String normalizedPhone = normalizePhone(request.getPhone());

        Customer customer = customerRepository.findByPhone(normalizedPhone)
                .map(existing -> {
                    existing.setName(request.getName().trim());
                    if (request.getEmail() != null && !request.getEmail().isBlank()) {
                        existing.setEmail(request.getEmail().trim());
                    }
                    return customerRepository.save(existing);
                })
                .orElseGet(() -> customerRepository.save(new Customer(
                        request.getName().trim(),
                        normalizedPhone,
                        request.getEmail() != null ? request.getEmail().trim() : null
                )));

        Optional<QueueToken> existingActive = tokenRepository.findFirstByCustomerAndStatusIn(customer, ACTIVE_STATUSES);
        if (existingActive.isPresent()) {
            QueueToken active = existingActive.get();
            throw new DuplicateTokenException(
                    "You already have an active token (" + active.getTokenNumber() + ").",
                    active.getTokenNumber()
            );
        }

        List<QueueToken> waitingList = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.WAITING);
        int nextPosition = waitingList.size() + 1;

        QueueToken token = new QueueToken();
        token.setTokenNumber(generateNextTokenNumber());
        token.setCustomer(customer);
        token.setServiceType(
                request.getServiceType() != null && !request.getServiceType().isBlank()
                        ? request.getServiceType().trim()
                        : "General Service"
        );
        token.setStatus(TokenStatus.WAITING);
        token.setQueuePosition(nextPosition);
        token.setRejoinCount(0);

        QueueToken saved = tokenRepository.save(token);
        recalculateQueueMetrics();

        QueueToken refreshed = tokenRepository.findById(saved.getId()).orElse(saved);
        recordHistory(
                refreshed,
                "CREATED",
                TokenStatus.WAITING,
                "Token generated for " + customer.getName() + " at queue position #" + refreshed.getQueuePosition()
        );

        return toTokenResponse(refreshed);
    }

    /**
     * Retrieves a token by its token number (e.g., SQ-001).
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
        QueueToken token = tokenRepository.findFirstByCustomer_PhoneOrderByCreatedAtDesc(normalizedPhone)
                .orElseThrow(() -> new ResourceNotFoundException("No token found for phone number: " + phone));
        return toTokenResponse(token);
    }

    /**
     * Returns the complete live queue snapshot (currently serving, waiting, skipped, completed, metrics).
     */
    @Transactional(readOnly = true)
    public QueueStatusResponse getLiveQueueStatus() {
        QueueSetting setting = getOrCreateSetting();
        List<QueueToken> servingList = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.SERVING);
        List<QueueToken> waitingList = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.WAITING);
        List<QueueToken> skippedList = tokenRepository.findByStatusOrderByUpdatedAtDesc(TokenStatus.SKIPPED);
        List<QueueToken> completedList = tokenRepository.findByStatusOrderByUpdatedAtDesc(TokenStatus.COMPLETED);

        QueueStatusResponse response = new QueueStatusResponse();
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
     * Admin action: Calls the next waiting customer into SERVING status.
     * Ensures only one customer is served at a time.
     */
    @Transactional
    public TokenResponse callNextCustomer() {
        List<QueueToken> currentlyServing = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.SERVING);
        if (!currentlyServing.isEmpty()) {
            QueueToken current = currentlyServing.get(0);
            throw new InvalidQueueActionException(
                    "Token " + current.getTokenNumber() + " is currently being served. Complete or skip it first."
            );
        }

        List<QueueToken> waitingList = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.WAITING);
        if (waitingList.isEmpty()) {
            throw new InvalidQueueActionException("No customers are currently waiting in the queue.");
        }

        QueueToken next = waitingList.get(0);
        next.setStatus(TokenStatus.SERVING);
        next.setQueuePosition(null);
        next.setEstimatedWaitMinutes(0);
        next.setCalledAt(LocalDateTime.now());
        tokenRepository.save(next);

        recalculateQueueMetrics();
        recordHistory(next, "CALLED", TokenStatus.SERVING, "Called to counter for service");

        return toTokenResponse(next);
    }

    /**
     * Admin action: Marks the currently serving token as COMPLETED.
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

        recalculateQueueMetrics();
        recordHistory(token, "COMPLETED", TokenStatus.COMPLETED, "Service completed successfully");

        return toTokenResponse(token);
    }

    /**
     * Admin action: Marks a SERVING or WAITING customer as absent (SKIPPED).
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

        recalculateQueueMetrics();
        recordHistory(token, "SKIPPED", TokenStatus.SKIPPED, "Marked as absent / no-show by admin");

        return toTokenResponse(token);
    }

    /**
     * Smart Rejoining: Allows a SKIPPED customer to rejoin the queue while preserving token history.
     * Places the token at a fair offset (default: 2 positions behind front, or end of queue if shorter).
     */
    @Transactional
    public TokenResponse rejoinQueue(String tokenNumber) {
        QueueToken token = findTokenOrThrow(tokenNumber);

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

        Optional<QueueToken> otherActive = tokenRepository.findFirstByCustomerAndStatusIn(
                token.getCustomer(), ACTIVE_STATUSES
        );
        if (otherActive.isPresent()) {
            throw new DuplicateTokenException(
                    "Customer already has an active token: " + otherActive.get().getTokenNumber(),
                    otherActive.get().getTokenNumber()
            );
        }

        List<QueueToken> waitingList = new ArrayList<>(
                tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.WAITING)
        );

        int insertIndex = Math.min(rejoinOffsetPositions, waitingList.size());
        token.setStatus(TokenStatus.WAITING);
        token.setRejoinCount(token.getRejoinCount() + 1);
        waitingList.add(insertIndex, token);

        for (int i = 0; i < waitingList.size(); i++) {
            waitingList.get(i).setQueuePosition(i + 1);
        }
        tokenRepository.saveAll(waitingList);

        recalculateQueueMetrics();

        QueueToken refreshed = tokenRepository.findById(token.getId()).orElse(token);
        recordHistory(
                refreshed,
                "REJOINED",
                TokenStatus.WAITING,
                "Smart rejoin #" + refreshed.getRejoinCount() + " placed at position #" + refreshed.getQueuePosition()
        );

        return toTokenResponse(refreshed);
    }

    /**
     * Admin action: Updates average service duration and recalculates all waiting estimates immediately.
     */
    @Transactional
    public QueueStatusResponse updateAverageServiceDuration(int minutes) {
        QueueSetting setting = getOrCreateSetting();
        setting.setAverageServiceMinutes(minutes);
        settingRepository.save(setting);

        recalculateQueueMetrics();
        return getLiveQueueStatus();
    }

    /**
     * Returns lifecycle history for a specific token, or recent global history when tokenNumber is omitted.
     */
    @Transactional(readOnly = true)
    public List<TokenHistoryResponse> getTokenHistory(String tokenNumber) {
        List<TokenHistory> entries;
        if (tokenNumber != null && !tokenNumber.isBlank()) {
            QueueToken token = findTokenOrThrow(tokenNumber.trim());
            entries = historyRepository.findByTokenOrderByEventTimeDesc(token);
        } else {
            entries = historyRepository.findTop50ByOrderByEventTimeDesc();
        }
        return entries.stream().map(this::toHistoryResponse).toList();
    }

    /**
     * Recomputes sequential queue positions (1..N) and dynamic estimated waiting times
     * for all WAITING tokens whenever queue membership or service duration changes.
     */
    private void recalculateQueueMetrics() {
        QueueSetting setting = getOrCreateSetting();
        int avgMinutes = setting.getAverageServiceMinutes();
        boolean hasServing = !tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.SERVING).isEmpty();

        List<QueueToken> waitingTokens = tokenRepository.findByStatusOrderByQueuePositionAsc(TokenStatus.WAITING);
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

    private QueueToken findTokenOrThrow(String tokenNumber) {
        return tokenRepository.findByTokenNumberIgnoreCase(tokenNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Token not found: " + tokenNumber));
    }

    private String generateNextTokenNumber() {
        long nextNumber = tokenRepository.findTopByOrderByIdDesc()
                .map(t -> t.getId() + 1)
                .orElse(1L);
        return String.format("SQ-%03d", nextNumber);
    }

    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[\\s\\-]", "").trim();
    }

    private void recordHistory(QueueToken token, String action, TokenStatus statusAfter, String notes) {
        historyRepository.save(new TokenHistory(token, action, statusAfter, notes));
    }

    private TokenResponse toTokenResponse(QueueToken token) {
        TokenResponse dto = new TokenResponse();
        dto.setId(token.getId());
        dto.setTokenNumber(token.getTokenNumber());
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
                dto.setNotificationMessage("It's your turn now! Please proceed to the service counter.");
                dto.setNotificationLevel("SUCCESS");
            }
            case WAITING -> {
                int ahead = dto.getPeopleAhead();
                if (ahead == 0) {
                    dto.setNotificationMessage("You are next in line! Please be ready.");
                    dto.setNotificationLevel("WARNING");
                } else if (ahead == 1) {
                    dto.setNotificationMessage("Your turn is approaching soon — only 1 person ahead of you.");
                    dto.setNotificationLevel("WARNING");
                } else {
                    dto.setNotificationMessage(
                            "You are at position #" + dto.getQueuePosition() + ". Estimated wait: ~"
                                    + dto.getEstimatedWaitMinutes() + " min."
                    );
                    dto.setNotificationLevel("INFO");
                }
            }
            case SKIPPED -> {
                if (dto.isCanRejoin()) {
                    dto.setNotificationMessage("You missed your turn. Use Smart Rejoin to get back into the queue.");
                } else {
                    dto.setNotificationMessage("Token skipped and maximum rejoin attempts reached.");
                }
                dto.setNotificationLevel("DANGER");
            }
            case COMPLETED -> {
                dto.setNotificationMessage("Your service is complete. Thank you for visiting!");
                dto.setNotificationLevel("INFO");
            }
        }
    }

    private TokenHistoryResponse toHistoryResponse(TokenHistory history) {
        TokenHistoryResponse dto = new TokenHistoryResponse();
        dto.setId(history.getId());
        dto.setTokenNumber(history.getToken().getTokenNumber());
        dto.setCustomerName(history.getToken().getCustomer().getName());
        dto.setAction(history.getAction());
        dto.setStatusAfter(history.getStatusAfter());
        dto.setNotes(history.getNotes());
        dto.setEventTime(history.getEventTime());
        return dto;
    }
}

