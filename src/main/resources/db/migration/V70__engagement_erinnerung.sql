ALTER TABLE engagement ADD COLUMN erinnerung_gesendet_am TIMESTAMP;
ALTER TABLE engagement ADD COLUMN erinnerung_mail_gesendet_am TIMESTAMP;
ALTER TABLE engagement ADD COLUMN erinnerung_mail_sperre_token UUID;
ALTER TABLE engagement ADD COLUMN erinnerung_mail_sperre_bis TIMESTAMP;

CREATE INDEX idx_engagement_erinnerung_faellig
    ON engagement (laufzeit_bis, erinnerung_gesendet_am, erinnerung_mail_gesendet_am);
