// ArtisanGuilds, the guilds plugin on Artisan (successor of MSGuilds).

allprojects {
    group = "com.github.ibanetchep"
    // A release sets it from its tag v<version> (-PpluginVersion, .github/workflows/release.yml).
    version = (findProperty("pluginVersion") as String?) ?: "2.0.0-SNAPSHOT"
}
