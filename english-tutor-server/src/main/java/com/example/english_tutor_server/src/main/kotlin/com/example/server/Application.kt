package com.example.english_tutor_server.src.main.kotlin.com.example.server

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import com.example.english_tutor_server.src.main.kotlin.com.example.server.plugins.configureSerialization
import com.example.english_tutor_server.src.main.kotlin.com.example.server.plugins.configureUserRoutes
import com.example.english_tutor_server.src.main.kotlin.com.example.server.routes.configureLessonRoutes


fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        configureSerialization()
        configureLessonRoutes()
        configureUserRoutes()
    }.start(wait = true)
}