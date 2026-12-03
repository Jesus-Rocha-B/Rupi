-- Reglas de calificacion que cada docente ajusta para su aula (escritor unico: Spring Boot).
-- Sin fila para un aula se usan los valores de Rupi: AD>=18, A>=14, B>=11, ultimo intento,
-- alerta con menos del 70 % y al menos 2 respuestas, todas las actividades pesan igual.
CREATE TABLE IF NOT EXISTS evaluacion_regla_calificacion (
  aula_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  umbral_ad DECIMAL(3,1) NOT NULL DEFAULT 18.0,
  umbral_a DECIMAL(3,1) NOT NULL DEFAULT 14.0,
  umbral_b DECIMAL(3,1) NOT NULL DEFAULT 11.0,
  intento VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ULTIMO',
  alerta_porcentaje TINYINT UNSIGNED NOT NULL DEFAULT 70,
  alerta_minimo TINYINT UNSIGNED NOT NULL DEFAULT 2,
  peso VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'IGUAL',
  actualizado_por CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT ck_regla_escala CHECK (umbral_b > 0 AND umbral_b < umbral_a AND umbral_a < umbral_ad AND umbral_ad <= 20),
  CONSTRAINT ck_regla_intento CHECK (intento IN ('ULTIMO', 'MEJOR', 'PRIMERO')),
  CONSTRAINT ck_regla_alerta CHECK (alerta_porcentaje BETWEEN 10 AND 100 AND alerta_minimo BETWEEN 1 AND 20),
  CONSTRAINT ck_regla_peso CHECK (peso IN ('IGUAL', 'PUNTOS')),
  FOREIGN KEY (aula_id) REFERENCES escuela_aula(id),
  FOREIGN KEY (actualizado_por) REFERENCES identidad_cuenta_usuario(id)
) ENGINE=InnoDB;
