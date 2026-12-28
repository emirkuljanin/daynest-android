plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.junit)
}

tasks.test {
    workingDir = rootDir
    inputs.files(rootProject.fileTree("app/src/main") {
        include("**/*.kt", "AndroidManifest.xml")
    }).withPropertyName("appSources").withPathSensitivity(PathSensitivity.RELATIVE)
    testLogging { events("failed") }
}
