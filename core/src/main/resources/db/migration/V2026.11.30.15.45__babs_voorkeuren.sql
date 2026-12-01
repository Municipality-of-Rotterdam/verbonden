ALTER TABLE huwelijksdossiers ADD COLUMN eigen_trouwambtenaar BOOLEAN;
ALTER TABLE huwelijksdossiers ADD COLUMN voorkeur_babs_1 BIGINT REFERENCES babsen(id);
ALTER TABLE huwelijksdossiers ADD COLUMN voorkeur_babs_2 BIGINT REFERENCES babsen(id);
ALTER TABLE huwelijksdossiers ADD COLUMN voorkeur_babs_3 BIGINT REFERENCES babsen(id);
ALTER TABLE huwelijksdossiers ADD COLUMN toegewezen_babs BIGINT REFERENCES babsen(id);
ALTER TABLE huwelijksdossiers ADD COLUMN toegewezen_eigen_trouwambtenaar BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE huwelijksdossiers ADD COLUMN babs_versie BIGINT NOT NULL DEFAULT 0;
