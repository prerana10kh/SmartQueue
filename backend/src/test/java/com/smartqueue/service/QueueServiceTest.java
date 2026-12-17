package com.smartqueue.service;

import com.smartqueue.dto.QueueStatusResponse;
import com.smartqueue.dto.TokenHistoryResponse;
import com.smartqueue.dto.TokenRequest;
import com.smartqueue.dto.TokenResponse;
import com.smartqueue.exception.DuplicateTokenException;
import com.smartqueue.exception.InvalidQueueActionException;
import com.smartqueue.model.TokenStatus;
import com.smartqueue.repository.CustomerRepository;
import com.smartqueue.repository.QueueSettingRepository;
import com.smartqueue.repository.QueueTokenRepository;
import com.smartqueue.repository.TokenHistoryRepository;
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
    private QueueSettingRepository settingRepository;

    @BeforeEach
    void cleanDatabase() {
        historyRepository.deleteAll();
        tokenRepository.deleteAll();
        customerRepository.deleteAll();
        settingRepository.deleteAll();
    }

    private TokenRequest makeRequest(String name, String phone, String service) {
        TokenRequest req = new TokenRequest();
        req.setName(name);
        req.setPhone(phone);
        req.setEmail(name.toLowerCase().replace(" ", "") + "@example.com");
        req.setServiceType(service);
        return req;
    }

    @Test
    void testRegistrationAndDuplicatePrevention() {
        TokenResponse first = queueService.registerAndGenerateToken(
                makeRequest("Alice", "9876543210", "Billing")
        );
        assertEquals(TokenStatus.WAITING, first.getStatus());
        assertEquals(1, first.getQueuePosition());
        assertEquals(0, first.getPeopleAhead());
        assertEquals(0, first.getEstimatedWaitMinutes());

        DuplicateTokenException ex = assertThrows(
                DuplicateTokenException.class,
                () -> queueService.registerAndGenerateToken(
                        makeRequest("Alice", "98765-43210", "Support")
                )
        );
        assertEquals(first.getTokenNumber(), ex.getExistingTokenNumber());
    }

    @Test
    void testDynamicWaitTimeAndDurationUpdate() {
        TokenResponse t1 = queueService.registerAndGenerateToken(makeRequest("A", "1111111111", "General"));
        TokenResponse t2 = queueService.registerAndGenerateToken(makeRequest("B", "2222222222", "General"));
        TokenResponse t3 = queueService.registerAndGenerateToken(makeRequest("C", "3333333333", "General"));

        assertEquals(0, t1.getEstimatedWaitMinutes());
        assertEquals(5, queueService.getTokenByNumber(t2.getTokenNumber()).getEstimatedWaitMinutes());
        assertEquals(10, queueService.getTokenByNumber(t3.getTokenNumber()).getEstimatedWaitMinutes());

        // Call t1 -> now t1 is SERVING, so t2 (next) has 5 min wait and t3 has 10 min wait
        queueService.callNextCustomer();
        assertEquals(1, queueService.getTokenByNumber(t2.getTokenNumber()).getQueuePosition());
        assertEquals(5, queueService.getTokenByNumber(t2.getTokenNumber()).getEstimatedWaitMinutes());
        assertEquals(10, queueService.getTokenByNumber(t3.getTokenNumber()).getEstimatedWaitMinutes());

        // Admin changes average service duration to 8 minutes -> wait times recalculate immediately
        QueueStatusResponse updated = queueService.updateAverageServiceDuration(8);
        assertEquals(8, updated.getAverageServiceMinutes());
        assertEquals(8, queueService.getTokenByNumber(t2.getTokenNumber()).getEstimatedWaitMinutes());
        assertEquals(16, queueService.getTokenByNumber(t3.getTokenNumber()).getEstimatedWaitMinutes());
    }

    @Test
    void testNoShowAndSmartRejoinRulesAndHistory() {
        TokenResponse t1 = queueService.registerAndGenerateToken(makeRequest("Alice", "1111111111", "General"));
        TokenResponse t2 = queueService.registerAndGenerateToken(makeRequest("Bob", "2222222222", "General"));
        TokenResponse t3 = queueService.registerAndGenerateToken(makeRequest("Charlie", "3333333333", "General"));
        TokenResponse t4 = queueService.registerAndGenerateToken(makeRequest("Diana", "4444444444", "General"));

        // Call Alice and mark her as no-show (SKIPPED)
        queueService.callNextCustomer();
        TokenResponse skipped = queueService.skipToken(t1.getTokenNumber());
        assertEquals(TokenStatus.SKIPPED, skipped.getStatus());
        assertTrue(skipped.isCanRejoin());

        // Smart rejoin places Alice 2 positions behind current front (after Bob & Charlie -> position #3, ahead of Diana)
        TokenResponse rejoined = queueService.rejoinQueue(t1.getTokenNumber());
        assertEquals(TokenStatus.WAITING, rejoined.getStatus());
        assertEquals(1, rejoined.getRejoinCount());
        assertEquals(3, rejoined.getQueuePosition());
        assertEquals(1, queueService.getTokenByNumber(t2.getTokenNumber()).getQueuePosition());
        assertEquals(2, queueService.getTokenByNumber(t3.getTokenNumber()).getQueuePosition());
        assertEquals(4, queueService.getTokenByNumber(t4.getTokenNumber()).getQueuePosition());

        // Skip and rejoin a second time (max = 2)
        queueService.skipToken(t1.getTokenNumber());
        TokenResponse rejoined2 = queueService.rejoinQueue(t1.getTokenNumber());
        assertEquals(2, rejoined2.getRejoinCount());

        // Skip a third time -> cannot rejoin anymore
        TokenResponse skipped3 = queueService.skipToken(t1.getTokenNumber());
        assertFalse(skipped3.isCanRejoin());
        assertThrows(InvalidQueueActionException.class, () -> queueService.rejoinQueue(t1.getTokenNumber()));

        // Verify original token history was maintained across all 7 events
        List<TokenHistoryResponse> history = queueService.getTokenHistory(t1.getTokenNumber());
        assertEquals(7, history.size());
    }
}
