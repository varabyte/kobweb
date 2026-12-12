plugins {
    id("kobweb-compilation-settings")
    id("kobweb-gradle-plugin-compatibility")
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlinx.serialization)
    id("com.varabyte.kobweb.internal.publish")
}

group = "com.varabyte.kobweb"
version = libs.versions.kobweb.framework.get()

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(projects.common.kobwebCommon)

    testImplementation(kotlin("test"))
    testImplementation(libs.truthish)
}

kobwebPublication {
    artifactName.set("Kobweb Processor Common")
    artifactId.set("kobweb-processor-common")
    description.set("Common code shared between KSP and Gradle code responsible for processing a Kobweb project")
}
