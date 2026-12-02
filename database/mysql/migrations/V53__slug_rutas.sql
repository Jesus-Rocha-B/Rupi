-- Slug legible para la URL de cada ruta (localhost:5173/mi-camino/rupi-matematica-2, .../ana-k7x2q).
-- El id interno (UUID) y la clave primaria no cambian: el slug solo sirve para las URLs.
ALTER TABLE aprendizaje_ruta
  ADD COLUMN slug VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER codigo,
  ADD UNIQUE KEY uq_ruta_slug (slug);

-- Rutas oficiales de Rupi: codigo tipo MAT-2P-GEOM  ->  rupi-matematica-2.
-- Si dos rutas oficiales compartieran curso y grado, este UPDATE fallaría con 'Duplicate entry' (no pasa hoy).
UPDATE aprendizaje_ruta
SET slug = CONCAT(
      'rupi-',
      CASE SUBSTRING(codigo, 1, 3)
        WHEN 'MAT' THEN 'matematica'
        WHEN 'COM' THEN 'comunicacion'
        WHEN 'CYT' THEN 'ciencia-tecnologia'
        WHEN 'ART' THEN 'arte'
        WHEN 'SOC' THEN 'sociales'
      END,
      '-',
      SUBSTRING(codigo, 5, 1))
WHERE codigo REGEXP '^(MAT|COM|CYT|ART|SOC)-[1-6]P-'
  AND slug IS NULL;

-- Rutas de comunidad y docentes: se rellenan con scripts/backfill_slugs_comunidad.py (aleatorio, no va aquí).
