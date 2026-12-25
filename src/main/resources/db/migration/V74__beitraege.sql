CREATE TABLE beitrag (
    id UUID NOT NULL PRIMARY KEY,
    vorteilsseite_id UUID NOT NULL,
    autor_organisation_id UUID NOT NULL,
    titel VARCHAR(120) NOT NULL,
    text TEXT NOT NULL,
    datum DATE NOT NULL,
    foto_id UUID,
    foto_alternativtext VARCHAR(500),
    erstellt_am TIMESTAMP WITH TIME ZONE NOT NULL,
    geaendert_am TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_beitrag_vorteilsseite FOREIGN KEY (vorteilsseite_id)
        REFERENCES vorteilsseite (id) ON DELETE CASCADE,
    CONSTRAINT fk_beitrag_autor_organisation FOREIGN KEY (autor_organisation_id)
        REFERENCES organisation (id) ON DELETE CASCADE,
    CONSTRAINT fk_beitrag_foto FOREIGN KEY (foto_id)
        REFERENCES medien_asset (id) ON DELETE SET NULL,
    CONSTRAINT chk_beitrag_titel CHECK (length(trim(titel)) BETWEEN 1 AND 120),
    CONSTRAINT chk_beitrag_text CHECK (length(trim(text)) BETWEEN 1 AND 1500),
    CONSTRAINT chk_beitrag_foto_alt CHECK (
        foto_id IS NULL OR (
            foto_alternativtext IS NOT NULL
            AND length(trim(foto_alternativtext)) BETWEEN 1 AND 500))
);

CREATE INDEX idx_beitrag_neueste
    ON beitrag (vorteilsseite_id, datum DESC, erstellt_am DESC);
