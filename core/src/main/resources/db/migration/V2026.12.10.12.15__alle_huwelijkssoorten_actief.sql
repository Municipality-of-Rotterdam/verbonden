-- Maak alle drie de huwelijkssoorten (KLEIN, MIDDELGROOT en GROOT) standaard actief,
-- zodat burgers ze op de aanvraagpagina kunnen kiezen. V17 zette MIDDELGROOT en GROOT nog uit.
UPDATE huwelijkstypen
SET active = TRUE
WHERE soort IN ('KLEIN', 'MIDDELGROOT', 'GROOT');
