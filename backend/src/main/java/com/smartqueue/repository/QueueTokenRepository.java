package com.smartqueue.repository;

import com.smartqueue.model.Customer;
import com.smartqueue.model.QueueToken;
import com.smartqueue.model.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for managing QueueToken entities.
 */
public interface QueueTokenRepository extends JpaRepository<QueueToken, Long> {

    Optional<QueueToken> findByTokenNumberIgnoreCase(String tokenNumber);

    Optional<QueueToken> findFirstByCustomerAndStatusIn(Customer customer, Collection<TokenStatus> statuses);

    Optional<QueueToken> findFirstByCustomer_PhoneOrderByCreatedAtDesc(String phone);

    List<QueueToken> findByStatusOrderByQueuePositionAsc(TokenStatus status);

    List<QueueToken> findByStatusOrderByUpdatedAtDesc(TokenStatus status);

    List<QueueToken> findByStatusInOrderByUpdatedAtDesc(Collection<TokenStatus> statuses);

    Optional<QueueToken> findTopByOrderByIdDesc();
}

