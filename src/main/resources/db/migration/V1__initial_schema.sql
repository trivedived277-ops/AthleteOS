
-- AthleteOS
-- V1: Initial database architecture
-- MySQL 8.4

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles(id)
        ON DELETE RESTRICT
);

CREATE TABLE sports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE athletes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    sport_id BIGINT NOT NULL,
    experience_level VARCHAR(30) NOT NULL DEFAULT 'BEGINNER',
    bio VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    FOREIGN KEY (sport_id) REFERENCES sports(id)
        ON DELETE RESTRICT,
    CHECK (experience_level IN (
        'BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'PROFESSIONAL'
    ))
);

CREATE TABLE coaches (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    sport_id BIGINT NOT NULL,
    experience_years INT NOT NULL DEFAULT 0,
    specialization VARCHAR(150),
    bio VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    FOREIGN KEY (sport_id) REFERENCES sports(id)
        ON DELETE RESTRICT,
    CHECK (experience_years >= 0)
);

CREATE TABLE coach_athletes (
    coach_id BIGINT NOT NULL,
    athlete_id BIGINT NOT NULL,
    assigned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (coach_id, athlete_id),
    FOREIGN KEY (coach_id) REFERENCES coaches(id)
        ON DELETE CASCADE,
    FOREIGN KEY (athlete_id) REFERENCES athletes(id)
        ON DELETE CASCADE
);

CREATE TABLE training_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    athlete_id BIGINT NOT NULL,
    coach_id BIGINT,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    session_date DATETIME NOT NULL,
    duration_minutes INT NOT NULL,
    intensity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (athlete_id) REFERENCES athletes(id)
        ON DELETE CASCADE,
    FOREIGN KEY (coach_id) REFERENCES coaches(id)
        ON DELETE SET NULL,
    CHECK (duration_minutes > 0),
    CHECK (intensity IN ('LOW', 'MEDIUM', 'HIGH')),
    CHECK (status IN (
        'SCHEDULED', 'COMPLETED', 'CANCELLED'
    )),
    INDEX idx_training_athlete_date (athlete_id, session_date)
);

CREATE TABLE performance_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    athlete_id BIGINT NOT NULL,
    sport_id BIGINT NOT NULL,
    metric_name VARCHAR(100) NOT NULL,
    metric_value DECIMAL(12,4) NOT NULL,
    unit VARCHAR(30) NOT NULL,
    recorded_at DATETIME NOT NULL,
    notes VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (athlete_id) REFERENCES athletes(id)
        ON DELETE CASCADE,
    FOREIGN KEY (sport_id) REFERENCES sports(id)
        ON DELETE RESTRICT,
    INDEX idx_performance_history (
        athlete_id, sport_id, metric_name, recorded_at
    )
);

CREATE TABLE tournaments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sport_id BIGINT NOT NULL,
    created_by BIGINT,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    venue VARCHAR(255),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    registration_deadline DATETIME NOT NULL,
    max_participants INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UPCOMING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (sport_id) REFERENCES sports(id)
        ON DELETE RESTRICT,
    FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE SET NULL,
    CHECK (end_date >= start_date),
    CHECK (DATE(registration_deadline) <= start_date),
    CHECK (max_participants > 0),
    CHECK (status IN (
        'UPCOMING', 'ONGOING', 'COMPLETED', 'CANCELLED'
    )),
    INDEX idx_tournament_date (start_date, status)
);

CREATE TABLE registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tournament_id BIGINT NOT NULL,
    athlete_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    registered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tournament_id) REFERENCES tournaments(id)
        ON DELETE CASCADE,
    FOREIGN KEY (athlete_id) REFERENCES athletes(id)
        ON DELETE CASCADE,
    UNIQUE (tournament_id, athlete_id),
    CHECK (status IN (
        'PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'
    ))
);

CREATE TABLE results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_id BIGINT NOT NULL UNIQUE,
    score DECIMAL(12,4),
    ranking_position INT,
    remarks VARCHAR(500),
    recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (registration_id) REFERENCES registrations(id)
        ON DELETE CASCADE,
    CHECK (ranking_position IS NULL OR ranking_position > 0)
);

CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(100),
    resource_id BIGINT,
    outcome VARCHAR(20) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE SET NULL,
    CHECK (outcome IN ('SUCCESS', 'FAILURE')),
    INDEX idx_audit_date (created_at),
    INDEX idx_audit_user (user_id)
);

-- Initial application roles

INSERT INTO roles (name) VALUES
    ('ROLE_ATHLETE'),
    ('ROLE_COACH'),
    ('ROLE_ADMIN');

-- Initial supported sports

INSERT INTO sports (name, description) VALUES
    ('Football', 'Team-based competitive football'),
    ('Karate', 'Traditional martial arts and competition'),
    ('Cricket', 'Bat-and-ball team sport'),
    ('Basketball', 'Competitive basketball'),
    ('Athletics', 'Track and field events'),
    ('Badminton', 'Racket-based competitive sport'),
    ('Swimming', 'Competitive swimming'),
    ('Volleyball', 'Team-based volleyball'),
    ('Tennis', 'Competitive racket sport'),
    ('Cycling', 'Competitive and endurance cycling'),
    ('Weightlifting', 'Strength-based competitive sport'),
    ('General Fitness', 'Physical fitness and conditioning');
