CREATE TABLE IF NOT EXISTS app_user (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('learner', 'instructor', 'assistant', 'admin')),
    login_code VARCHAR(12) NOT NULL UNIQUE,
    pin_hash VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    failed_count INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITH TIME ZONE
);
CREATE SEQUENCE IF NOT EXISTS learner_code_sequence START WITH 0 MINVALUE 0 MAXVALUE 6759999;
CREATE TABLE IF NOT EXISTS instructor_link (
    instructor_id VARCHAR(36) REFERENCES app_user(id) ON DELETE CASCADE,
    learner_id VARCHAR(36) REFERENCES app_user(id) ON DELETE CASCADE,
    linked BOOLEAN NOT NULL DEFAULT TRUE,
    linked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    unlinked_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (instructor_id, learner_id)
);
CREATE TABLE IF NOT EXISTS assignment (
    id VARCHAR(36) PRIMARY KEY,
    instructor_id VARCHAR(36) NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    learner_id VARCHAR(36) NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    scenario_id VARCHAR(100) NOT NULL,
    scenario_title VARCHAR(200) NOT NULL,
    targets_json CLOB NOT NULL,
    target_labels_json CLOB NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('not_started','in_progress','aborted','completed','closed')),
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE IF NOT EXISTS practice_session (
    id VARCHAR(36) PRIMARY KEY,
    assignment_id VARCHAR(36) NOT NULL REFERENCES assignment(id) ON DELETE CASCADE,
    kind VARCHAR(20) NOT NULL CHECK (kind IN ('practice','review')),
    mode VARCHAR(20) NOT NULL CHECK (mode IN ('follow','solo')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('in_progress','aborted','completed')),
    original_session_id VARCHAR(36) REFERENCES practice_session(id),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE,
    steps_json CLOB NOT NULL DEFAULT '[]'
);
CREATE TABLE IF NOT EXISTS review_step (
    assignment_id VARCHAR(36) NOT NULL REFERENCES assignment(id) ON DELETE CASCADE,
    step_id VARCHAR(100) NOT NULL,
    label VARCHAR(100) NOT NULL,
    reasons_json CLOB NOT NULL,
    PRIMARY KEY (assignment_id, step_id)
);
