# Changelog

## [0.3.0] — 2026-11-28

### Changed
- Ported the mod from Minecraft 1.20.1 / Forge 47.x / Java 17 to Minecraft 26.3 / NeoForge 26.3.0.118 / Java 25.
- Migrated the build to ModDevGradle with the NeoForge 26.3 MDK conventions.
- Migrated mod metadata to `META-INF/neoforge.mods.toml`.
- Migrated configuration, events, commands, GameTests and saved data to the NeoForge 26.3 APIs.

### Added
- GitHub Actions workflow that builds and tests the mod on pushes and pull requests.
- GitHub Actions release workflow that builds the mod and attaches the jar to `v*` tag releases.

## [0.2.1]

### Added
- Initial playable MVP with persistent agents, roles, relationships, taxation, governance, culture, and an optional LLM planner.
