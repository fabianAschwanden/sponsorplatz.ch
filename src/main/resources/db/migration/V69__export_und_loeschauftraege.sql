CREATE TABLE organisations_loeschauftrag (
    id UUID NOT NULL PRIMARY KEY,
    organisation_id UUID NOT NULL REFERENCES organisation (id),
    status VARCHAR(20) NOT NULL,
    angefordert_am TIMESTAMP WITH TIME ZONE NOT NULL,
    ausgefuehrt_am TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_organisations_loeschauftrag_status
        CHECK (status IN ('OFFEN', 'AUSGEFUEHRT'))
);

CREATE INDEX idx_organisations_loeschauftrag_status
    ON organisations_loeschauftrag (status, angefordert_am);
