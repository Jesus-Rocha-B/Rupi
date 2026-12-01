-- Catálogo completo de insignias escolares, el mismo que muestra la web.
-- Antes, EXPLORADOR_AYACUCHO y GRAN_TUNQUI_ORO solo se creaban al otorgarse por primera vez
-- (ActivityService), de modo que una base nueva no tenía catálogo que mostrar. Se siembran con
-- los mismos identificadores fijos y textos que usa el servidor. Es idempotente.
-- RETO_DIARIO, RETABLO_MATEMATICO y PALABRAS_DEL_VALLE quedan en el catálogo, visibles como
-- "por descubrir"; sus reglas para ganarlas aún no están implementadas.
-- Bases creadas antes de normalizar los identificadores conservan los "in000000-…" (no hexadecimales),
-- y el servidor busca los "ba000000-…": sin esta corrección otorgar la insignia violaría la clave
-- foránea. Si no hay identificadores antiguos, no cambia nada.
SET @fk_anterior = @@FOREIGN_KEY_CHECKS;
SET FOREIGN_KEY_CHECKS = 0;
UPDATE gamificacion_insignia_usuario SET insignia_id = CONCAT('ba', SUBSTRING(insignia_id, 3))
 WHERE insignia_id LIKE 'in000000-0000-4000-8000-00000000000_';
UPDATE gamificacion_insignia SET id = CONCAT('ba', SUBSTRING(id, 3))
 WHERE id LIKE 'in000000-0000-4000-8000-00000000000_';
SET FOREIGN_KEY_CHECKS = @fk_anterior;

INSERT IGNORE INTO gamificacion_insignia (id, codigo, nombre, descripcion, criterio, activa) VALUES
 ('ba000000-0000-4000-8000-000000000001', 'EXPLORADOR_AYACUCHO', 'Explorador de Ayacucho',
  'Completaste tu primera parada escolar y superaste los desafíos de la lección.', '{}', TRUE),
 ('ba000000-0000-4000-8000-000000000002', 'GRAN_TUNQUI_ORO', 'Gran Gallito de Oro',
  '¡Alcanzaste la cima de la ruta! Volaste como el gallito de las rocas por toda la aventura escolar de Ayacucho.', '{}', TRUE),
 ('ba000000-0000-4000-8000-000000000003', 'RETO_DIARIO', 'Guardián del Reto Diario',
  'Resolviste el desafío del día y mantuviste tu práctica constante.', '{}', TRUE),
 ('ba000000-0000-4000-8000-000000000004', 'RETABLO_MATEMATICO', 'Maestro del Retablo',
  'Completaste ejercicios de sumas, conteo y patrones con figuras tradicionales.', '{}', TRUE),
 ('ba000000-0000-4000-8000-000000000005', 'PALABRAS_DEL_VALLE', 'Lector del Valle',
  'Exploraste historias andinas, cuentos y palabras mágicas del Perú.', '{}', TRUE);
