plugins {
    `java-library`
    `maven-publish`
}

description = "Wire contracts shared by the community and enterprise guild servers"

java {
    withSourcesJar()
    withJavadocJar()
}

dependencies {
    // Deliberately empty: this artifact is the protocol, not a framework.
    // Adding a runtime dependency here makes every edition inherit it.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "guild-api"
        }
    }
}
