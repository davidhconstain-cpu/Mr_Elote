-- Cierre de caja por turnos. Los totales se congelan al cerrar (no cambian aunque luego se revisen pagos).
CREATE TABLE cash_shift (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    cashier            TEXT    NOT NULL,
    opened_at          INTEGER NOT NULL,
    opened_by          TEXT    NOT NULL,
    closed_at          INTEGER,
    closed_by          TEXT,
    declared_total     INTEGER,
    confirmed_total    INTEGER,
    confirmed_count    INTEGER,
    unconfirmed_total  INTEGER,
    unconfirmed_count  INTEGER,
    note               TEXT
);

CREATE INDEX ix_cash_shift_closed ON cash_shift(closed_at);
