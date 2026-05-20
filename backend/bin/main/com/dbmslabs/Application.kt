package com.dbmslabs

import freemarker.cache.ClassTemplateLoader
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.freemarker.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import com.dbmslabs.routes.taskRoutes

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    install(CORS) {
        anyHost() // For development only. In production, specify allowed hosts.
        allowHeader(io.ktor.http.HttpHeaders.ContentType)
        allowHeader(io.ktor.http.HttpHeaders.Accept)
        allowHeader(io.ktor.http.HttpHeaders.Authorization)
        allowMethod(io.ktor.http.HttpMethod.Options)
        allowMethod(io.ktor.http.HttpMethod.Get)
        allowMethod(io.ktor.http.HttpMethod.Post)
        allowMethod(io.ktor.http.HttpMethod.Put)
        allowMethod(io.ktor.http.HttpMethod.Delete)
        allowMethod(io.ktor.http.HttpMethod.Patch)
    }

    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        })
    }

    install(FreeMarker) {
        templateLoader = ClassTemplateLoader(this::class.java.classLoader, "templates")
    }

    val taskRepository = com.dbmslabs.services.TaskRepository()
    val dependencyResolver = com.dbmslabs.services.DependencyResolver(taskRepository)
    
    val freemarkerConfig = freemarker.template.Configuration(freemarker.template.Configuration.VERSION_2_3_32).apply {
        templateLoader = freemarker.cache.ClassTemplateLoader(this::class.java.classLoader, "templates")
        defaultEncoding = "UTF-8"
    }
    val templateService = com.dbmslabs.services.TemplateService(freemarkerConfig)
    val executionService = com.dbmslabs.services.ExecutionService()
    val terminalImageService = com.dbmslabs.services.TerminalImageService()
    val orchestrationService = com.dbmslabs.services.OrchestrationService(
        taskRepository, dependencyResolver, templateService, executionService, terminalImageService
    )
    val validationService = com.dbmslabs.services.ValidationService(taskRepository, templateService)

    routing {
        taskRoutes(taskRepository, orchestrationService, validationService, executionService)
    }
}
