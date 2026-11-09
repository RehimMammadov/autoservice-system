CREATE TABLE billing_documents (
    id                BIGSERIAL PRIMARY KEY,
    kind              VARCHAR(20)    NOT NULL CHECK (kind IN ('ESTIMATE', 'INVOICE')),
    number            VARCHAR(30)    NOT NULL UNIQUE,
    visit_id          BIGINT         NOT NULL,
    inspection_id     BIGINT,
    status            VARCHAR(20)    NOT NULL
        CHECK (status IN ('ISSUED', 'UNPAID', 'PARTIALLY_PAID', 'PAID')),
    client_id         BIGINT,
    client_name       VARCHAR(100),
    client_phone      VARCHAR(20),
    client_email      VARCHAR(100),
    client_visits     BIGINT,
    plate_number      VARCHAR(12)    NOT NULL,
    vin               VARCHAR(17),
    car               VARCHAR(101),
    manufacture_year  INTEGER,
    mileage           INTEGER,
    fuel_type         VARCHAR(20),
    engine_volume     NUMERIC(3, 1),
    engine_power      INTEGER,
    complaint         VARCHAR(500),
    labor_rate        NUMERIC(10, 2) NOT NULL,
    labor_hours       NUMERIC(7, 2)  NOT NULL,
    labor_total       NUMERIC(12, 2) NOT NULL,
    parts_total       NUMERIC(12, 2) NOT NULL,
    total             NUMERIC(12, 2) NOT NULL,
    paid_amount       NUMERIC(12, 2) NOT NULL DEFAULT 0,
    currency          VARCHAR(3)     NOT NULL,
    issued_at         TIMESTAMPTZ    NOT NULL,
    paid_at           TIMESTAMPTZ,
    updated_at        TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uk_billing_documents_visit_kind UNIQUE (visit_id, kind),
    CONSTRAINT billing_documents_paid_within_total CHECK (paid_amount <= total)
);

CREATE TABLE billing_lines (
    document_id BIGINT         NOT NULL REFERENCES billing_documents (id) ON DELETE CASCADE,
    line_no     INTEGER        NOT NULL,
    type        VARCHAR(10)    NOT NULL CHECK (type IN ('WORK', 'PART')),
    reference   VARCHAR(30)    NOT NULL,
    description VARCHAR(150)   NOT NULL,
    details     VARCHAR(150),
    quantity    NUMERIC(7, 2)  NOT NULL,
    unit_price  NUMERIC(10, 2),
    amount      NUMERIC(12, 2) NOT NULL,
    charged     BOOLEAN        NOT NULL,
    note        VARCHAR(100),
    PRIMARY KEY (document_id, line_no)
);

CREATE TABLE payments (
    id          BIGSERIAL PRIMARY KEY,
    document_id BIGINT         NOT NULL REFERENCES billing_documents (id),
    amount      NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    method      VARCHAR(20)    NOT NULL CHECK (method IN ('CASH', 'CARD', 'TRANSFER')),
    paid_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_payments_document ON payments (document_id);

CREATE TABLE processed_commands (
    command_id   UUID PRIMARY KEY,
    command_type VARCHAR(100) NOT NULL,
    visit_id     BIGINT       NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
