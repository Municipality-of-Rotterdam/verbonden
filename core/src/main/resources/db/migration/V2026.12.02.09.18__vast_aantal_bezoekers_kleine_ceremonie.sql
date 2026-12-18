UPDATE huwelijksdossiers d
SET aantal_bezoekers = CASE WHEN d.taal = 'ANDERS' THEN 5 ELSE 4 END
FROM huwelijkstypen h
WHERE h.id = d.huwelijkstype_id AND h.soort = 'KLEIN' AND d.status = 'CONCEPT';
