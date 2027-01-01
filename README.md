# Artisan Guilds

Free guilds for Paper and Folia 1.21+ with ranks, alliances, shared homes, chat and level-based storage.
Requires Java 21+ and the free [Artisan](https://artisanmc.net/modules/artisan/) 2.0.0+ (API 2.0.0). The bank also needs Vault and an economy provider.

[Install](docs/site/install.md) · [Settings](docs/site/configuration/settings.md) ·
[Commands](docs/site/commands.md) · [Placeholders](docs/site/placeholders.md)

Manage settings and translations in the `guilds` project in the Artisan editor.
See [upgrading](docs/site/install.md#coming-from-an-older-version) for migration from Artisan 1.x.

New projects use the same eight menus and four dialogs on Java and Bedrock. The menus include
tap controls and work even when a player loads a resource pack without a guild theme.
Install a theme separately to change their appearance. Upgrades leave any existing
`variants.yml`, Bedrock and textured menus, components and icons in place. Server rules can
still select those menus.

## Build and test

```bash
bash ./gradlew :artisan-guilds-plugin:build
```

The plugin builds to `plugin/build/libs/ArtisanGuilds-<version>.jar`. Gradle downloads the Artisan API
version in `gradle.properties` from `repo.artisanmc.net/releases`.

Guild quests are in [ArtisanQuests](https://github.com/artisanmc/artisan-quests), which compiles against this plugin's API.
