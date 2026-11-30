-- Permisos del usuario de la API administrativa Django (desarrollo local). Idempotente.
-- Respeta el escritor único de AGENTS.md: Django escribe identidad_* y curriculo_*; lee el resto.
-- Además registra sus propias acciones en operaciones_evento_auditoria.
-- Uso (como root de MySQL), cambiando el usuario si hace falta:
--   mysql -e "SET @admin_usuario='rupi_admin'; SOURCE database/mysql/grants-django-admin.sql"
-- Se concede a 'localhost' y a '127.0.0.1' solo si esa cuenta ya existe.

USE rupi;

DROP PROCEDURE IF EXISTS rupi_otorgar_permisos_admin;
DELIMITER //
CREATE PROCEDURE rupi_otorgar_permisos_admin(IN usuario VARCHAR(32), IN equipo VARCHAR(60))
BEGIN
  DECLARE terminado INT DEFAULT 0;
  DECLARE tabla VARCHAR(64);
  DECLARE cur CURSOR FOR
    SELECT table_name FROM information_schema.tables
     WHERE table_schema = 'rupi' AND table_type = 'BASE TABLE'
       AND (table_name LIKE 'identidad\_%' OR table_name LIKE 'curriculo\_%'
         OR table_name IN ('ia_configuracion_lenguaje','ia_borrador_lenguaje','ia_revision_lenguaje','ia_interaccion_auditoria'));
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET terminado = 1;

  IF EXISTS (SELECT 1 FROM mysql.user WHERE user = usuario AND host = equipo) THEN
    SET @g = CONCAT('GRANT SELECT ON rupi.* TO `', usuario, '`@`', equipo, '`');
    PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;

    OPEN cur;
    leer: LOOP
      FETCH cur INTO tabla;
      IF terminado THEN LEAVE leer; END IF;
      SET @g = CONCAT('GRANT INSERT, UPDATE ON rupi.`', tabla, '` TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END LOOP;
    CLOSE cur;

    -- Retirar un rol borra su fila de asignación (HU-42) y corregir una competencia puede quitar una de sus
    -- capacidades (HU-49), que ninguna otra tabla referencia. Ninguna otra tabla admite DELETE.
    SET @g = CONCAT('GRANT DELETE ON rupi.identidad_usuario_rol TO `', usuario, '`@`', equipo, '`');
    PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'curriculo_capacidad') THEN
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_capacidad TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
    -- HU-51: al publicar una resolución se quita de la versión BORRADOR lo que la norma retira. El código solo
    -- borra filas de esa versión en borrador; las versiones vigentes y retiradas no se tocan.
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'curriculo_correspondencia') THEN
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_unidad TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_unidad_competencia TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_unidad_meta TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_unidad_estandar TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_competencia TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_meta_aprendizaje TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
      SET @g = CONCAT('GRANT DELETE ON rupi.curriculo_estandar TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;

    SET @g = CONCAT('GRANT INSERT ON rupi.operaciones_evento_auditoria TO `', usuario, '`@`', equipo, '`');
    PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    -- HU-46: la consola registra eventos de sincronización web/celular.
    SET @g = CONCAT('GRANT INSERT ON rupi.operaciones_evento_sincronizacion TO `', usuario, '`@`', equipo, '`');
    PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    -- HU-47, HU-48 y HU-57: monitoreo de incidentes, caídas y programación/ejecución de respaldos en Django.
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'operaciones_incidente') THEN
      SET @g = CONCAT('GRANT INSERT, UPDATE ON rupi.operaciones_incidente TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'operaciones_historial_caida') THEN
      SET @g = CONCAT('GRANT INSERT, UPDATE ON rupi.operaciones_historial_caida TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'operaciones_respaldo') THEN
      SET @g = CONCAT('GRANT INSERT, UPDATE ON rupi.operaciones_respaldo TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'rupi' AND table_name = 'operaciones_politica_respaldo') THEN
      SET @g = CONCAT('GRANT INSERT, UPDATE ON rupi.operaciones_politica_respaldo TO `', usuario, '`@`', equipo, '`');
      PREPARE s FROM @g; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
  END IF;
END//
DELIMITER ;

SET @admin_usuario = COALESCE(@admin_usuario, 'rupi_admin');
CALL rupi_otorgar_permisos_admin(@admin_usuario, 'localhost');
CALL rupi_otorgar_permisos_admin(@admin_usuario, '127.0.0.1');
DROP PROCEDURE rupi_otorgar_permisos_admin;
