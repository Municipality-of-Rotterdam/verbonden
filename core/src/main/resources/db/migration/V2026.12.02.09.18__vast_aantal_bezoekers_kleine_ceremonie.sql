DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_attribute
               WHERE attrelid = 'huwelijksdossiers'::regclass
                 AND attname = 'ceremonie_soort' AND NOT attisdropped) THEN
        UPDATE huwelijksdossiers
        SET aantal_bezoekers = CASE WHEN taal = 'ANDERS' THEN 5 ELSE 4 END
        WHERE ceremonie_soort = 'KLEIN' AND status = 'CONCEPT';
    ELSE
        UPDATE huwelijksdossiers d
        SET aantal_bezoekers = CASE WHEN d.taal = 'ANDERS' THEN 5 ELSE 4 END
        FROM huwelijkstypen h
        WHERE h.id = d.huwelijkstype_id AND h.soort = 'KLEIN' AND d.status = 'CONCEPT';
    END IF;
END $$;
