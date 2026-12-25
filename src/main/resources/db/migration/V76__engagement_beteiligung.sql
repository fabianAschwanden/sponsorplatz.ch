CREATE TABLE engagement_beteiligung (
    id UUID NOT NULL PRIMARY KEY,
    engagement_id UUID NOT NULL,
    sponsor_org_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    betrag_chf NUMERIC(12, 2),
    eingeladen_am TIMESTAMP NOT NULL,
    entschieden_am TIMESTAMP,
    CONSTRAINT uq_engagement_beteiligung_sponsor UNIQUE (engagement_id, sponsor_org_id),
    CONSTRAINT fk_engagement_beteiligung_engagement FOREIGN KEY (engagement_id)
        REFERENCES engagement (id) ON DELETE CASCADE,
    CONSTRAINT fk_engagement_beteiligung_sponsor FOREIGN KEY (sponsor_org_id)
        REFERENCES organisation (id),
    CONSTRAINT chk_engagement_beteiligung_status CHECK (status IN ('ANGEFRAGT', 'ZUGESAGT', 'ABGELEHNT')),
    CONSTRAINT chk_engagement_beteiligung_betrag CHECK (betrag_chf IS NULL OR betrag_chf >= 0),
    CONSTRAINT chk_engagement_beteiligung_entscheid CHECK (
        (status = 'ANGEFRAGT' AND entschieden_am IS NULL)
        OR (status <> 'ANGEFRAGT' AND entschieden_am IS NOT NULL)
    )
);

CREATE INDEX idx_engagement_beteiligung_sponsor
    ON engagement_beteiligung (sponsor_org_id, status);

CREATE TABLE engagement_beteiligung_gegenleistung (
    id UUID NOT NULL PRIMARY KEY,
    beteiligung_id UUID NOT NULL,
    position INTEGER NOT NULL,
    typ_code VARCHAR(40) NOT NULL,
    aktiv BOOLEAN NOT NULL,
    reichweite_personen INTEGER NOT NULL,
    reichweite_text VARCHAR(200),
    verfuegbarkeit VARCHAR(200) NOT NULL,
    CONSTRAINT uq_engagement_beteiligung_gegenleistung_position UNIQUE (beteiligung_id, position),
    CONSTRAINT fk_engagement_beteiligung_gegenleistung_beteiligung FOREIGN KEY (beteiligung_id)
        REFERENCES engagement_beteiligung (id) ON DELETE CASCADE,
    CONSTRAINT chk_engagement_beteiligung_gegenleistung_position CHECK (position >= 0),
    CONSTRAINT chk_engagement_beteiligung_gegenleistung_reichweite CHECK (reichweite_personen > 0)
);
