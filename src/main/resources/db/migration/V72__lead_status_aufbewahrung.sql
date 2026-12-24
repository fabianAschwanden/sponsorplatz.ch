ALTER TABLE lead
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'NEU'
        CHECK (status IN ('NEU', 'BERATUNG', 'KUNDE'));

ALTER TABLE lead
    ADD COLUMN status_geaendert_am TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP;

UPDATE lead
SET status_geaendert_am = erstellt_am;

CREATE INDEX idx_lead_status_erstellt_am
    ON lead (status, erstellt_am);
