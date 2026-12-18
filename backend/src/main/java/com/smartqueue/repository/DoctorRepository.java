package com.smartqueue.repository;

import com.smartqueue.model.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for managing Doctor entities.
 */
public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    List<Doctor> findAllByOrderByNameAsc();

    List<Doctor> findBySpecializationIgnoreCaseOrderByNameAsc(String specialization);

    Optional<Doctor> findByNameIgnoreCaseAndSpecializationIgnoreCase(String name, String specialization);

    @Query("SELECT DISTINCT d.specialization FROM Doctor d ORDER BY d.specialization ASC")
    List<String> findDistinctSpecializations();
}

