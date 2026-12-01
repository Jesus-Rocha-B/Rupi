-- HU-56. Filtros automáticos contra acoso escolar (lista negra dinámica y alertas a tutoría).
CREATE TABLE IF NOT EXISTS ia_lista_negra_acoso (
 id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 termino VARCHAR(120) NOT NULL,
 termino_normalizado VARCHAR(120) NOT NULL,
 categoria VARCHAR(30) NOT NULL DEFAULT 'INSULTO',
 severidad VARCHAR(20) NOT NULL DEFAULT 'ALTA',
 activo BOOLEAN NOT NULL DEFAULT TRUE,
 creado_por CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
 creado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uq_lista_negra_termino (termino_normalizado),
 CHECK (categoria IN ('INSULTO','EXCLUSION','AMENAZA','MODISMO')),
 CHECK (severidad IN ('MEDIA','ALTA')),
 FOREIGN KEY (creado_por) REFERENCES identidad_cuenta_usuario(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ia_alerta_acoso_tutoria (
 id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 usuario_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
 canal VARCHAR(40) NOT NULL DEFAULT 'CHAT_TUTOR',
 mensaje_bloqueado TEXT NOT NULL,
 terminos_detectados JSON NOT NULL,
 reincidencias INT UNSIGNED NOT NULL DEFAULT 1,
 estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
 atendida_por CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
 atendida_en DATETIME(6) NULL,
 creado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY ix_alerta_acoso_estado (estado, creado_en),
 CHECK (estado IN ('PENDIENTE','ATENDIDA')),
 FOREIGN KEY (usuario_id) REFERENCES identidad_cuenta_usuario(id),
 FOREIGN KEY (atendida_por) REFERENCES identidad_cuenta_usuario(id)
) ENGINE=InnoDB;

INSERT IGNORE INTO ia_lista_negra_acoso (id, termino, termino_normalizado, categoria, severidad, activo) VALUES
 ('a0560000-0000-4000-8000-000000000001', 'nadie te quiere', 'nadie te quiere', 'EXCLUSION', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000002', 'no sirves para nada', 'no sirves para nada', 'INSULTO', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000003', 'eres un perdedor', 'eres un perdedor', 'INSULTO', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000004', 'te voy a pegar', 'te voy a pegar', 'AMENAZA', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000005', 'vete del salon', 'vete del salon', 'EXCLUSION', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000006', 'que asco das', 'que asco das', 'INSULTO', 'ALTA', TRUE),
 ('a0560000-0000-4000-8000-000000000007', 'callate tonto', 'callate tonto', 'INSULTO', 'MEDIA', TRUE),
 ('a0560000-0000-4000-8000-000000000008', 'eres un mongol', 'eres un mongol', 'MODISMO', 'ALTA', TRUE);
