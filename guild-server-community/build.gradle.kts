import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    alias(libs.plugins.spring.boot)
}

description = "Community edition of the DSH Session Guild hub: node directory, quest relay, report fan-out"

dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(project(":guild-api"))

    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-r2dbc")

    // Reactive H2: the app never opens a JDBC connection. Schema changes are
    // applied by the versioned R2DBC migrator described in docs/architecture.md.
    implementation("io.r2dbc:r2dbc-h2")
    implementation("io.r2dbc:r2dbc-pool")
    runtimeOnly("com.h2database:h2")

    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.projectreactor:reactor-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

springBoot {
    // The class lands with the first vertical slice. Keeping the contract in
    // the build now means the Docker image name and entry point do not move.
    mainClass.set("io.github.hanbernate.guild.server.GuildServerApplication")
}

tasks.named<BootJar>("bootJar") {
    archiveFileName.set("guild-server-community.jar")
}

// The boot jar is the only runnable artifact; a plain jar would be a
// classpath entry that cannot be started and only confuses deployment.
tasks.named<Jar>("jar") {
    enabled = false
}
