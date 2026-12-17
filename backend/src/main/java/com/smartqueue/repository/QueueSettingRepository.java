package com.smartqueue.repository;

import com.smartqueue.model.QueueSetting;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for global queue configuration settings.
 */
public interface QueueSettingRepository extends JpaRepository<QueueSetting, Long> {
}

