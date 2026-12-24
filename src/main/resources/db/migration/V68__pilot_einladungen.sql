ALTER TABLE pilot_anfrage
    ADD COLUMN eingeladen_von_sponsor_org_id UUID;

ALTER TABLE pilot_anfrage
    ADD CONSTRAINT fk_pilot_anfrage_einladender_sponsor
        FOREIGN KEY (eingeladen_von_sponsor_org_id) REFERENCES organisation (id);

CREATE INDEX idx_pilot_anfrage_einladender_sponsor
    ON pilot_anfrage (eingeladen_von_sponsor_org_id);

CREATE TABLE pilot_einladung (
    id UUID NOT NULL PRIMARY KEY,
    sponsor_organisation_id UUID NOT NULL,
    vereins_name VARCHAR(150) NOT NULL,
    email VARCHAR(254),
    nachricht VARCHAR(300),
    token_hash VARCHAR(64),
    erstellt_am TIMESTAMP WITH TIME ZONE NOT NULL,
    gueltig_bis TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    pilot_anfrage_id UUID,
    CONSTRAINT fk_pilot_einladung_sponsor
        FOREIGN KEY (sponsor_organisation_id) REFERENCES organisation (id),
    CONSTRAINT fk_pilot_einladung_pilot_anfrage
        FOREIGN KEY (pilot_anfrage_id) REFERENCES pilot_anfrage (id),
    CONSTRAINT uq_pilot_einladung_token_hash UNIQUE (token_hash),
    CONSTRAINT uq_pilot_einladung_sponsor_email UNIQUE (sponsor_organisation_id, email),
    CONSTRAINT uq_pilot_einladung_pilot_anfrage UNIQUE (pilot_anfrage_id),
    CONSTRAINT chk_pilot_einladung_status
        CHECK (status IN ('OFFEN', 'ANGENOMMEN', 'ABGELAUFEN', 'ZURUECKGEZOGEN'))
);

CREATE INDEX idx_pilot_einladung_sponsor_erstellt
    ON pilot_einladung (sponsor_organisation_id, erstellt_am);

CREATE INDEX idx_pilot_einladung_ablauf
    ON pilot_einladung (status, gueltig_bis);
