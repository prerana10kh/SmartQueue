package com.smartqueue.repository;

import com.smartqueue.model.QueueToken;
import com.smartqueue.model.TokenHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for reading and storing token lifecycle events.
 */
public interface TokenHistoryRepository extends JpaRepository<TokenHistory, Long> {

    List<TokenHistory> findByTokenOrderByEventTimeDescIdDesc(QueueToken token);

    List<TokenHistory> findTop50ByOrderByEventTimeDescIdDesc();
}

