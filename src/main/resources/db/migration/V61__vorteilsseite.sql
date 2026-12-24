CREATE TABLE vorteilsseite (
    id UUID NOT NULL PRIMARY KEY,
    verein_id UUID NOT NULL,
    partner_id UUID NOT NULL,
    kurzlink VARCHAR(8) NOT NULL,
    partnerin_mit_namen BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL,
    freigabe_verein_am TIMESTAMP WITH TIME ZONE,
    freigabe_partner_am TIMESTAMP WITH TIME ZONE,
    einloesen_schritte TEXT,
    CONSTRAINT uq_vorteilsseite_kurzlink UNIQUE (kurzlink),
    CONSTRAINT fk_vorteilsseite_verein FOREIGN KEY (verein_id) REFERENCES organisation (id),
    CONSTRAINT fk_vorteilsseite_partner FOREIGN KEY (partner_id) REFERENCES organisation (id),
    CONSTRAINT chk_vorteilsseite_status CHECK (status IN ('ENTWURF', 'FREIGEGEBEN')),
    CONSTRAINT chk_vorteilsseite_freigaben CHECK (
        status <> 'FREIGEGEBEN' OR (freigabe_verein_am IS NOT NULL AND freigabe_partner_am IS NOT NULL))
);

CREATE TABLE vorteil (
    id UUID NOT NULL PRIMARY KEY,
    vorteilsseite_id UUID NOT NULL,
    art VARCHAR(32) NOT NULL,
    titel VARCHAR(160) NOT NULL,
    kurztext TEXT NOT NULL,
    zielgruppe VARCHAR(16) NOT NULL,
    hinweis_partnerin TEXT NOT NULL,
    hinweis_anderswo TEXT NOT NULL,
    gueltig_bis DATE,
    position INTEGER NOT NULL,
    CONSTRAINT fk_vorteil_vorteilsseite FOREIGN KEY (vorteilsseite_id) REFERENCES vorteilsseite (id),
    CONSTRAINT chk_vorteil_art CHECK (art IN (
        'RAHMENVERTRAG', 'GUTHABEN_BEITRAG', 'PARTNERBETRIEBE', 'AKTION', 'ANLASS')),
    CONSTRAINT chk_vorteil_zielgruppe CHECK (zielgruppe IN ('ALLE', 'VERSICHERTE')),
    CONSTRAINT chk_vorteil_position CHECK (position >= 0)
);

CREATE INDEX idx_vorteil_vorteilsseite_position ON vorteil (vorteilsseite_id, position);
