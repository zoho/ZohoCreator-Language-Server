dependencies {
    implementation(project(":langserver"))
    implementation(libs.lsp4j)
    implementation(libs.lsp4j.jsonrpc)
    implementation(libs.gson)
    implementation(libs.org.json)
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("delugeExtension")
    manifest {
        attributes("Main-Class" to "com.zoho.deluge.extension.DelugeLanguageMergedLauncher")
    }
}

val standaloneJar = tasks.register<Jar>("standaloneJar") {
    group = "distribution"
    description = "Builds one runnable jar with the language server and all its dependencies."
    archiveFileName.set("zoho-creator-language-server-${project.version}.jar")
    destinationDirectory.set(rootProject.layout.buildDirectory.dir("release"))
    manifest {
        attributes(
            "Main-Class" to "com.zoho.deluge.extension.DelugeLanguageMergedLauncher",
            "Implementation-Title" to "Zoho Creator Language Server",
            "Implementation-Version" to project.version,
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    val runtime = configurations.runtimeClasspath
    dependsOn(runtime)
    from({ runtime.get().map { if (it.isDirectory) it else zipTree(it) } }) {
        exclude(
            "META-INF/MANIFEST.MF",
            "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/*.EC",
            "module-info.class", "META-INF/versions/*/module-info.class",
        )
    }
}

tasks.named("assemble") {
    dependsOn(standaloneJar)
}
