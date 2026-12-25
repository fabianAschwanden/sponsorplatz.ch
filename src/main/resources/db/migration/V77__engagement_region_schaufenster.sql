ALTER TABLE engagement
    ADD COLUMN schaufenster_freigegeben BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE engagement
    ADD COLUMN schaufenster_bringt_verein VARCHAR(280);

ALTER TABLE engagement
    ADD COLUMN schaufenster_bringt_sponsor VARCHAR(280);

ALTER TABLE engagement
    ADD COLUMN schaufenster_bringt_mitglieder VARCHAR(280);
