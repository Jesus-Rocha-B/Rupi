-- Portada opcional por roadmap. No modifica cuentas ni usuarios.
SET @portada_existe = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'aprendizaje_ruta' AND COLUMN_NAME = 'portada_url'
);
SET @portada_sql = IF(@portada_existe = 0,
  'ALTER TABLE aprendizaje_ruta ADD COLUMN portada_url VARCHAR(500) NULL',
  'SELECT 1');
PREPARE portada_stmt FROM @portada_sql;
EXECUTE portada_stmt;
DEALLOCATE PREPARE portada_stmt;
