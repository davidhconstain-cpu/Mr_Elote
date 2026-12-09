-- DP-07: identidad de la instalación (código de equipo) y activaciones con código firmado.
CREATE TABLE install_identity (
    id          INTEGER PRIMARY KEY CHECK (id = 1),
    install_id  TEXT    NOT NULL,
    created_at  INTEGER NOT NULL
);

CREATE TABLE license_activation (
    license_id    TEXT    PRIMARY KEY,
    customer      TEXT    NOT NULL,
    plan          TEXT    NOT NULL,
    equipment     TEXT    NOT NULL,
    expires_at    INTEGER NOT NULL,
    activated_at  INTEGER NOT NULL,
    code          TEXT    NOT NULL
);
