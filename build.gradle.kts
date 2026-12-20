plugins { java }

group = "dev.toka"
version = "1.0.0-SNAPSHOT.5"

repositories {
    mavenCentral()
    maven("https://jitpack.io")
    maven("https://repo.opencollab.dev/maven-releases/")
    maven("https://repo.opencollab.dev/maven-snapshots/")
    maven("https://repo.luminiadev.com/snapshots")
}

// The server provides the core; the plugin ships no other libraries.
val core = "com.koshakmine:Lumi:1.1.0-SNAPSHOT"

dependencies {
    compileOnly(core)
    testImplementation(core)
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.mockito:mockito-core:5.15.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.processResources {
    val values = mapOf("version" to project.version)
    inputs.properties(values)
    filesMatching("plugin.yml") { expand(values) }
}

tasks.jar {
    from("LICENSE")
}

tasks.test {
    useJUnitPlatform()
    val temporary = layout.buildDirectory.dir("tmp/tests").get().asFile
    systemProperty("java.io.tmpdir", temporary.absolutePath)
    doFirst { temporary.mkdirs() }
}

tasks.register<JavaExec>("benchmarkWrites") {
    group = "verification"
    description = "Compare block-write bookkeeping against its previous implementation"
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "dev.toka.worldedit.engine.BlockWritesBenchmark"
    maxHeapSize = "512m"
}
