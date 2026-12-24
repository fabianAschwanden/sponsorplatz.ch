CREATE TABLE engagement (
    id UUID NOT NULL PRIMARY KEY,
    verein_org_id UUID NOT NULL,
    sponsor_org_id UUID NOT NULL,
    paket_id UUID NOT NULL,
    anfrage_id UUID NOT NULL,
    laufzeit_von DATE,
    laufzeit_bis DATE,
    betrag_chf NUMERIC(12, 2),
    status VARCHAR(30) NOT NULL,
    veroeffentlicht BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_engagement_anfrage UNIQUE (anfrage_id),
    CONSTRAINT fk_engagement_verein FOREIGN KEY (verein_org_id) REFERENCES organisation (id),
    CONSTRAINT fk_engagement_sponsor FOREIGN KEY (sponsor_org_id) REFERENCES organisation (id),
    CONSTRAINT fk_engagement_paket FOREIGN KEY (paket_id) REFERENCES sponsoring_paket (id),
    CONSTRAINT fk_engagement_anfrage FOREIGN KEY (anfrage_id) REFERENCES sponsoring_anfrage (id),
    CONSTRAINT chk_engagement_status CHECK (status IN ('ZUGESAGT')),
    CONSTRAINT chk_engagement_laufzeit CHECK (
        laufzeit_von IS NULL OR laufzeit_bis IS NULL OR laufzeit_bis >= laufzeit_von),
    CONSTRAINT chk_engagement_betrag CHECK (betrag_chf IS NULL OR betrag_chf >= 0),
    CONSTRAINT chk_engagement_partner CHECK (verein_org_id <> sponsor_org_id)
);

CREATE INDEX idx_engagement_verein ON engagement (verein_org_id, created_at);
CREATE INDEX idx_engagement_sponsor ON engagement (sponsor_org_id, created_at);
CREATE INDEX idx_engagement_veroeffentlicht ON engagement (veroeffentlicht, created_at);

CREATE TABLE engagement_gegenleistung (
    engagement_id UUID NOT NULL,
    position INTEGER NOT NULL,
    typ_code VARCHAR(40) NOT NULL,
    aktiv BOOLEAN NOT NULL,
    reichweite_personen INTEGER NOT NULL,
    reichweite_text VARCHAR(200),
    verfuegbarkeit VARCHAR(200) NOT NULL,
    CONSTRAINT pk_engagement_gegenleistung PRIMARY KEY (engagement_id, position),
    CONSTRAINT fk_engagement_gegenleistung_engagement FOREIGN KEY (engagement_id)
        REFERENCES engagement (id) ON DELETE CASCADE,
    CONSTRAINT chk_engagement_gegenleistung_position CHECK (position >= 0),
    CONSTRAINT chk_engagement_gegenleistung_reichweite CHECK (reichweite_personen > 0)
);

INSERT INTO engagement (
    id, verein_org_id, sponsor_org_id, paket_id, anfrage_id, laufzeit_von, laufzeit_bis,
    betrag_chf, status, veroeffentlicht, created_at, updated_at
)
SELECT a.id,
       CASE WHEN empfaenger.typ = 'VEREIN' THEN empfaenger.id ELSE anfragender.id END,
       CASE WHEN empfaenger.typ = 'VEREIN' THEN anfragender.id ELSE empfaenger.id END,
       a.paket_id,
       a.id,
       projekt.start_datum,
       projekt.end_datum,
       COALESCE(paket.preis_chf, a.wunsch_betrag_chf),
       'ZUGESAGT',
       TRUE,
       COALESCE(a.beantwortet_am, a.created_at),
       COALESCE(a.beantwortet_am, a.updated_at, a.created_at)
  FROM sponsoring_anfrage a
  JOIN sponsoring_paket paket ON paket.id = a.paket_id
  JOIN projekt ON projekt.id = paket.projekt_id
  JOIN organisation anfragender ON anfragender.id = a.anfragender_org_id
  JOIN organisation empfaenger ON empfaenger.id = a.empfaenger_org_id
 WHERE a.status = 'ANGENOMMEN'
   AND ((anfragender.typ = 'VEREIN' AND empfaenger.typ <> 'VEREIN')
     OR (empfaenger.typ = 'VEREIN' AND anfragender.typ <> 'VEREIN'))
   AND NOT EXISTS (
       SELECT 1 FROM engagement vorhanden WHERE vorhanden.anfrage_id = a.id
   );

INSERT INTO engagement_gegenleistung (
    engagement_id, position, typ_code, aktiv, reichweite_personen, reichweite_text, verfuegbarkeit
)
SELECT e.id,
       g.position,
       g.typ_code,
       t.aktiv,
       g.reichweite_personen,
       g.reichweite_text,
       g.verfuegbarkeit
  FROM engagement e
  JOIN gegenleistung g ON g.paket_id = e.paket_id
  JOIN gegenleistung_typ t ON t.code = g.typ_code
 WHERE NOT EXISTS (
       SELECT 1 FROM engagement_gegenleistung vorhanden
        WHERE vorhanden.engagement_id = e.id AND vorhanden.position = g.position
   );
