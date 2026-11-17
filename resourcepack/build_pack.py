#!/usr/bin/env python3
"""Build one shared Minecraft resource pack for every viewer in this workspace."""

from __future__ import annotations

import hashlib
import json
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = ROOT / "build" / "viewers-resourcepack.zip"
PROJECTS = [
    ROOT / "cif",
    ROOT / "mol",
]
FALLBACK_FORMAT = 97


def build_project_packs() -> list[Path]:
    packs = []
    for project in PROJECTS:
        script = project / "resourcepack" / "build_pack.py"
        if not script.is_file():
            print(f"skip missing project: {project}", file=sys.stderr)
            continue
        subprocess.run([sys.executable, str(script)], check=True)
        matches = sorted((project / "build").glob("*-resourcepack.zip"))
        if not matches:
            raise SystemExit(f"no resource pack produced by {script}")
        packs.append(matches[-1])
    if not packs:
        raise SystemExit("no viewer resource packs found")
    return packs


def pack_format(packs: list[Path]) -> int:
    with zipfile.ZipFile(packs[0]) as archive:
        try:
            meta = json.loads(archive.read("pack.mcmeta"))
            return int(meta["pack"]["pack_format"])
        except (KeyError, ValueError, json.JSONDecodeError):
            return FALLBACK_FORMAT


def main() -> None:
    packs = build_project_packs()
    entries: dict[str, bytes] = {}
    for pack in packs:
        with zipfile.ZipFile(pack) as archive:
            for name in archive.namelist():
                if name == "pack.mcmeta":
                    continue
                entries[name] = archive.read(name)

    meta = {
        "pack": {
            "pack_format": pack_format(packs),
            "description": "MI viewers (CIF + molecular) 3D models",
        }
    }
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as temporary:
        staging = Path(temporary)
        (staging / "pack.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")
        with zipfile.ZipFile(OUTPUT, "w", zipfile.ZIP_DEFLATED) as archive:
            for path in sorted(staging.rglob("*")):
                if path.is_file():
                    entry = zipfile.ZipInfo(
                        path.relative_to(staging).as_posix(),
                        date_time=(1980, 1, 1, 0, 0, 0),
                    )
                    entry.compress_type = zipfile.ZIP_DEFLATED
                    entry.external_attr = 0o644 << 16
                    archive.writestr(entry, path.read_bytes())
            for name in sorted(entries):
                entry = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_DEFLATED
                entry.external_attr = 0o644 << 16
                archive.writestr(entry, entries[name])

    namespaces = sorted({name.split("/")[1] for name in entries if name.startswith("assets/")})
    digest = hashlib.sha1(OUTPUT.read_bytes()).hexdigest()
    print(f"wrote {OUTPUT}")
    print(f"namespaces: {', '.join(namespaces)}")
    print(f"sha1: {digest}")


if __name__ == "__main__":
    main()
