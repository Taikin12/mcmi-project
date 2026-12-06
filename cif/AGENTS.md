# mcmi-cif agent notes

This module lives inside the `mcmi-project` Gradle build (`:cif`). Shared code
is the `:common` project (`dev.taikin.miviewer.common`), shaded into this JAR.

## Build and verification

- Requires Java 25 and Gradle 9.8.0.
- Run `./gradlew :cif:test :cif:shadowJar` from the repo root.
- `./gradlew build` at the root builds and tests `:common`, `:cif` and `:mol`.
- Build artifact: `cif/build/libs/mcmi-cif-<version>.jar`.
- Generate the resource pack with `python3 cif/resourcepack/build_pack.py`.
- `TrajectoryParser` reads extxyz (`.xyz/.extxyz`), XSF `ANIMSTEPS` and LAMMPS
  dump; `ViewSession` holds an optional trajectory and a frame index, and
  `ModelStore` persists frames under `crystal.frames`.
- `/cif export cif|poscar [name]` writes the active model (with its repeat applied)
  to `plugins/CifViewer/exports/<name>.cif|.poscar`; `StructureWriter` and
  `SupercellBuilder` are pure and covered by `StructureWriterTest`;
  `TrajectoryParserTest` covers the three trajectory formats.

## Shared wands

Wands are created with `dev.taikin.miviewer.common.WandItems`:

- `Material.STICK` + `miviewer:wand-type` / `miviewer:wand-target` PDC
- item models `miviewer:wand_menu/view/atom` (FRAME belongs to MolView)
- target `CIF` for this plugin; a model click switches the shared wand to CIF
- `WandItems.refreshAppearance` migrates legacy `cifviewer:wand-type` wands

See `../AGENTS.md` for the full workspace contract and common-first rules.

## CI and releases

- `.github/workflows/build.yml` builds on push/PR; `release.yml` runs on `v*`
  tags and attaches both plugin JARs (`mcmi-cif`, `mcmi-mol`) to a GitHub
  Release.
- There is no submodule any more, so no extra token is needed.

## Server testing and deployment

- The backend `mc-backend` on host `mc` (`192.168.100.13`) is the plugin test target.
- `mc-test` is the Velocity failover/holding server for when `main` is restarting; it is not the regular plugin test target.
- Use `scripts/deploy-main.sh` to build, copy the JAR and sample CIFs, and **reload the plugin via PlugManX** (`plugman reload CifViewer` over RCON; `scripts/rcon.py`). Use `--no-build` only when the JAR has already been built.
- Use `scripts/deploy-main.sh --restart` only when `server.properties` or the resource pack changed; that path restarts `mc-backend`. A main restart briefly moves connected players to `test` through VelocityReconnect and returns them to `main` when it is ready.
- Batch deployment and GitHub pushes at feature checkpoints rather than for every small change.
- Server-side CIF files and shared models are in `plugins/CifViewer/cif/` and `plugins/CifViewer/models.yml`.

## Resource pack

- `cif/resourcepack/build_pack.py` produces the CIF-only pack `cif/build/cifviewer-resourcepack.zip`.
- The server uses one shared pack for all viewers: `scripts/deploy-resourcepack.sh`
  builds `build/viewers-resourcepack.zip` at the repo root (CIF + mol assets),
  copies it to Dynmap, and updates `resource-pack` / `resource-pack-sha1` in
  `server.properties`.
- It is served at `http://192.168.100.13:8123/viewers.zip`. Use `--restart` when the pack changes.
- Never copy the CIF-only ZIP over the served pack; it removes the molecular assets.
