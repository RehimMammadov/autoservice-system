ALTER TABLE billing_documents
    ADD COLUMN bonus_points_spent  INTEGER NOT NULL DEFAULT 0 CHECK (bonus_points_spent >= 0),
    ADD COLUMN bonus_points_earned INTEGER CHECK (bonus_points_earned >= 0);

CREATE TABLE bonus_accounts (
    client_id    BIGINT      PRIMARY KEY,
    balance      INTEGER     NOT NULL DEFAULT 0 CHECK (balance >= 0),
    earned_total INTEGER     NOT NULL DEFAULT 0 CHECK (earned_total >= 0),
    spent_total  INTEGER     NOT NULL DEFAULT 0 CHECK (spent_total >= 0),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE bonus_transactions (
    id            BIGSERIAL    PRIMARY KEY,
    client_id     BIGINT       NOT NULL,
    document_id   BIGINT       REFERENCES billing_documents (id),
    operation     VARCHAR(10)  NOT NULL CHECK (operation IN ('EARNED', 'SPENT', 'RETURNED')),
    points        INTEGER      NOT NULL CHECK (points > 0),
    balance_after INTEGER      NOT NULL CHECK (balance_after >= 0),
    note          VARCHAR(200),
    created_by    VARCHAR(50)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_bonus_transactions_client ON bonus_transactions (client_id, created_at DESC, id DESC);
CREATE UNIQUE INDEX ux_bonus_transactions_earned ON bonus_transactions (document_id) WHERE operation = 'EARNED';

INSERT INTO bonus_transactions (client_id, document_id, operation, points, balance_after, note, created_by, created_at)
SELECT client_id,
       id,
       'EARNED',
       FLOOR(total)::INTEGER,
       (SUM(FLOOR(total)::INTEGER) OVER (PARTITION BY client_id ORDER BY COALESCE(paid_at, issued_at), id))::INTEGER,
       'Invoice ' || number || ' paid',
       'system',
       COALESCE(paid_at, issued_at)
FROM billing_documents
WHERE kind = 'INVOICE'
  AND status = 'PAID'
  AND client_id IS NOT NULL
  AND FLOOR(total) >= 1;

UPDATE billing_documents d
SET bonus_points_earned = t.points
FROM bonus_transactions t
WHERE t.document_id = d.id
  AND t.operation = 'EARNED';

UPDATE billing_documents
SET bonus_points_earned = 0
WHERE kind = 'INVOICE'
  AND status = 'PAID'
  AND bonus_points_earned IS NULL;

INSERT INTO bonus_accounts (client_id, balance, earned_total, spent_total, updated_at)
SELECT client_id, SUM(points), SUM(points), 0, MAX(created_at)
FROM bonus_transactions
GROUP BY client_id;
