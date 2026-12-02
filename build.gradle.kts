plugins {
    java
}

group = "pl.authlimbo"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Jeśli 26.3 nie zostanie znalezione, zmień na 26.2.build.+ (lub 26.1.2.build.+)
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    compileOnly("org.apache.logging.log4j:log4j-core:2.24.3")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveBaseName.set("AuthLimbo")
}
