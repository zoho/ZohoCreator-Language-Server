dependencies {
    api(project(":grammar"))
    api(libs.lsp4j)
    api(libs.lsp4j.jsonrpc)
    implementation(libs.gson)
    implementation(libs.org.json)
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("delugeLanguageServer")
}
