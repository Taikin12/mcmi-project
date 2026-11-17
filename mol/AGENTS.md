# mcmi-mol agent notes

This module lives inside the `mcmi-project` Gradle build (`:mol`). Shared code
is the `:common` project (`dev.taikin.miviewer.common`), shaded into this JAR.

## Build and verification

- Java 25 and Gradle 9.8.0.
- Run `./gradlew :mol:test :mol:shadowJar` from the repo root.
- `./gradlew build` at the root builds and tests `:common`, `:cif` and `:mol`.
- Build artifact: `mol/build/libs/mcmi-mol-<version>.jar`.

## Shared wands

Wands are created with `dev.taikin.miviewer.common.WandItems`:

- `Material.STICK` + `miviewer:wand-type` / `miviewer:wand-target` PDC
- item models `miviewer:wand_menu/view/atom/frame`
- target `MOL` for this plugin; a model click switches the shared wand to MOL
- `WandItems.refreshAppearance` migrates legacy `mcmolview:wand-type` wands

See `../AGENTS.md` for the full workspace contract and common-first rules.

## CI and releases

- `.github/workflows/build.yml` builds on push/PR; `release.yml` runs on `v*`
  tags and attaches both plugin JARs (`mcmi-cif`, `mcmi-mol`) to a GitHub
  Release.
- There is no submodule any more, so no extra token is needed.

## Server testing and deployment

- Backend `mc-backend` on host `mc` (`192.168.100.13`) is the test target.
- Copy the JAR to `/opt/mc/servers/main/plugins/` and reload with RCON:
  `python3 ../cif/scripts/rcon.py "plugman reload McMolView"`
  over SSH to `mc`.
- Resource pack changes require rebuilding `../resourcepack` and restarting the
  backend to advertise the new SHA-1.
