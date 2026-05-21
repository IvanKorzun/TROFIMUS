package com.dbmslabs.routes

import com.dbmslabs.models.ConsoleOutput
import com.dbmslabs.models.ConsoleRequest
import com.dbmslabs.models.ExecuteRequest
import com.dbmslabs.models.ServerInfoRequest
import com.dbmslabs.models.ServerInfoResponse
import com.dbmslabs.services.ExecutionService
import com.dbmslabs.services.OrchestrationService
import com.dbmslabs.services.TaskRepository
import com.dbmslabs.services.ValidationService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun Route.taskRoutes(
    taskRepository: TaskRepository,
    orchestrationService: OrchestrationService,
    validationService: ValidationService,
    executionService: ExecutionService
) {
    route("/api") {
        get("/tasks") {
            val tasks = taskRepository.getAllTasks()
            call.respond(tasks)
        }

        post("/server-info") {
            try {
                val request = call.receive<ServerInfoRequest>()
                val saPassword = request.parameters["saPassword"] ?: "StrongP@ssw0rd!"
                val port = if (request.targetContainer == "sql-secondary") request.parameters["secondaryPort"] ?: "1434" else request.parameters["primaryPort"] ?: "1433"
                
                val isDocker = System.getenv("KTOR_ENV") == "production"
                val host = if (isDocker) "host.docker.internal" else "localhost"
                
                // loginTimeout=2 позволяет UI не зависать надолго, если сервер еще не запущен
                val url = "jdbc:sqlserver://$host:$port;encrypt=false;user=sa;password=$saPassword;loginTimeout=2;"

                var serverName: String? = null
                
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        java.sql.DriverManager.getConnection(url).use { conn ->
                            conn.createStatement().use { stmt ->
                                stmt.executeQuery("SELECT @@SERVERNAME").use { rs ->
                                    if (rs.next()) {
                                        serverName = rs.getString(1)
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        // Игнорируем ошибку, если контейнер еще не поднят
                    }
                }
                
                call.respond(ServerInfoResponse(serverName = serverName))
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, ServerInfoResponse(null, e.message))
            }
        }

        post("/console-stream") {
            try {
                val request = call.receive<ConsoleRequest>()
                val logChannel = Channel<ConsoleOutput>(Channel.UNLIMITED)
                val saPassword = request.parameters["saPassword"] ?: "StrongP@ssw0rd!"

                launch {
                    try {
                        executionService.executeRawSqlStream(
                            sql = request.sql,
                            server = "localhost",
                            user = "sa",
                            pass = saPassword,
                            logChannel = logChannel,
                            targetContainer = request.targetContainer,
                            parameters = request.parameters
                        )
                    } finally {
                        logChannel.close()
                    }
                }

                call.response.cacheControl(CacheControl.NoCache(null))
                call.respondTextWriter(contentType = ContentType.Text.EventStream) {
                    for (output in logChannel) {
                        val jsonLog = Json.encodeToString(output)
                        write("data: $jsonLog\n\n")
                        flush()
                    }
                }
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to (e.message ?: "Unknown error")))
            }
        }

        post("/execute-stream") {
            try {
                val request = call.receive<ExecuteRequest>()
                val logChannel = Channel<String>(Channel.UNLIMITED)

                launch {
                    orchestrationService.executeTasksStream(request, logChannel)
                }

                call.response.cacheControl(CacheControl.NoCache(null))
                call.respondTextWriter(contentType = ContentType.Text.EventStream) {
                    for (logLine in logChannel) {
                        val jsonLog = Json.encodeToString(logLine)
                        write("data: $jsonLog\n\n")
                        flush()
                    }
                }
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to (e.message ?: "Unknown error")))
            }
        }

        post("/down-stream") {
            try {
                val request = call.receive<ExecuteRequest>()
                val logChannel = Channel<String>(Channel.UNLIMITED)

                launch {
                    orchestrationService.executeDownStream(request, logChannel)
                }

                call.response.cacheControl(CacheControl.NoCache(null))
                call.respondTextWriter(contentType = ContentType.Text.EventStream) {
                    for (logLine in logChannel) {
                        val jsonLog = Json.encodeToString(logLine)
                        write("data: $jsonLog\n\n")
                        flush()
                    }
                }
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to (e.message ?: "Unknown error")))
            }
        }

        post("/generate-zip") {
            try {
                val request = call.receive<ExecuteRequest>()
                if (request.format == "pdf") {
                    val pdfBytes = orchestrationService.generatePdf(request)
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, "report.pdf").toString()
                    )
                    call.respondBytes(pdfBytes, ContentType.Application.Pdf)
                } else {
                    val zipBytes = orchestrationService.generateZip(request)
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, "sql-labs-scripts.zip").toString()
                    )
                    call.respondBytes(zipBytes, ContentType.Application.Zip)
                }
            } catch (e: Exception) {
                println("Route Error: ${e.message}")
                e.printStackTrace()
                call.respond(HttpStatusCode.BadRequest, e.message ?: "Internal Error")
            }
        }

        post("/validate") {
            try {
                val request = call.receive<ExecuteRequest>()
                val results = validationService.validateTasks(request)
                call.respond(results)
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to (e.message ?: "Unknown error")))
            }
        }

        post("/download-file") {
            try {
                val request = call.receive<kotlinx.serialization.json.JsonObject>()
                val fileName = request["fileName"]?.let { 
                    if (it is kotlinx.serialization.json.JsonPrimitive) it.content else null 
                } ?: throw IllegalArgumentException("fileName is required")
                
                val paramsObj = request["parameters"] as? kotlinx.serialization.json.JsonObject
                val params = paramsObj?.mapValues { 
                    val value = it.value
                    if (value is kotlinx.serialization.json.JsonPrimitive) value.content else value.toString()
                } ?: emptyMap()
                
                val fileBytes = orchestrationService.generateSingleFile(fileName, params)
                if (fileBytes != null) {
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, fileName).toString()
                    )
                    call.respondBytes(fileBytes, ContentType.Text.Plain)
                } else {
                    call.respond(HttpStatusCode.NotFound, "File not found in task templates")
                }
            } catch (e: Exception) {
                println("Download File Error: ${e.message}")
                e.printStackTrace()
                call.respond(HttpStatusCode.InternalServerError, e.message ?: "Error")
            }
        }

        get("/download-lab/{labId}") {
            try {
                val labId = call.parameters["labId"]?.toIntOrNull() 
                    ?: throw IllegalArgumentException("Invalid labId")
                
                if (labId !in 1..7) {
                    call.respond(HttpStatusCode.BadRequest, "Only labs 1-7 are supported")
                    return@get
                }
                
                val paramsMap = mutableMapOf<String, String>()
                call.request.queryParameters.forEach { key, values ->
                    paramsMap[key] = values.firstOrNull() ?: ""
                }
                val zipBytes = orchestrationService.generateLabSqlZip(labId, paramsMap)
                
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, "lab${labId}_ssms_scripts.zip").toString()
                )
                call.respondBytes(zipBytes, ContentType.Application.Zip)
            } catch (e: Exception) {
                println("Download Lab Error: ${e.message}")
                e.printStackTrace()
                call.respond(HttpStatusCode.InternalServerError, e.message ?: "Error")
            }
        }
    }
}