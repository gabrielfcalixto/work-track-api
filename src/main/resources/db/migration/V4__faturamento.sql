CREATE TABLE invoice (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id             BIGINT         NOT NULL,
    reference_month       CHAR(7)        NOT NULL, -- 2026-11
    status                VARCHAR(20)    NOT NULL,
    total_hours           DECIMAL(10, 2) NOT NULL,
    amount                DECIMAL(14, 2) NOT NULL,
    iss_rate              DECIMAL(5, 4)  NOT NULL,
    iss_amount            DECIMAL(14, 2) NOT NULL,
    idempotency_key       VARCHAR(80),
    closed_at             DATETIME(6)    NOT NULL,
    closed_by             VARCHAR(100)   NOT NULL,
    nfse_number           VARCHAR(30),
    nfse_verification_code VARCHAR(60),
    nfse_url              VARCHAR(500),
    nfse_issued_at        DATETIME(6),
    nfse_error            VARCHAR(1000),
    sent_at               DATETIME(6),
    version               BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT fk_invoice_client FOREIGN KEY (client_id) REFERENCES gfc_clients (id),
    -- uma fatura por cliente por mês: é o banco que garante, não só o código
    CONSTRAINT uk_invoice_client_month UNIQUE (client_id, reference_month),
    CONSTRAINT uk_invoice_idempotency UNIQUE (idempotency_key)
);

CREATE INDEX idx_invoice_status ON invoice (status);
CREATE INDEX idx_invoice_month ON invoice (reference_month);

CREATE TABLE invoice_item (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id   BIGINT         NOT NULL,
    project_id   BIGINT         NOT NULL,
    project_name VARCHAR(255)   NOT NULL,
    hours        DECIMAL(10, 2) NOT NULL,
    hourly_rate  DECIMAL(12, 2) NOT NULL,
    amount       DECIMAL(14, 2) NOT NULL,
    CONSTRAINT fk_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id) ON DELETE CASCADE
);

-- Transactional outbox: o evento é gravado na mesma transação da fatura
-- e um relay publica no Kafka depois.
CREATE TABLE outbox_event (
    id             CHAR(36)     PRIMARY KEY,
    aggregate_type VARCHAR(40)  NOT NULL,
    aggregate_id   VARCHAR(40)  NOT NULL,
    event_type     VARCHAR(60)  NOT NULL,
    payload        TEXT         NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    published_at   DATETIME(6),
    attempts       INT          NOT NULL DEFAULT 0,
    last_error     VARCHAR(500)
);

CREATE INDEX idx_outbox_pending ON outbox_event (published_at, created_at);

-- Consumidor idempotente: o Kafka entrega "pelo menos uma vez",
-- então cada evento processado fica registrado aqui.
CREATE TABLE processed_event (
    event_id     CHAR(36)    NOT NULL,
    consumer     VARCHAR(60) NOT NULL,
    processed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (event_id, consumer)
);
