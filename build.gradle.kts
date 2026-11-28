import io.papermc.paperweight.userdev.ReobfArtifactConfiguration

plugins {
    java
    id("io.papermc.paperweight.userdev") version "1.7.1"
}

group = "com.revivemereplica"
version = "1.0.0"
description = "Replika independen mekanisme revive/down ala plugin ReviveMe (faviorivarola v0.4.4) " +
        "untuk Paper 1.21.1 — ditulis ulang dari nol (clean-room), bukan rilis resmi ReviveMe."

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Dev bundle ini sudah menyertakan Paper API + seluruh kelas internal server
    // (NMS) dalam mapping Mojang resmi, khusus untuk build 1.21.1-R0.1-SNAPSHOT.
    // JANGAN tambahkan dependency "io.papermc.paper:paper-api" terpisah,
    // dev bundle ini sudah mencakupnya sepenuhnya.
    paperweight.paperDevBundle("1.21.1-R0.1-SNAPSHOT")
}

// Target kita murni Paper 1.21.1 (bukan Spigot/CraftBukkit polos), jadi output
// jar sudah langsung memakai mapping Mojang tanpa perlu tahap reobfuscate
// terpisah ke mapping Spigot lama.
paperweight.reobfArtifactConfiguration.set(ReobfArtifactConfiguration.MOJANG_PRODUCTION)

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(21)
    }
    processResources {
        val props = mapOf("version" to version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        from(sourceSets.main.get().resources.srcDirs) {
            include("plugin.yml")
            expand(props)
        }
    }
    jar {
        archiveBaseName.set("ReviveMeReplica")
    }
    // Task yang benar-benar menghasilkan jar siap pasang (sudah di-remap ke
    // mapping Mojang production). INI file jar yang dipasang ke folder plugins/.
    build {
        dependsOn("reobfJar")
    }
}
