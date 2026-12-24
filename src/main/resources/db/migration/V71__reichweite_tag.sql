CREATE TABLE reichweite_tag (
    vorteilsseite_id UUID NOT NULL,
    tag DATE NOT NULL,
    art VARCHAR(24) NOT NULL,
    anzahl BIGINT NOT NULL,
    CONSTRAINT pk_reichweite_tag PRIMARY KEY (vorteilsseite_id, tag, art),
    CONSTRAINT fk_reichweite_tag_vorteilsseite
        FOREIGN KEY (vorteilsseite_id) REFERENCES vorteilsseite (id) ON DELETE CASCADE,
    CONSTRAINT chk_reichweite_tag_art
        CHECK (art IN ('AUFRUF', 'AUFRUF_QR', 'BERATUNGSANFRAGE')),
    CONSTRAINT chk_reichweite_tag_anzahl CHECK (anzahl > 0)
);
