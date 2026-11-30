-- Varios borradores guardados para las reglas de lenguaje. Conserva la revisión existente como borrador 1.
CREATE TABLE IF NOT EXISTS ia_borrador_lenguaje (
 configuracion_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 numero INT UNSIGNED NOT NULL,
 configuracion JSON NOT NULL,
 revision INT UNSIGNED NOT NULL DEFAULT 1,
 revision_probada INT UNSIGNED NULL,
 actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (configuracion_id, numero),
 FOREIGN KEY (configuracion_id) REFERENCES ia_configuracion_lenguaje(id)
) ENGINE=InnoDB;
INSERT IGNORE INTO ia_borrador_lenguaje (configuracion_id,numero,configuracion,revision,revision_probada,actualizado_en)
 SELECT id,1,borrador,revision,revision_probada,actualizado_en FROM ia_configuracion_lenguaje;
