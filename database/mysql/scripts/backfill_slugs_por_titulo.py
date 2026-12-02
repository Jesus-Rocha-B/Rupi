#!/usr/bin/env python3
"""Cambia el slug de las rutas de comunidad/docentes al título de la ruta.

  Taller de cuentos y mitos andinos  ->  taller-de-cuentos-y-mitos-andinos

Las rutas oficiales (codigo MAT-2P-..., COM-1P-..., etc.) no se tocan.
Si dos títulos dan el mismo slug, el segundo recibe -2, el tercero -3 ... y, como último recurso, 5 caracteres.

Uso (no ejecuta nada contra MySQL; solo genera un .sql para que lo revises):

  mysql --default-character-set=utf8mb4 -u USUARIO -p BASE -N -B -e "SELECT r.id, REPLACE(r.titulo, CHAR(9), ' '), COALESCE(r.codigo,''), COALESCE(r.slug,'') FROM aprendizaje_ruta r ORDER BY r.creado_en, r.id" > rutas_titulos.tsv
  python3 backfill_slugs_por_titulo.py rutas_titulos.tsv > backfill_slugs_titulo.sql
"""
import re
import secrets
import sys
import unicodedata

ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
OFFICIAL = re.compile(r"^(MAT|COM|CYT|ART|SOC)-[1-6]P-")
MAX_TITLE = 60  # mismo límite que RouteSlugs.MAX_TITLE_LENGTH


def normalize_title(raw: str) -> str:
    text = unicodedata.normalize("NFD", raw or "")
    text = "".join(ch for ch in text if unicodedata.category(ch) != "Mn")
    text = re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")
    return text[:MAX_TITLE].rstrip("-")


def random_suffix(length: int = 5) -> str:
    return "".join(secrets.choice(ALPHABET) for _ in range(length))


def title_slug(title: str, taken) -> str:
    base = normalize_title(title) or "ruta"
    if base.startswith("rupi-"):
        base = "ruta-" + base  # "rupi-" queda reservado para rutas oficiales
    candidates = [base] + [f"{base}-{n}" for n in range(2, 10)]
    for candidate in candidates:
        if candidate not in taken:
            return candidate
    for _ in range(20):
        candidate = f"{base}-{random_suffix()}"
        if candidate not in taken:
            return candidate
    raise SystemExit(f"no se pudo generar un slug único para: {title}")


def main(path: str) -> None:
    rows = []
    with open(path, encoding="utf-8") as fh:
        for line in fh:
            parts = line.rstrip("\r\n").split("\t")
            if len(parts) < 4:
                continue
            rows.append(tuple(parts[:4]))  # id, titulo, codigo, slug_actual

    # Slugs que no se pueden usar: los de rutas oficiales y los actuales de cualquier otra ruta.
    taken = {slug for _id, _title, codigo, slug in rows if slug and OFFICIAL.match(codigo)}
    current = {slug: route_id for route_id, _title, _codigo, slug in rows if slug}

    print("-- Generado por backfill_slugs_por_titulo.py. Revisar antes de aplicar.")
    changes = 0
    for route_id, title, codigo, old_slug in rows:
        if OFFICIAL.match(codigo):
            continue
        reserved = taken | {s for s, owner in current.items() if owner != route_id}
        new_slug = title_slug(title, reserved)
        taken.add(new_slug)
        sql_slug = new_slug.replace("'", "''")
        sql_id = route_id.replace("'", "''")
        print(f"-- {title!r}: {old_slug or '(sin slug)'} -> {new_slug}")
        print(f"UPDATE aprendizaje_ruta SET slug = '{sql_slug}' WHERE id = '{sql_id}';")
        changes += 1
    print(f"-- {changes} rutas de comunidad/docentes")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("uso: backfill_slugs_por_titulo.py rutas_titulos.tsv")
    main(sys.argv[1])
