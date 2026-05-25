package com.example.english_tutor_server.src.main.kotlin.com.example.server.plugins

import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.configureUserRoutes() {
    routing {
        route("/api/user") {
            get("/profile") {
                call.respondText("User profile endpoint (not implemented)")
            }
        }
    }
}