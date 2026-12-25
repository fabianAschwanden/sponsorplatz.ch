ALTER TABLE event ADD COLUMN oeffentlich BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE event ADD COLUMN kurzlink VARCHAR(24);
ALTER TABLE event ADD COLUMN angebote_am_stand TEXT;
ALTER TABLE event ADD COLUMN engagement_id UUID REFERENCES engagement (id);
ALTER TABLE event ADD COLUMN wettbewerb_aktiv BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE event ADD COLUMN wettbewerb_gewinnnummer VARCHAR(12);
ALTER TABLE event ADD COLUMN wettbewerb_gezogen_am TIMESTAMP WITH TIME ZONE;

ALTER TABLE event
    ADD CONSTRAINT uq_event_kurzlink UNIQUE (kurzlink);

CREATE TABLE event_teilnahme (
    event_id UUID NOT NULL REFERENCES event (id) ON DELETE CASCADE,
    losnummer VARCHAR(12) NOT NULL,
    erstellt_am TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_event_teilnahme PRIMARY KEY (event_id, losnummer),
    CONSTRAINT chk_event_teilnahme_losnummer CHECK (CHAR_LENGTH(losnummer) = 12)
);
