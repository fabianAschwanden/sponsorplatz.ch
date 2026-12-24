ALTER TABLE organisation
    ADD COLUMN sportart VARCHAR(50);

ALTER TABLE organisation
    ADD COLUMN mitgliederzahl INTEGER;

ALTER TABLE organisation
    ADD CONSTRAINT chk_organisation_mitgliederzahl_positiv
        CHECK (mitgliederzahl IS NULL OR mitgliederzahl > 0);
