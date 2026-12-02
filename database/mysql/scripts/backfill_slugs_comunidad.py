#!/usr/bin/env python3
"""Genera los slugs de las rutas de comunidad/docentes que aún no tienen uno.

Uso (no ejecutar contra producción sin revisar la salida):

  mysql -h HOST -u USUARIO -p BASE -N -B -e "
    SELECT r.id, COALESCE(u.nombre_usuario, ''), COALESCE(r.codigo, '')
    FROM aprendizaje_ruta r
    LEFT JOIN identidad_cuenta_usuario u ON u.id = r.propietario_id
    WHERE r.slug IS NULL" > rutas_sin_slug.tsv

  python3 backfill_slugs_comunidad.py rutas_sin_slug.tsv > backfill_slugs.sql
  # revisa backfill_slugs.sql y, si está bien, aplícalo con mysql.

Las rutas oficiales (codigo MAT-2P-..., etc.) no entran aquí: las cubre V53.
"""
import re
import secrets
import sys
import unicodedata

ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
OFFICIAL = re.compile(r"^(MAT|COM|CYT|ART|SOC)-[1-6]P-")
MAX_ALIAS = 30


def normalize_alias(raw: str) -> str:
    """'Ana Gómez_2' -> 'ana-gomez-2'. Sin tildes, espacios ni símbolos."""
    text = unicodedata.normalize("NFD", raw or "")
    text = "".join(ch for ch in text if unicodedata.category(ch) != "Mn")
    text = re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")
    return text[:MAX_ALIAS].rstrip("-")


def random_suffix(length: int = 5) -> str:
    return "".join(secrets.choice(ALPHABET) for _ in range(length))


def main(path: str) -> None:
    used: set[str] = set()
    print("-- Generado por backfill_slugs_comunidad.py. Revisar antes de aplicar.")
    with open(path, encoding="utf-8") as fh:
        for line in fh:
            parts = line.rstrip("\n").split("\t")
            if len(parts) < 3:
                continue
            route_id, owner, codigo = parts[0], parts[1], parts[2]
            if OFFICIAL.match(codigo):
                continue  # rutas oficiales: las cubre V53
            base = normalize_alias(owner) or "docente"
            for _ in range(20):
                candidate = f"{base}-{random_suffix()}"
                if candidate not in used:
                    break
            used.add(candidate)
            print(f"UPDATE aprendizaje_ruta SET slug = '{candidate}' WHERE id = '{route_id}' AND slug IS NULL;")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("uso: backfill_slugs_comunidad.py rutas.tsv")
    main(sys.argv[1])
