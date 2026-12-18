package com.smartqueue.repository;

import com.smartqueue.model.Customer;
import com.smartqueue.model.Doctor;
import com.smartqueue.model.QueueToken;
import com.smartqueue.model.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for managing QueueToken entities per doctor.
 */
public interface QueueTokenRepository extends JpaRepository<QueueToken, Long> {

    Optional<QueueToken> findByTokenNumberIgnoreCase(String tokenNumber);

    Optional<QueueToken> findFirstByCustomerAndDoctorAndStatusIn(
            Customer customer, Doctor doctor, Collection<TokenStatus> statuses);

    Optional<QueueToken> findFirstByCustomer_PhoneOrderByCreatedAtDescIdDesc(String phone);

    List<QueueToken> findByDoctorAndStatusOrderByQueuePositionAsc(Doctor doctor, TokenStatus status);

    List<QueueToken> findByDoctorAndStatusOrderByUpdatedAtDescIdDesc(Doctor doctor, TokenStatus status);

    int countByDoctorAndStatus(Doctor doctor, TokenStatus status);
}
