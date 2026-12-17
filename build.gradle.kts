plugins {
    base
}

allprojects {
    group = "com.zoho.deluge"
    version = "1.0.1-beta"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java-library")

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 21
    }
}

val lspDependency = tasks.register<Sync>("lspDependency") {
    group = "distribution"
    description = "Collects the language server jars and their runtime dependencies into build/lsp/dependency."
    val extension = project(":extension")
    from(extension.tasks.named("jar"))
    from(extension.configurations.named("runtimeClasspath"))
    into(layout.buildDirectory.dir("lsp/dependency"))
}

tasks.named("assemble") {
    dependsOn(lspDependency)
}
