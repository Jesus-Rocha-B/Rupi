-- V54: Eventos de Rupi (HU de eventos). Primer evento: «El reto de los incas».
-- El avance de cada cuenta (video visto, mejor intento, completado) y la skin ganada se guardan en el
-- servidor para que la web y Android muestren lo mismo. Spring Boot es el unico escritor de gamificacion_*.
-- Se puede correr varias veces: crea lo que falte y vuelve a dejar el catalogo del evento como esta aqui.
-- Fechas en UTC: el evento va del 1 de diciembre de 2026 al 31 de enero de 2027 (hora de Peru, UTC-5).
-- Despues de correrla, vuelve a aplicar database/mysql/grants-spring-boot.sql para que la API pueda escribir
-- en las tablas nuevas de gamificacion_evento*.

-- 1) Las skins completas (como Rupi Inca) son un tipo mas de accesorio del vestuario.
ALTER TABLE gamificacion_accesorio
  MODIFY tipo ENUM('SOMBRERO','VESTIMENTA','FONDO','MARCO','ANIMACION','SKIN') NOT NULL;

-- 2) Accesorios que solo se ganan en un evento: no se regalan ni se compran con XP.
SET @existe_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gamificacion_accesorio' AND COLUMN_NAME = 'solo_evento');
SET @sql = IF(@existe_col = 0,
    'ALTER TABLE gamificacion_accesorio ADD COLUMN solo_evento BOOLEAN NOT NULL DEFAULT FALSE AFTER costo_experiencia',
    'SELECT ''columna solo_evento ya existe''');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT INTO gamificacion_accesorio (id, codigo, nombre, descripcion, tipo, costo_experiencia, solo_evento, activo)
VALUES ('d1000000-0000-0000-0000-000000000001', 'RUPI_INCA', 'Rupi Inca',
        'Skin completa con tocado y unku de grecas. Se gana en el evento El reto de los incas.', 'SKIN', 0, TRUE, TRUE)
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre), descripcion = VALUES(descripcion), tipo = VALUES(tipo),
                        costo_experiencia = VALUES(costo_experiencia), solo_evento = VALUES(solo_evento), activo = VALUES(activo);

-- 3) Eventos y su cuestionario (las respuestas correctas solo las conoce el servidor).
CREATE TABLE IF NOT EXISTS gamificacion_evento (
  id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  codigo VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
  titulo VARCHAR(120) NOT NULL,
  descripcion VARCHAR(255) NOT NULL,
  video_youtube_id VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NULL,
  meta_aciertos TINYINT UNSIGNED NOT NULL,
  accesorio_premio_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
  inicia_en DATETIME(6) NOT NULL,
  termina_en DATETIME(6) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  FOREIGN KEY (accesorio_premio_id) REFERENCES gamificacion_accesorio(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS gamificacion_evento_pregunta (
  id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  evento_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  orden TINYINT UNSIGNED NOT NULL,
  enunciado VARCHAR(255) NOT NULL,
  explicacion VARCHAR(255) NOT NULL,
  UNIQUE KEY uq_evento_pregunta_orden (evento_id, orden),
  FOREIGN KEY (evento_id) REFERENCES gamificacion_evento(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS gamificacion_evento_opcion (
  id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  pregunta_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  orden TINYINT UNSIGNED NOT NULL,
  texto VARCHAR(160) NOT NULL,
  imagen VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NULL,
  es_correcta BOOLEAN NOT NULL DEFAULT FALSE,
  UNIQUE KEY uq_evento_opcion_orden (pregunta_id, orden),
  FOREIGN KEY (pregunta_id) REFERENCES gamificacion_evento_pregunta(id)
) ENGINE=InnoDB;

-- 4) Avance de cada estudiante en cada evento (un registro por cuenta y evento).
CREATE TABLE IF NOT EXISTS gamificacion_evento_participacion (
  usuario_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  evento_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  video_visto_en DATETIME(6) NULL,
  mejor_puntaje TINYINT UNSIGNED NULL,
  intentos INT UNSIGNED NOT NULL DEFAULT 0,
  completado_en DATETIME(6) NULL,
  actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (usuario_id, evento_id),
  FOREIGN KEY (usuario_id) REFERENCES identidad_cuenta_usuario(id),
  FOREIGN KEY (evento_id) REFERENCES gamificacion_evento(id)
) ENGINE=InnoDB;

-- 5) El reto de los incas: video de YouTube, 10 preguntas y meta de 8 aciertos.
INSERT INTO gamificacion_evento (id, codigo, titulo, descripcion, video_youtube_id, meta_aciertos, accesorio_premio_id, inicia_en, termina_en, activo)
VALUES ('e7000000-0000-4000-8000-000000000001', 'reto-de-los-incas', 'El reto de los incas',
        'Mira el video sobre los incas, responde 10 preguntas y consigue 8 aciertos para ganar a Rupi Inca.',
        'XqSdoecnqQw', 8, 'd1000000-0000-0000-0000-000000000001',
        '2026-12-01 05:00:00.000000', '2027-02-01 04:59:59.999999', TRUE)
ON DUPLICATE KEY UPDATE titulo = VALUES(titulo), descripcion = VALUES(descripcion), video_youtube_id = VALUES(video_youtube_id),
                        meta_aciertos = VALUES(meta_aciertos), accesorio_premio_id = VALUES(accesorio_premio_id);
INSERT INTO gamificacion_evento_pregunta (id, evento_id, orden, enunciado, explicacion) VALUES
('e7100000-0000-4000-8000-000000000001', 'e7000000-0000-4000-8000-000000000001', 1, 'Según la leyenda, ¿qué señal indicó a Manco Cápac y Mama Ocllo dónde fundar el Cusco?', '0:39 · Inti les dio un bastón. Cuando se hundió en un valle fértil, allí fundaron su ciudad.'),
('e7100000-0000-4000-8000-000000000002', 'e7000000-0000-4000-8000-000000000001', 2, 'Después de defender el Cusco de los chancas, ¿qué nombre tomó el joven vencedor?', '1:29 · El defensor del Cusco tomó el nombre de Pachacútec, «el que transforma el mundo».'),
('e7100000-0000-4000-8000-000000000003', 'e7000000-0000-4000-8000-000000000001', 3, '¿Qué lugar en lo alto de una montaña se construyó como residencia de descanso?', '2:04 · El video muestra Machu Picchu con sus terrazas, templos y fuentes.'),
('e7100000-0000-4000-8000-000000000004', 'e7000000-0000-4000-8000-000000000001', 4, '¿Qué idea expresa el nombre Tahuantinsuyo?', '2:40 · Las cuatro regiones formaban un solo imperio.'),
('e7100000-0000-4000-8000-000000000005', 'e7000000-0000-4000-8000-000000000001', 5, 'Si tenías que enviar un mensaje por el Qhapaq Ñan, ¿cómo viajaba?', '2:51 · El Qhapaq Ñan unía los pueblos. Un chasqui entregaba el mensaje al siguiente.'),
('e7100000-0000-4000-8000-000000000006', 'e7000000-0000-4000-8000-000000000001', 6, '¿Cómo podía un encargado registrar cuántas llamas tenía un pueblo?', '3:15 · En el quipu, los nudos y su posición permitían registrar cantidades.'),
('e7100000-0000-4000-8000-000000000007', 'e7000000-0000-4000-8000-000000000001', 7, 'Una familia ayuda a construir andenes cuando le toca su turno. ¿Qué sistema está practicando?', '3:37 · En la mita se aportaba trabajo por turnos para obras de la comunidad.'),
('e7100000-0000-4000-8000-000000000008', 'e7000000-0000-4000-8000-000000000001', 8, 'Si un año había mala cosecha, ¿dónde se encontraba la comida guardada?', '3:49 · Las colcas eran almacenes donde se conservaban alimentos como el chuño.'),
('e7100000-0000-4000-8000-000000000009', 'e7000000-0000-4000-8000-000000000001', 9, '¿Por qué el imperio estaba debilitado cuando llegaron los españoles?', '4:27 · La epidemia y la lucha por el trono debilitaron al imperio.'),
('e7100000-0000-4000-8000-000000000010', 'e7000000-0000-4000-8000-000000000001', 10, '¿Qué ejemplo del final del video muestra que la herencia inca sigue viva?', '6:26 · El quechua se sigue hablando y Machu Picchu continúa recibiendo visitantes.')
ON DUPLICATE KEY UPDATE enunciado = VALUES(enunciado), explicacion = VALUES(explicacion);

INSERT INTO gamificacion_evento_opcion (id, pregunta_id, orden, texto, imagen, es_correcta) VALUES
('e7200000-0000-4000-8000-000000000010', 'e7100000-0000-4000-8000-000000000001', 0, 'El bastón de oro se hundió', 'inca_answer_1_0', TRUE),
('e7200000-0000-4000-8000-000000000011', 'e7100000-0000-4000-8000-000000000001', 1, 'Encontraron un puente de cuerda', 'inca_answer_1_1', FALSE),
('e7200000-0000-4000-8000-000000000012', 'e7100000-0000-4000-8000-000000000001', 2, 'Una llama se detuvo a beber', 'inca_answer_1_2', FALSE),
('e7200000-0000-4000-8000-000000000020', 'e7100000-0000-4000-8000-000000000002', 0, 'Atahualpa', 'inca_answer_2_0', FALSE),
('e7200000-0000-4000-8000-000000000021', 'e7100000-0000-4000-8000-000000000002', 1, 'Pachacútec', 'inca_answer_2_1', TRUE),
('e7200000-0000-4000-8000-000000000022', 'e7100000-0000-4000-8000-000000000002', 2, 'Huáscar', 'inca_answer_2_2', FALSE),
('e7200000-0000-4000-8000-000000000030', 'e7100000-0000-4000-8000-000000000003', 0, 'Cajamarca', 'inca_answer_3_0', FALSE),
('e7200000-0000-4000-8000-000000000031', 'e7100000-0000-4000-8000-000000000003', 1, 'El lago Titicaca', 'inca_answer_3_1', FALSE),
('e7200000-0000-4000-8000-000000000032', 'e7100000-0000-4000-8000-000000000003', 2, 'Machu Picchu', 'inca_answer_3_2', TRUE),
('e7200000-0000-4000-8000-000000000040', 'e7100000-0000-4000-8000-000000000004', 0, 'Cuatro regiones unidas', 'inca_answer_4_0', TRUE),
('e7200000-0000-4000-8000-000000000041', 'e7100000-0000-4000-8000-000000000004', 1, 'Cuatro tipos de cultivo', 'inca_answer_4_1', FALSE),
('e7200000-0000-4000-8000-000000000042', 'e7100000-0000-4000-8000-000000000004', 2, 'Cuatro templos del Sol', 'inca_answer_4_2', FALSE),
('e7200000-0000-4000-8000-000000000050', 'e7100000-0000-4000-8000-000000000005', 0, 'Lo enviaban río abajo', 'inca_answer_5_0', FALSE),
('e7200000-0000-4000-8000-000000000051', 'e7100000-0000-4000-8000-000000000005', 1, 'Los chasquis corrían por relevos', 'inca_answer_5_1', TRUE),
('e7200000-0000-4000-8000-000000000052', 'e7100000-0000-4000-8000-000000000005', 2, 'Una sola llama llevaba todos los mensajes', 'inca_answer_5_2', FALSE),
('e7200000-0000-4000-8000-000000000060', 'e7100000-0000-4000-8000-000000000006', 0, 'Dibujando cada llama en un muro', 'inca_answer_6_0', FALSE),
('e7200000-0000-4000-8000-000000000061', 'e7100000-0000-4000-8000-000000000006', 1, 'Contando los puentes del camino', 'inca_answer_6_1', FALSE),
('e7200000-0000-4000-8000-000000000062', 'e7100000-0000-4000-8000-000000000006', 2, 'Usando los nudos de un quipu', 'inca_answer_6_2', TRUE),
('e7200000-0000-4000-8000-000000000070', 'e7100000-0000-4000-8000-000000000007', 0, 'La mita', 'inca_answer_7_0', TRUE),
('e7200000-0000-4000-8000-000000000071', 'e7100000-0000-4000-8000-000000000007', 1, 'El relevo de chasquis', 'inca_answer_7_1', FALSE),
('e7200000-0000-4000-8000-000000000072', 'e7100000-0000-4000-8000-000000000007', 2, 'El intercambio de quipus', 'inca_answer_7_2', FALSE),
('e7200000-0000-4000-8000-000000000080', 'e7100000-0000-4000-8000-000000000008', 0, 'En los puentes', 'inca_answer_8_0', FALSE),
('e7200000-0000-4000-8000-000000000081', 'e7100000-0000-4000-8000-000000000008', 1, 'En las colcas', 'inca_answer_8_1', TRUE),
('e7200000-0000-4000-8000-000000000082', 'e7100000-0000-4000-8000-000000000008', 2, 'En los quipus', 'inca_answer_8_2', FALSE),
('e7200000-0000-4000-8000-000000000090', 'e7100000-0000-4000-8000-000000000009', 0, 'Porque faltaban caminos', 'inca_answer_9_0', FALSE),
('e7200000-0000-4000-8000-000000000091', 'e7100000-0000-4000-8000-000000000009', 1, 'Porque se abandonaron todos los cultivos', 'inca_answer_9_1', FALSE),
('e7200000-0000-4000-8000-000000000092', 'e7100000-0000-4000-8000-000000000009', 2, 'Por la viruela y la guerra entre Huáscar y Atahualpa', 'inca_answer_9_2', TRUE),
('e7200000-0000-4000-8000-000000000100', 'e7100000-0000-4000-8000-000000000010', 0, 'Millones de personas hablan quechua', 'inca_answer_10_0', TRUE),
('e7200000-0000-4000-8000-000000000101', 'e7100000-0000-4000-8000-000000000010', 1, 'Los chasquis reparten todo el correo', 'inca_answer_10_1', FALSE),
('e7200000-0000-4000-8000-000000000102', 'e7100000-0000-4000-8000-000000000010', 2, 'El sapa inca gobierna desde el Cusco', 'inca_answer_10_2', FALSE)
ON DUPLICATE KEY UPDATE texto = VALUES(texto), imagen = VALUES(imagen), es_correcta = VALUES(es_correcta);
