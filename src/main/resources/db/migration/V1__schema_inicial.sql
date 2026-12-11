-- Schema que antes era gerado pelo Hibernate (ddl-auto=update).
-- A partir daqui toda mudança de banco passa por migration.

CREATE TABLE gfc_user (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                 VARCHAR(255) NOT NULL,
    login                VARCHAR(100) NOT NULL,
    password             VARCHAR(255),
    email                VARCHAR(255) NOT NULL,
    role                 VARCHAR(20)  NOT NULL,
    join_date            DATE         NOT NULL,
    ultimo_login         DATETIME(6),
    reset_password_code  VARCHAR(255),
    code_expiration_date DATETIME(6),
    CONSTRAINT uk_user_login UNIQUE (login),
    CONSTRAINT uk_user_email UNIQUE (email)
);

CREATE TABLE gfc_clients (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(255) NOT NULL,
    cnpj         VARCHAR(18),
    razao_social VARCHAR(255),
    cpf          VARCHAR(14),
    email        VARCHAR(255) NOT NULL,
    phone        VARCHAR(30)  NOT NULL,
    address      VARCHAR(255),
    CONSTRAINT uk_client_cnpj UNIQUE (cnpj),
    CONSTRAINT uk_client_cpf UNIQUE (cpf)
);

CREATE TABLE gfc_projects (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    hours       FLOAT        NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    manager_id  BIGINT       NOT NULL,
    client_id   BIGINT       NOT NULL,
    start_date  DATE         NOT NULL,
    deadline    DATE         NOT NULL,
    CONSTRAINT fk_project_manager FOREIGN KEY (manager_id) REFERENCES gfc_user (id),
    CONSTRAINT fk_project_client FOREIGN KEY (client_id) REFERENCES gfc_clients (id)
);

CREATE TABLE project_team (
    project_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    PRIMARY KEY (project_id, user_id),
    CONSTRAINT fk_team_project FOREIGN KEY (project_id) REFERENCES gfc_projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_team_user FOREIGN KEY (user_id) REFERENCES gfc_user (id) ON DELETE CASCADE
);

CREATE TABLE gfc_task (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(255) NOT NULL,
    description     VARCHAR(1000) NOT NULL,
    estimated_hours DOUBLE       NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    priority        VARCHAR(10)  NOT NULL,
    total_hours     DOUBLE       NOT NULL DEFAULT 0,
    project_id      BIGINT       NOT NULL,
    start_date      DATE         NOT NULL,
    deadline        DATE         NOT NULL,
    CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES gfc_projects (id) ON DELETE CASCADE
);

CREATE TABLE gfc_task_user (
    task_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, user_id),
    CONSTRAINT fk_task_user_task FOREIGN KEY (task_id) REFERENCES gfc_task (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_user_user FOREIGN KEY (user_id) REFERENCES gfc_user (id) ON DELETE CASCADE
);

CREATE TABLE gfc_time_entry (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id     BIGINT       NOT NULL,
    user_id     BIGINT       NOT NULL,
    description VARCHAR(1000) NOT NULL,
    entry_date  DATE         NOT NULL,
    start_time  TIME         NOT NULL,
    end_time    TIME         NOT NULL,
    total_hours DOUBLE,
    CONSTRAINT fk_entry_task FOREIGN KEY (task_id) REFERENCES gfc_task (id) ON DELETE CASCADE,
    CONSTRAINT fk_entry_user FOREIGN KEY (user_id) REFERENCES gfc_user (id) ON DELETE CASCADE
);

CREATE INDEX idx_entry_user_date ON gfc_time_entry (user_id, entry_date);
CREATE INDEX idx_entry_date ON gfc_time_entry (entry_date);
