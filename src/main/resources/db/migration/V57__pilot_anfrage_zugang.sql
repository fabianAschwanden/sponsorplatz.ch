ALTER TABLE pilot_anfrage ADD COLUMN ablehnungsgrund VARCHAR(1000);

ALTER TABLE pilot_anfrage
    ADD COLUMN organisation_id UUID REFERENCES organisation (id);

CREATE INDEX idx_pilot_anfrage_status
    ON pilot_anfrage (status, eingereicht_am);
