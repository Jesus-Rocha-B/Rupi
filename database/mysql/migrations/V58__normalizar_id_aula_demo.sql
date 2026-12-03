-- Bases creadas con seeds antiguos tienen el aula demo con id 'au000000-0000-4000-8000-000000000001'.
-- No es un UUID valido ('u' no es hexadecimal) y la API (parametros UUID) responde 400: los reportes,
-- refuerzos, tarjetas, quizzes y la ayuda del tutor fallaban para esa aula.
-- Se cambia por un UUID canonico en el aula y en todas las tablas que la referencian.
-- Idempotente: si el id antiguo no existe (seed actual) o el nuevo ya esta ocupado, no cambia nada.
SET @old_id = 'au000000-0000-4000-8000-000000000001';
SET @new_id = 'ae000000-0000-4000-8000-000000000001';
SET @apply = (SELECT COUNT(*) FROM escuela_aula WHERE id = @old_id) = 1
         AND (SELECT COUNT(*) FROM escuela_aula WHERE id = @new_id) = 0;

START TRANSACTION;
SET @fk_checks = @@FOREIGN_KEY_CHECKS;
SET FOREIGN_KEY_CHECKS = 0;
UPDATE escuela_aula SET id = @new_id WHERE id = @old_id AND @apply;
UPDATE escuela_membresia_aula SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE escuela_planificacion_ruta SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE escuela_recordatorio_evaluacion SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE escuela_evento_calendario SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE escuela_aula_tutor_ia SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE aprendizaje_asignacion_refuerzo SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE aprendizaje_entrega_tarea SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE aprendizaje_tarjeta_revision SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE evaluacion_regla_calificacion SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE ia_conversacion_tutor SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
UPDATE ia_politica_aula SET aula_id = @new_id WHERE aula_id = @old_id AND @apply;
SET FOREIGN_KEY_CHECKS = @fk_checks;
COMMIT;
