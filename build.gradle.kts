plugins {
    java
    id("com.gradleup.shadow") version "9.4.1"
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "fr.thomas"
version = "1.0.0-SNAPSHOT"
description = "Daily quest plugin for Paper servers"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Paper API — fourni par le serveur, ne pas inclure dans le fat-jar
    compileOnly("io.papermc.paper:paper-api:26.1.2.build.+")

    // Connection pool — inclus dans le fat-jar (shadow)
    implementation("com.zaxxer:HikariCP:7.0.2")

    // Driver PostgreSQL — inclus dans le fat-jar
    implementation("org.postgresql:postgresql:42.7.10")

    // Driver SQLite — inclus dans le fat-jar (fallback sans BDD externe)
    implementation("org.xerial:sqlite-jdbc:3.53.0.0")
}

tasks {
    // Compilation Java : activer les paramètres de méthode pour les logs
    compileJava {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    // Fat-jar via Shadow : on fusionne les drivers et HikariCP dans le jar final
    shadowJar {
        archiveClassifier.set("") // pas de suffixe "-all"

        // Relocaliser HikariCP pour éviter les conflits avec d'autres plugins
        relocate("com.zaxxer.hikari", "fr.thomas.questmanager.libs.hikari")

        // Fusionner le fichier de service JDBC (nécessaire pour SQLite)
        mergeServiceFiles()
    }

    // La tâche 'build' doit produire le shadowJar
    build {
        dependsOn(shadowJar)
    }

    // Lancement du serveur Paper de test avec le plugin
    runServer {
        minecraftVersion("26.1.1")
        // Acceptation automatique de l'EULA pour le dev
        jvmArgs("-Dcom.mojang.eula.agree=true")
    }
}