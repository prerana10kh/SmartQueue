-- SmartQueue MySQL Database Setup Script
-- Note: Spring Boot also creates the database and tables automatically on startup.

CREATE DATABASE IF NOT EXISTS smartqueue_db;
USE smartqueue_db;

CREATE TABLE IF NOT EXISTS doctors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    specialization VARCHAR(100) NOT NULL,
    next_token_sequence INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS customers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(120),
    created_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS queue_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    token_number VARCHAR(20) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    service_type VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL,
    queue_position INT NULL,
    estimated_wait_minutes INT NOT NULL DEFAULT 0,
    rejoin_count INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    called_at DATETIME NULL,
    completed_at DATETIME NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT fk_token_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_token_doctor FOREIGN KEY (doctor_id) REFERENCES doctors(id)
);

CREATE TABLE IF NOT EXISTS token_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    token_id BIGINT NOT NULL,
    action VARCHAR(30) NOT NULL,
    status_after VARCHAR(20) NOT NULL,
    notes VARCHAR(255) NOT NULL,
    event_time DATETIME NOT NULL,
    CONSTRAINT fk_history_token FOREIGN KEY (token_id) REFERENCES queue_tokens(id)
);

CREATE TABLE IF NOT EXISTS queue_settings (
    id BIGINT PRIMARY KEY,
    average_service_minutes INT NOT NULL DEFAULT 5,
    updated_at DATETIME NOT NULL
);
