ALTER TABLE pilot_anfrage
    ADD COLUMN herkunft VARCHAR(20);

ALTER TABLE pilot_anfrage
    ADD COLUMN herkunft_id VARCHAR(20);

CREATE UNIQUE INDEX idx_pilot_anfrage_herkunft_id
    ON pilot_anfrage (herkunft, herkunft_id);
