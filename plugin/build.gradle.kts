plugins {
    java
    `maven-publish`
}

val artisanApiVersion: String by project

repositories {
    mavenCentral()
    mavenLocal()
    maven { url = uri("https://repo.papermc.io/repository/maven-public/") }
    maven { url = uri("https://repo.artisanmc.net/releases") }
    maven { url = uri("https://jitpack.io") }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    // Artisan is required and provides its API at runtime: never shaded.
    compileOnly("net.artisanmc:artisan-core-api:$artisanApiVersion")
    // Optional at runtime (softdepend): the bank needs an economy.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7") { isTransitive = false }

    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("net.artisanmc:artisan-core-api:$artisanApiVersion")
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.1")
    testImplementation("com.h2database:h2:2.3.232")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.1")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.processResources {
    val props = mapOf("version" to project.version, "artisanApiVersion" to artisanApiVersion)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching(listOf("paper-plugin.yml", "META-INF/artisan-api-version")) {
        expand(props)
    }
}

tasks.test {
    val pluginJar = tasks.jar.flatMap { it.archiveFile }
    inputs.file(pluginJar)
    systemProperty("pluginJar", pluginJar.get().asFile)
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.jar {
    archiveFileName.set("ArtisanGuilds-${project.version}.jar")
}

// Plugins that integrate with ArtisanGuilds (ArtisanLands, ArtisanQuests) compile against this jar,
// published as net.artisanmc:artisan-guilds on repo.artisanmc.net (snapshots from main, releases from
// a tag v<version>: .github/workflows/release.yml). It is the plugin itself: they use
// com.github.ibanetchep.artisanguilds.api only.
java {
    withSourcesJar()
}

publishing {
    publications {
        create<MavenPublication>("plugin") {
            groupId = "net.artisanmc"
            artifactId = "artisan-guilds"
            from(components["java"])
            pom {
                name.set("ArtisanGuilds")
                description.set("Guilds for Paper, an Artisan add-on (formerly MSGuilds).")
                url.set("https://github.com/artisanmc/artisan-guilds")
            }
        }
    }
    repositories {
        maven {
            name = "artisanRepo"
            val channel = if (version.toString().endsWith("SNAPSHOT")) "snapshots" else "releases"
            url = uri("https://repo.artisanmc.net/$channel")
            credentials {
                username = providers.gradleProperty("artisanRepoUsername").orNull
                password = providers.gradleProperty("artisanRepoPassword").orNull
            }
        }
    }
}
