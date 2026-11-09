CREATE TABLE spare_parts (
    id                BIGSERIAL PRIMARY KEY,
    part_number       VARCHAR(30)    NOT NULL UNIQUE,
    name              VARCHAR(100)   NOT NULL,
    price             NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    stock_quantity    INTEGER        NOT NULL CHECK (stock_quantity >= 0),
    reserved_quantity INTEGER        NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT spare_parts_reserved_within_stock CHECK (reserved_quantity <= stock_quantity)
);

CREATE TABLE reservations (
    id            BIGSERIAL PRIMARY KEY,
    visit_id      BIGINT      NOT NULL UNIQUE,
    inspection_id BIGINT,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('RESERVED', 'WAITING_PARTS')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE reservation_lines (
    reservation_id BIGINT         NOT NULL REFERENCES reservations (id) ON DELETE CASCADE,
    part_number    VARCHAR(30)    NOT NULL,
    part_name      VARCHAR(100)   NOT NULL,
    quantity       INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price     NUMERIC(10, 2),
    status         VARCHAR(20)    NOT NULL CHECK (status IN ('RESERVED', 'MISSING')),
    PRIMARY KEY (reservation_id, part_number)
);

CREATE INDEX idx_reservation_lines_part_number ON reservation_lines (part_number);
