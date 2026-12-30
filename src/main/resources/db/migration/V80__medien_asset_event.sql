ALTER TABLE medien_asset DROP CONSTRAINT IF EXISTS chk_medien_entity_typ;

ALTER TABLE medien_asset ADD CONSTRAINT chk_medien_entity_typ
    CHECK (entity_typ IN ('PROJEKT', 'ORGANISATION', 'USER', 'EVENT'));
