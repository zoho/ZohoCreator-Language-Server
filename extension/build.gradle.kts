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
