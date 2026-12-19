# Artisan Guilds

Free guilds for Paper 1.21+ with ranks, alliances, shared homes, chat and level-based storage.
Requires Java 21+ and Artisan 1.1.0+ (API 1.28.0). The bank also needs Vault and an economy provider.

[Install](docs/site/install.md) · [Settings](docs/site/configuration/settings.md) ·
[Commands](docs/site/commands.md) · [Placeholders](docs/site/placeholders.md)

## Build and test

```bash
bash ./gradlew :artisan-guilds-plugin:build
```

The plugin builds to `plugin/build/libs/ArtisanGuilds-<version>.jar`. Gradle downloads the Artisan API
version in `gradle.properties` from `repo.artisanmc.net/releases`.

The optional `guildquests/` bridge requires local MSQuests artifacts. The release workflow builds
only the main plugin.
