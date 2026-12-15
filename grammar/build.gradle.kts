val antlrTool: Configuration by configurations.creating

dependencies {
    antlrTool(libs.antlr4.tool)
    api(libs.antlr4.runtime)
}

val grammarDir = layout.projectDirectory.dir("src/main/antlr")
val generatedDir = layout.buildDirectory.dir("generated-src/antlr/main")
val grammarPackage = "com.zoho.deluge.v1.generator.antlr4.grammar"

val generateGrammar = tasks.register<JavaExec>("generateGrammar") {
    val grammarFiles = listOf("DelugeV1Lexer.g4", "DelugeV1Parser.g4", "DelugeV1ApplicationParser.g4")
    inputs.dir(grammarDir)
    outputs.dir(generatedDir)

    classpath = antlrTool
    mainClass.set("org.antlr.v4.Tool")
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "-no-listener",
            "-visitor",
            "-Dlanguage=Java",
            "-package", grammarPackage,
            "-lib", grammarDir.asFile.absolutePath,
            "-o", generatedDir.get().dir(grammarPackage.replace('.', '/')).asFile.absolutePath,
        ) + grammarFiles.map { grammarDir.file(it).asFile.absolutePath }
    })
}

sourceSets {
    main {
        java.srcDir(generatedDir)
    }
}

tasks.named<JavaCompile>("compileJava") {
    dependsOn(generateGrammar)
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("delugev1javaimpl")
}
