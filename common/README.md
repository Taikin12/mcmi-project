# mcmi-common

Shared library for `mcmi-cif` and `mcmi-mol`.

- Everything lives in one Gradle multi-project build (repo root
  `settings.gradle.kts` includes `:common`, `:cif`, `:mol`).
- Build / test: `./gradlew :common:test` from the repo root.
- Consumers depend on `implementation(project(":common"))` and shade it in, so
  each plugin JAR still works when installed alone.
- Package: `dev.taikin.miviewer.common`.

Shared so far:

- `WandItems` — wand item / PDC keys / `miviewer:wand_*` item models and
  cross-plugin target (`CIF` / `MOL`)
- `ElementInfo` — element colors / radii
- `MolecularGeometry` — distance / angle / dihedral
- `ThermalEllipsoid` — Uij eigendecomposition for thermal ellipsoids

Next candidates: a generic `ModelRegistry<T extends SessionLike>`, display
spawning helpers, and common parts of `ViewSession`.
