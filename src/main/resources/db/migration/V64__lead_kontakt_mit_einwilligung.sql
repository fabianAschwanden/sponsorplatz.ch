CREATE TABLE lead (
    id UUID PRIMARY KEY,
    besitzende_organisation_id UUID NOT NULL REFERENCES organisation(id),
    quelle VARCHAR(20) NOT NULL CHECK (quelle IN ('VORTEILSSEITE', 'ANLASS', 'EMPFEHLUNG')),
    bezug_art VARCHAR(40) NOT NULL,
    bezug_id UUID NOT NULL,
    vorname VARCHAR(80) NOT NULL,
    nachname VARCHAR(80) NOT NULL,
    telefon VARCHAR(40),
    email VARCHAR(254),
    einwilligung_id UUID NOT NULL REFERENCES einwilligung(id),
    erstellt_am TIMESTAMP WITH TIME ZONE NOT NULL,
    widerrufs_token_hash VARCHAR(64) NOT NULL UNIQUE,
    CHECK (
        (telefon IS NOT NULL AND TRIM(telefon) <> '')
        OR (email IS NOT NULL AND TRIM(email) <> '')
    )
);

CREATE INDEX idx_lead_besitzende_organisation_erstellt
    ON lead (besitzende_organisation_id, erstellt_am DESC);
