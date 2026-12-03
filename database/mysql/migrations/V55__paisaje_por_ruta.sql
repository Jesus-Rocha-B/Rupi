-- El paisaje pertenece a la ruta publicada y debe verse igual en el panel docente y el mapa del alumno.
-- Idempotente para instalaciones donde la columna ya fue agregada manualmente.
SET @paisaje_existe = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'aprendizaje_version_ruta' AND COLUMN_NAME = 'fondo_paisaje'
);
SET @paisaje_sql = IF(@paisaje_existe = 0,
  'ALTER TABLE aprendizaje_version_ruta ADD COLUMN fondo_paisaje VARCHAR(40) NOT NULL DEFAULT ''ayacucho''',
  'SELECT 1');
PREPARE paisaje_stmt FROM @paisaje_sql;
EXECUTE paisaje_stmt;
DEALLOCATE PREPARE paisaje_stmt;
