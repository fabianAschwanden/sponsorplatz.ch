CREATE TABLE gegenleistung_typ (
    code VARCHAR(40) NOT NULL PRIMARY KEY,
    aktiv BOOLEAN NOT NULL,
    position INT NOT NULL,
    CONSTRAINT uq_gegenleistung_typ_position UNIQUE (position),
    CONSTRAINT chk_gegenleistung_typ_position CHECK (position >= 0)
);

INSERT INTO gegenleistung_typ (code, aktiv, position) VALUES
    ('stand', TRUE, 0),
    ('newsletter', TRUE, 1),
    ('schnuppertraining', TRUE, 2),
    ('qr-wettbewerb', TRUE, 3),
    ('kurzauftritt', TRUE, 4),
    ('mitgliedervorteil', TRUE, 5),
    ('trikot', FALSE, 6),
    ('bande', FALSE, 7),
    ('website', FALSE, 8),
    ('mitgliederversammlung', FALSE, 9);

CREATE TABLE gegenleistung (
    id UUID NOT NULL PRIMARY KEY,
    paket_id UUID NOT NULL,
    typ_code VARCHAR(40) NOT NULL,
    reichweite_personen INT NOT NULL,
    reichweite_text VARCHAR(200),
    verfuegbarkeit VARCHAR(200) NOT NULL,
    position INT NOT NULL,
    CONSTRAINT fk_gegenleistung_paket FOREIGN KEY (paket_id)
        REFERENCES sponsoring_paket (id) ON DELETE CASCADE,
    CONSTRAINT fk_gegenleistung_typ FOREIGN KEY (typ_code)
        REFERENCES gegenleistung_typ (code),
    CONSTRAINT chk_gegenleistung_reichweite CHECK (reichweite_personen > 0),
    CONSTRAINT chk_gegenleistung_position CHECK (position >= 0)
);

CREATE INDEX idx_gegenleistung_paket_position ON gegenleistung (paket_id, position);
