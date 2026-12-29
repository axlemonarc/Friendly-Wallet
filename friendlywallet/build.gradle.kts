plugins {
    java
    id("com.gradleup.shadow") version "9.3.1"
}

group = "com.friendlywallet"
version = (findProperty("pluginVersion") as String?) ?: "1.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.nightexpressdev.com/releases")
    maven("https://api.modrinth.com/maven")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7") {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    // SQLite JDBC is already bundled inside Paper 1.21.11; compileOnly keeps the jar lightweight.
    compileOnly("org.xerial:sqlite-jdbc:3.47.2.0")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveFileName.set("FriendlyWallet-${project.version}.jar")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}
