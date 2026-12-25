CREATE TABLE partnerbetrieb (
    id UUID NOT NULL PRIMARY KEY,
    vorteilsseite_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    ort VARCHAR(120) NOT NULL,
    vorteil VARCHAR(500) NOT NULL,
    link VARCHAR(2048),
    organisation_id UUID,
    CONSTRAINT fk_partnerbetrieb_vorteilsseite
        FOREIGN KEY (vorteilsseite_id) REFERENCES vorteilsseite (id) ON DELETE CASCADE,
    CONSTRAINT fk_partnerbetrieb_organisation
        FOREIGN KEY (organisation_id) REFERENCES organisation (id) ON DELETE SET NULL,
    CONSTRAINT chk_partnerbetrieb_link_https CHECK (link IS NULL OR link LIKE 'https://%')
);

CREATE INDEX idx_partnerbetrieb_vorteilsseite ON partnerbetrieb (vorteilsseite_id);
