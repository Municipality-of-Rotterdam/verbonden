-- Een handmatige betaalmutatie die een medewerker al bij een concept toevoegt (maatwerk), hoort bij de aanvraag: het
-- paar betaalt die mee bij het indienen. Bestaande mutaties zijn allemaal na het indienen toegevoegd.
ALTER TABLE betaalmutaties
    ADD COLUMN bij_aanvraag BOOLEAN NOT NULL DEFAULT FALSE;
