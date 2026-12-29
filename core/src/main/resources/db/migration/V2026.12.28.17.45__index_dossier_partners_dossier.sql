-- De partners worden per dossier opgezocht, onder andere voor de trouwlijst
CREATE INDEX dossier_partners_dossier_id_idx ON dossier_partners (dossier_id);
