UPDATE huwelijksdossiers
SET aantal_bezoekers = CASE WHEN taal = 'ANDERS' THEN 5 ELSE 4 END
WHERE ceremonie_soort = 'KLEIN' AND status = 'CONCEPT';
