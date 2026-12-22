# Artisan Guilds

Free guilds for Paper 1.21+ with ranks, alliances, shared homes, chat and level-based storage.
Requires Java 21+ and Artisan 2.0.0+ (API 2.0.0). The bank also needs Vault and an economy provider.

[Install](docs/site/install.md) · [Settings](docs/site/configuration/settings.md) ·
[Commands](docs/site/commands.md) · [Placeholders](docs/site/placeholders.md)

Manage settings and translations in the `guilds` project in the Artisan editor.
See [upgrading](docs/site/install.md#updates) for migration from Artisan 1.x.

## Build and test

```bash
bash ./gradlew :artisan-guilds-plugin:build
```

The plugin builds to `plugin/build/libs/ArtisanGuilds-<version>.jar`. Gradle downloads the Artisan API
version in `gradle.properties` from `repo.artisanmc.net/releases`.

The optional `guildquests/` bridge requires [local ArtisanQuests artifacts](guildquests/README.md). The release workflow builds
only the main plugin.
