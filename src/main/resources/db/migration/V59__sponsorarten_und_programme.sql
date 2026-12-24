CREATE TABLE sponsor_profil (
    organisation_id UUID PRIMARY KEY REFERENCES organisation (id) ON DELETE CASCADE,
    sponsor_art VARCHAR(20) CHECK (sponsor_art IN ('AGENTUR', 'LOKALER_PARTNER', 'MARKE')),
    marke_id UUID REFERENCES organisation (id),
    marke_pilot_zugang BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_sponsor_profil_marke_nicht_selbst CHECK (
        marke_id IS NULL OR marke_id <> organisation_id
    )
);

CREATE TABLE sponsor_marktgebiet (
    organisation_id UUID NOT NULL REFERENCES sponsor_profil (organisation_id) ON DELETE CASCADE,
    region_id UUID NOT NULL REFERENCES region (id),
    PRIMARY KEY (organisation_id, region_id)
);

CREATE TABLE markenprogramm (
    id UUID PRIMARY KEY,
    marke_id UUID NOT NULL REFERENCES sponsor_profil (organisation_id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    beschreibung VARCHAR(1000),
    aktiv BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_markenprogramm_marke_aktiv ON markenprogramm (marke_id, aktiv);

CREATE TABLE sponsor_programm (
    sponsor_id UUID NOT NULL REFERENCES sponsor_profil (organisation_id) ON DELETE CASCADE,
    programm_id UUID NOT NULL REFERENCES markenprogramm (id) ON DELETE CASCADE,
    PRIMARY KEY (sponsor_id, programm_id)
);
