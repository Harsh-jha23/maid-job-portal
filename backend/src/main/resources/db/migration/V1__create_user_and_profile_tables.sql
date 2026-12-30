CREATE TABLE user_accounts (
    id BINARY(16) NOT NULL,
    phone_number VARCHAR(24) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    phone_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_user_accounts PRIMARY KEY (id),
    CONSTRAINT uk_user_accounts_phone_number UNIQUE (phone_number),
    INDEX idx_user_accounts_role_status (role, status)
) ENGINE=InnoDB;

CREATE TABLE worker_profiles (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    date_of_birth DATE NOT NULL,
    city VARCHAR(80) NOT NULL,
    locality VARCHAR(100) NOT NULL,
    preferred_salary_min DECIMAL(12, 2),
    preferred_salary_max DECIMAL(12, 2),
    skills_summary VARCHAR(1000),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_worker_profiles PRIMARY KEY (id),
    CONSTRAINT uk_worker_profiles_user_id UNIQUE (user_id),
    CONSTRAINT fk_worker_profiles_user
        FOREIGN KEY (user_id) REFERENCES user_accounts (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_worker_profiles_salary_range
        CHECK (preferred_salary_min IS NULL
            OR preferred_salary_max IS NULL
            OR preferred_salary_min <= preferred_salary_max),
    INDEX idx_worker_profiles_city_locality (city, locality)
) ENGINE=InnoDB;

CREATE TABLE employer_profiles (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    city VARCHAR(80) NOT NULL,
    locality VARCHAR(100) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_employer_profiles PRIMARY KEY (id),
    CONSTRAINT uk_employer_profiles_user_id UNIQUE (user_id),
    CONSTRAINT fk_employer_profiles_user
        FOREIGN KEY (user_id) REFERENCES user_accounts (id)
        ON DELETE CASCADE,
    INDEX idx_employer_profiles_city (city)
) ENGINE=InnoDB;
