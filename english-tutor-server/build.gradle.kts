plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    application
}

group = "com.example.server"
version = "1.0.0"

application {
    mainClass.set("com.example.server.ApplicationKt")
}

dependencies {
    implementation("io.ktor:ktor-server-core:3.5.0")
    implementation("io.ktor:ktor-server-netty:3.5.0")
    implementation("io.ktor:ktor-server-content-negotiation:3.5.0")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.0.3")
    implementation("org.languagetool:languagetool-core:6.8")
    implementation("org.languagetool:language-en:6.8")
}