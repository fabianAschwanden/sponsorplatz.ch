CREATE TABLE paket_entwurf (
    id UUID NOT NULL PRIMARY KEY,
    pilot_anfrage_id UUID NOT NULL,
    organisation_id UUID NOT NULL,
    paketname VARCHAR(120),
    gegenleistungen VARCHAR(1000),
    status VARCHAR(20) NOT NULL,
    erstellt_am TIMESTAMP WITH TIME ZONE NOT NULL,
    uebernommen_am TIMESTAMP WITH TIME ZONE,
    verworfen_am TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_paket_entwurf_pilot_anfrage UNIQUE (pilot_anfrage_id),
    CONSTRAINT fk_paket_entwurf_pilot_anfrage FOREIGN KEY (pilot_anfrage_id)
        REFERENCES pilot_anfrage (id) ON DELETE RESTRICT,
    CONSTRAINT fk_paket_entwurf_organisation FOREIGN KEY (organisation_id)
        REFERENCES organisation (id) ON DELETE CASCADE,
    CONSTRAINT chk_paket_entwurf_status CHECK (status IN ('BEREIT', 'UEBERNOMMEN', 'VERWORFEN'))
);

CREATE INDEX idx_paket_entwurf_organisation_status
    ON paket_entwurf (organisation_id, status, erstellt_am);
