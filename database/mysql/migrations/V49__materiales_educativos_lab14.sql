-- S14. Django es el único escritor. No modifica tablas existentes ni inserta datos ficticios.
CREATE TABLE IF NOT EXISTS curriculo_material_categoria (
 id CHAR(36) PRIMARY KEY, nombre VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS curriculo_material (
 id CHAR(36) PRIMARY KEY, categoria_id CHAR(36) NOT NULL,
 titulo VARCHAR(180) NOT NULL, descripcion LONGTEXT NOT NULL,
 estado VARCHAR(12) NOT NULL DEFAULT 'BORRADOR',
 creado_en DATETIME(6) NOT NULL, actualizado_en DATETIME(6) NOT NULL,
 CONSTRAINT fk_material_categoria FOREIGN KEY(categoria_id) REFERENCES curriculo_material_categoria(id) ON DELETE RESTRICT,
 CONSTRAINT ck_material_estado CHECK(estado IN ('BORRADOR','PUBLICADO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS curriculo_material_actividad (
 id CHAR(36) PRIMARY KEY, material_id CHAR(36) NOT NULL,
 orden INTEGER UNSIGNED NOT NULL, consigna VARCHAR(1000) NOT NULL,
 CONSTRAINT uq_material_actividad_orden UNIQUE(material_id,orden),
 CONSTRAINT fk_material_actividad FOREIGN KEY(material_id) REFERENCES curriculo_material(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
