-- V53: slug legible para las URLs de rutas (el UUID interno no cambia).
-- Se puede correr varias veces: crea la columna y el indice solo si faltan y recalcula los slugs oficiales.
--   Oficiales: rupi-<curso>-<grado> (ej. rupi-matematica-2)
--   Si un curso+grado tiene varias rutas oficiales, la mas antigua (creado_en, luego codigo) se queda con
--   rupi-<curso>-<grado> y las demas con rupi-<curso>-<grado>-<fin del codigo> (ej. rupi-matematica-2-geom).
--   Comunidad/docentes: se rellenan despues con scripts/backfill_slugs_comunidad.py.

-- 1) Columna slug (solo si no existe)
SET @existe_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'aprendizaje_ruta' AND COLUMN_NAME = 'slug');
SET @sql = IF(@existe_col = 0,
    'ALTER TABLE aprendizaje_ruta ADD COLUMN slug VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER codigo',
    'SELECT ''columna slug ya existe''');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) Limpiar slugs oficiales anteriores para recalcularlos sin choques intermedios
UPDATE aprendizaje_ruta
SET slug = NULL
WHERE codigo REGEXP '^(MAT|COM|CYT|ART|SOC)-[1-6]P-';

-- 3) Slugs oficiales (deterministas, sin duplicados)
UPDATE aprendizaje_ruta r
JOIN (
    SELECT id,
           CONCAT('rupi-',
                  CASE SUBSTRING(codigo, 1, 3)
                      WHEN 'MAT' THEN 'matematica'
                      WHEN 'COM' THEN 'comunicacion'
                      WHEN 'CYT' THEN 'ciencia-tecnologia'
                      WHEN 'ART' THEN 'arte'
                      WHEN 'SOC' THEN 'sociales'
                  END,
                  '-', SUBSTRING(codigo, 5, 1)) AS base,
           TRIM(BOTH '-' FROM REGEXP_REPLACE(LOWER(SUBSTRING(codigo, 7)), '[^a-z0-9]+', '-')) AS cola,
           ROW_NUMBER() OVER (PARTITION BY SUBSTRING(codigo, 1, 3), SUBSTRING(codigo, 5, 1)
                              ORDER BY creado_en, codigo) AS orden
    FROM aprendizaje_ruta
    WHERE codigo REGEXP '^(MAT|COM|CYT|ART|SOC)-[1-6]P-'
) o ON o.id = r.id
SET r.slug = IF(o.orden = 1, o.base, CONCAT(o.base, '-', COALESCE(NULLIF(o.cola, ''), CAST(o.orden AS CHAR))));

-- 4) Indice unico al final (solo si no existe)
SET @existe_idx = (SELECT COUNT(*) FROM information_schema.STATISTICS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'aprendizaje_ruta' AND INDEX_NAME = 'uq_ruta_slug');
SET @sql = IF(@existe_idx = 0,
    'ALTER TABLE aprendizaje_ruta ADD UNIQUE KEY uq_ruta_slug (slug)',
    'SELECT ''indice uq_ruta_slug ya existe''');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
