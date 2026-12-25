import org.gradle.language.jvm.tasks.ProcessResources
import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    alias(libs.plugins.spring.boot)
}

description = "Community edition of the DSH Session Guild hub: node directory, commission relay, report fan-out"

dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(project(":guild-api"))

    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.hibernate.validator:hibernate-validator")
    implementation(libs.springdoc.openapi.starter.webflux.ui)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    // JPA annotations are mapping metadata only, exactly as QuantTrade does it:
    // no Hibernate and no Spring Data JPA on the classpath. SQL is JdbcTemplate.
    implementation("jakarta.persistence:jakarta.persistence-api")

    // H2 file storage. Schema is applied by the idempotent classpath:schema.sql;
    // there is no Flyway history table in the community edition.
    runtimeOnly("com.h2database:h2")

    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.projectreactor:reactor-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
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

// ---------------------------------------------------------------------------
// Vue 3 console (web/): Vite base is /admin/, so dist/ is copied into
// classpath:/static/admin and served from the same origin as /api/web.
//
//   ./gradlew :guild-server-community:bootJar                 -> npm ci + npm run build
//   ./gradlew :guild-server-community:bootJar -PskipWeb       -> Java-only, no web assets
//   ./gradlew :guild-server-community:bootJar -PwebPrebuilt   -> use existing web/dist (Docker)
// ---------------------------------------------------------------------------
val webDir = rootProject.file("web")
val webEnabled = !project.hasProperty("skipWeb")
val webPrebuilt = project.hasProperty("webPrebuilt")

tasks.register<Exec>("webInstall") {
    group = "web"
    description = "安装 web/ 前端依赖 (npm ci)"
    workingDir(webDir)
    commandLine("npm", "ci", "--no-audit", "--no-fund")
    inputs.files(file("${webDir}/package.json"), file("${webDir}/package-lock.json"))
    outputs.dir(file("${webDir}/node_modules"))
    enabled = webEnabled && !webPrebuilt
}

tasks.register<Exec>("webBuild") {
    group = "web"
    description = "构建 web/ 前端 (npm run build)"
    dependsOn("webInstall")
    workingDir(webDir)
    commandLine("npm", "run", "build")
    inputs.files(
        file("${webDir}/package.json"),
        file("${webDir}/package-lock.json"),
        file("${webDir}/index.html"),
        file("${webDir}/vite.config.ts"),
        file("${webDir}/tsconfig.json")
    )
    inputs.dir(file("${webDir}/src"))
    outputs.dir(file("${webDir}/dist"))
    enabled = webEnabled && !webPrebuilt
}

tasks.named<ProcessResources>("processResources") {
    if (webEnabled) {
        dependsOn("webBuild")
        from("${webDir}/dist") {
            into("static/admin")
        }
    }
}
