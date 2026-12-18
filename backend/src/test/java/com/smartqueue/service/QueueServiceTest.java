package com.smartqueue.service;

import com.smartqueue.dto.*;
import com.smartqueue.exception.DuplicateTokenException;
import com.smartqueue.exception.InvalidQueueActionException;
import com.smartqueue.model.TokenStatus;
import com.smartqueue.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class QueueServiceTest {

    @Autowired
    private QueueService queueService;

    @Autowired
    private TokenHistoryRepository historyRepository;

    @Autowired
    private QueueTokenRepository tokenRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private QueueSettingRepository settingRepository;

    @BeforeEach
    void cleanDatabase() {
        historyRepository.deleteAll();
        tokenRepository.deleteAll();
        customerRepository.deleteAll();
        doctorRepository.deleteAll();
        settingRepository.deleteAll();
    }

    private DoctorResponse createDoctor(String name, String specialization) {
        DoctorRequest req = new DoctorRequest();
        req.setName(name);
        req.setSpecialization(specialization);
        return queueService.addDoctor(req);
    }

    private TokenRequest makeRequest(Long doctorId, String name, String phone) {
        TokenRequest req = new TokenRequest();
        req.setDoctorId(doctorId);
        req.setName(name);
        req.setPhone(phone);
        req.setEmail(name.toLowerCase().replace(" ", "") + "@example.com");
        return req;
    }

    @Test
    void testDoctorCreationSpecializationFilterAndDuplicatePrevention() {
        DoctorResponse cardio = createDoctor("Dr. Meera Nair", "Cardiology");
        DoctorResponse ortho = createDoctor("Dr. Vikram Rao", "Orthopedics");

        assertEquals(List.of("Cardiology", "Orthopedics"), queueService.getAllSpecializations());
        assertEquals(1, queueService.getDoctors("Cardiology").size());

        TokenResponse first = queueService.registerAndGenerateToken(
                makeRequest(cardio.getId(), "Alice", "9876543210")
        );
        assertEquals(TokenStatus.WAITING, first.getStatus());
        assertEquals(1, first.getQueuePosition());
        assertEquals("D" + cardio.getId() + "-001", first.getTokenNumber());

        // Same patient cannot get a duplicate active token for the same doctor
        DuplicateTokenException ex = assertThrows(
                DuplicateTokenException.class,
                () -> queueService.registerAndGenerateToken(
                        makeRequest(cardio.getId(), "Alice", "98765-43210")
                )
        );
        assertEquals(first.getTokenNumber(), ex.getExistingTokenNumber());

        // Same patient CAN join a different doctor's independent queue starting at -001
        TokenResponse orthoToken = queueService.registerAndGenerateToken(
                makeRequest(ortho.getId(), "Alice", "9876543210")
        );
        assertEquals(1, orthoToken.getQueuePosition());
        assertEquals("D" + ortho.getId() + "-001", orthoToken.getTokenNumber());
    }

    @Test
    void testIndependentDoctorQueuesAndDynamicWaitTime() {
        DoctorResponse doc1 = createDoctor("Dr. Meera Nair", "Cardiology");
        DoctorResponse doc2 = createDoctor("Dr. Arjun Mehta", "Dermatology");

        TokenResponse d1t1 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "A", "1111111111"));
        TokenResponse d1t2 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "B", "2222222222"));
        TokenResponse d2t1 = queueService.registerAndGenerateToken(makeRequest(doc2.getId(), "C", "3333333333"));

        // Independent numbering & positions
        assertEquals(1, d1t1.getQueuePosition());
        assertEquals(2, queueService.getTokenByNumber(d1t2.getTokenNumber()).getQueuePosition());
        assertEquals(1, d2t1.getQueuePosition());
        assertEquals(0, d2t1.getEstimatedWaitMinutes());

        // Calling next for doc1 does not affect doc2's queue, and both can serve simultaneously
        TokenResponse servingDoc1 = queueService.callNextCustomer(doc1.getId());
        TokenResponse servingDoc2 = queueService.callNextCustomer(doc2.getId());
        assertEquals(d1t1.getTokenNumber(), servingDoc1.getTokenNumber());
        assertEquals(d2t1.getTokenNumber(), servingDoc2.getTokenNumber());

        // Doc1's second patient is now position #1 with 5 min wait
        assertEquals(1, queueService.getTokenByNumber(d1t2.getTokenNumber()).getQueuePosition());
        assertEquals(5, queueService.getTokenByNumber(d1t2.getTokenNumber()).getEstimatedWaitMinutes());

        // Updating service duration recalculates waiting times
        QueueStatusResponse updated = queueService.updateAverageServiceDuration(8, doc1.getId());
        assertEquals(8, updated.getAverageServiceMinutes());
        assertEquals(8, queueService.getTokenByNumber(d1t2.getTokenNumber()).getEstimatedWaitMinutes());
    }

    @Test
    void testNoShowAndSmartRejoinWithinSameDoctorQueue() {
        DoctorResponse doc1 = createDoctor("Dr. Meera Nair", "Cardiology");
        DoctorResponse doc2 = createDoctor("Dr. Arjun Mehta", "Dermatology");

        TokenResponse t1 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "Alice", "1111111111"));
        TokenResponse t2 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "Bob", "2222222222"));
        TokenResponse t3 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "Charlie", "3333333333"));
        TokenResponse t4 = queueService.registerAndGenerateToken(makeRequest(doc1.getId(), "Diana", "4444444444"));
        // Separate doctor patient should remain untouched
        TokenResponse otherDoc = queueService.registerAndGenerateToken(makeRequest(doc2.getId(), "Zoe", "5555555555"));

        queueService.callNextCustomer(doc1.getId());
        TokenResponse skipped = queueService.skipToken(t1.getTokenNumber());
        assertEquals(TokenStatus.SKIPPED, skipped.getStatus());
        assertTrue(skipped.isCanRejoin());

        // Smart rejoin places Alice at position #3 within doc1's queue (ahead of Diana)
        TokenResponse rejoined = queueService.rejoinQueue(t1.getTokenNumber());
        assertEquals(TokenStatus.WAITING, rejoined.getStatus());
        assertEquals(1, rejoined.getRejoinCount());
        assertEquals(3, rejoined.getQueuePosition());
        assertEquals(1, queueService.getTokenByNumber(t2.getTokenNumber()).getQueuePosition());
        assertEquals(2, queueService.getTokenByNumber(t3.getTokenNumber()).getQueuePosition());
        assertEquals(4, queueService.getTokenByNumber(t4.getTokenNumber()).getQueuePosition());
        assertEquals(1, queueService.getTokenByNumber(otherDoc.getTokenNumber()).getQueuePosition());

        // Rejoin a second time (max = 2)
        queueService.skipToken(t1.getTokenNumber());
        TokenResponse rejoined2 = queueService.rejoinQueue(t1.getTokenNumber());
        assertEquals(2, rejoined2.getRejoinCount());

        // Third skip exceeds max rejoins
        TokenResponse skipped3 = queueService.skipToken(t1.getTokenNumber());
        assertFalse(skipped3.isCanRejoin());
        assertThrows(InvalidQueueActionException.class, () -> queueService.rejoinQueue(t1.getTokenNumber()));

        List<TokenHistoryResponse> history = queueService.getTokenHistory(t1.getTokenNumber());
        assertEquals(7, history.size());
        assertEquals("SKIPPED", history.get(0).getAction());
        assertEquals("CREATED", history.get(history.size() - 1).getAction());
    }

    @Test
    void testCompleteFlowPhoneLookupAndValidationGuards() {
        DoctorResponse doc = createDoctor("Dr. Meera Nair", "Cardiology");

        // Duplicate doctor with same name & specialization is rejected
        assertThrows(InvalidQueueActionException.class, () -> createDoctor("dr. meera nair", "cardiology"));

        // Phone with only hyphens/spaces (< 7 digits) is rejected
        TokenRequest invalidPhoneReq = makeRequest(doc.getId(), "Eve", "-------");
        assertThrows(InvalidQueueActionException.class, () -> queueService.registerAndGenerateToken(invalidPhoneReq));

        // Blank email is normalized to null
        TokenRequest blankEmailReq = makeRequest(doc.getId(), "Bob", "98765-43210");
        blankEmailReq.setEmail("   ");
        TokenResponse t1 = queueService.registerAndGenerateToken(blankEmailReq);
        assertNull(t1.getEmail());

        // Phone lookup normalizes formatting and finds the latest token
        TokenResponse byPhone = queueService.getLatestTokenByPhone("98765 43210");
        assertEquals(t1.getTokenNumber(), byPhone.getTokenNumber());

        // Call next -> Complete -> Verify queue cleared & history logged
        TokenResponse called = queueService.callNextCustomer(doc.getId());
        assertEquals(TokenStatus.SERVING, called.getStatus());

        TokenResponse completed = queueService.completeToken(called.getTokenNumber());
        assertEquals(TokenStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletedAt());

        QueueStatusResponse status = queueService.getLiveQueueStatus(doc.getId());
        assertNull(status.getCurrentlyServing());
        assertEquals(0, status.getTotalWaiting());
        assertEquals(1, status.getTotalCompleted());

        List<TokenHistoryResponse> history = queueService.getTokenHistory(t1.getTokenNumber());
        assertEquals(3, history.size());
        assertEquals("COMPLETED", history.get(0).getAction());
        assertEquals("CALLED", history.get(1).getAction());
        assertEquals("CREATED", history.get(2).getAction());
    }
}
