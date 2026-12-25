plugins {
    `java-library`
    `maven-publish`
}

description = "HTTP, Swagger and orchestrator contracts shared by the guild server editions"

java {
    withSourcesJar()
    withJavadocJar()
}

dependencies {
    // The API module owns the HTTP contract and the orchestrator interfaces.
    // Spring WebFlux supplies the endpoint annotations and reactive types; the
    // Swagger annotations are what springdoc reads in either edition.
    api(platform(libs.spring.boot.bom))
    api("org.springframework:spring-webflux")
    api(libs.swagger.annotations)
    api(libs.jsonbom)
    api("com.fasterxml.jackson.core:jackson-annotations")
    api("jakarta.validation:jakarta.validation-api")
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(libs.junit.jupiter)
    testImplementation("org.springframework:spring-test")
    testImplementation("org.springframework:spring-context")
    testImplementation("tools.jackson.core:jackson-databind")
    testRuntimeOnly(libs.junit.platform.launcher)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "guild-api"
            pom {
                name.set("Guild API")
                description.set(
                    "HTTP endpoints, Swagger annotations, wire records and orchestrator " +
                        "contracts shared by the community and enterprise guild servers"
                )
                url.set("https://github.com/hanbernate/session-guild-server-community")
                developers {
                    developer {
                        id.set("hanbernate")
                        name.set("HanbernateLiu")
                    }
                }
                scm {
                    connection.set("scm:git:git@github.com:hanbernate/session-guild-server-community.git")
                    developerConnection.set("scm:git:ssh://git@github.com/hanbernate/session-guild-server-community.git")
                    url.set("https://github.com/hanbernate/session-guild-server-community")
                }
            }
        }
    }
}
