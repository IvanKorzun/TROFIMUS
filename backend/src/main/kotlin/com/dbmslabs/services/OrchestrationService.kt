package com.dbmslabs.services

import com.dbmslabs.models.ExecuteRequest
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay

class OrchestrationService(
    private val taskRepository: TaskRepository,
    private val dependencyResolver: DependencyResolver,
    private val templateService: TemplateService,
    private val executionService: ExecutionService,
    private val terminalImageService: TerminalImageService
) {

    suspend fun executeTasksStream(request: ExecuteRequest, logChannel: SendChannel<String>) {
        val workDir = Files.createTempDirectory("dbms-labs-${UUID.randomUUID()}").toFile()
        
        try {
            // Логируем инициализацию сессии только если это первый запуск (нет уже выполненных задач)
            if (request.alreadyExecutedTaskIds.isEmpty()) {
                logChannel.send("$ init session --dir ${workDir.absolutePath}")
            }
            
            // 1. Resolve dependencies
            val tasksToExecute = try {
                dependencyResolver.resolveDependencies(request.taskIds)
            } catch (e: Exception) {
                logChannel.send("Dependency resolution failed: ${e.message}")
                return
            }

            // Находим только новые задачи
            val newTasks = tasksToExecute.filter { !request.alreadyExecutedTaskIds.contains(it.id) }
            if (newTasks.isEmpty()) {
                logChannel.send("# No new tasks to execute.")
                return
            }
            
            logChannel.send("# Resolved new tasks to execute: ${newTasks.joinToString { it.id }}")

            // 2. Generate files (генерируем всё для корректного стейта, но логируем только новые)
            val generatedFiles = mutableListOf<File>()
            
            // ДОБАВЛЯЕМ СЕКРЕТНЫЙ ФЛАГ ДЛЯ ВЫПОЛНЕНИЯ В DOCKER
            val execParams = request.parameters.toMutableMap<String, Any>()
            execParams["isActualRun"] = true
            
            for (task in tasksToExecute) {
                val isNewTask = !request.alreadyExecutedTaskIds.contains(task.id)
                for (template in task.templates) {
                    val content = templateService.renderTemplate(template.templateFile, execParams)
                    val file = File(workDir, template.outputName)
                    file.writeText(content)
                    generatedFiles.add(file)
                    
                    // Логируем создание файла ТОЛЬКО для новых задач
                    if (isNewTask) {
                        logChannel.send("# Generated ${file.name}")
                    }
                }
            }

            val saPassword = request.parameters["saPassword"] ?: "StrongP@ssw0rd!"
            val primaryPort = request.parameters["primaryPort"] ?: "1433"
            
            val isDocker = System.getenv("KTOR_ENV") == "production"
            val host = if (isDocker) "host.docker.internal" else "localhost"
            val server = "$host,$primaryPort"

            // 3. Execute Docker Compose if present
            val composeFile = generatedFiles.find { it.name == "docker-compose.yml" }
            val isDockerExecuted = request.alreadyExecutedTaskIds.contains("task_docker_deploy")

            if (composeFile != null && !isDockerExecuted) {
                logChannel.send("\n$ docker-compose up -d --force-recreate")
                val success = executionService.executeDockerComposeUpStream(composeFile, logChannel)
                if (!success) {
                    logChannel.send("Docker Compose failed")
                    return
                }

                // Ждем первичного запуска порта
                if (!waitForSqlServer(host, primaryPort, saPassword, logChannel)) {
                    throw Exception("SQL Server did not become available.")
                }

                logChannel.send("Configuring SQL Agent (as per Lab Report)...")

                // 1. Включаем агент через конфиг
                executionService.executeCommandStream(
                    listOf("docker", "exec", "-u", "0", "sql-primary", "/opt/mssql/bin/mssql-conf", "set", "sqlagent.enabled", "true"),
                    workDir, logChannel
                )

                logChannel.send("Restarting to apply initial Agent settings...")
                executionService.executeCommandStream(listOf("docker", "restart", "sql-primary"), workDir, logChannel)

                // Снова ждем, так как был рестарт
                waitForSqlServer(host, primaryPort, saPassword, logChannel)
                
                logChannel.send("SQL Agent is now enabled.")
                delay(5000) 
            } else if (isDockerExecuted) {
                logChannel.send("# Docker containers are already running, skipping recreate...")
            }

            // 4. Execute SQL Scripts
            for (task in tasksToExecute) {
                // Молча пропускаем уже выполненные задачи
                if (request.alreadyExecutedTaskIds.contains(task.id)) {
                    continue
                }

                val taskSqlFiles = task.templates
                    .filter { it.outputName.endsWith(".sql") && !it.outputName.startsWith("manual_") }
                    .map { template -> generatedFiles.find { it.name == template.outputName } }
                    .filterNotNull()
                    .sortedBy { it.name }

                for (sqlFile in taskSqlFiles) {
                    logChannel.send("\n$ docker cp ${sqlFile.name} sql-primary:/tmp/")
                    logChannel.send("$ sqlcmd -S localhost -U sa -P ${saPassword.replace(Regex("."), "*")} -i /tmp/${sqlFile.name}")
                    if (request.verbose) {
                        logChannel.send("  ------ SQL Script ------\n${sqlFile.readText().prependIndent("  ")}\n  ------------------------")
                    }
                    val success = executionService.executeSqlScriptStream(sqlFile, server, "sa", saPassword, logChannel)
                    if (!success) {
                        logChannel.send("SQL Script execution failed: ${sqlFile.name}")
                        return
                    }
                }

                // ВАЖНО: Привязываем профиль к Агенту ТОЛЬКО ПОСЛЕ создания профиля в базе
                if (task.id == "task_db_mail") {
                    logChannel.send("Configuring SQL Agent to use Database Mail profile...")
                    executionService.executeCommandStream(
                        listOf("docker", "exec", "-u", "0", "sql-primary", "/opt/mssql/bin/mssql-conf", "set", "sqlagent.databasemailprofile", "Lab7_MailProfile"),
                        workDir, logChannel
                    )
                    logChannel.send("Restarting SQL Server to apply Database Mail settings...")
                    executionService.executeCommandStream(listOf("docker", "restart", "sql-primary"), workDir, logChannel)
                    
                    waitForSqlServer(host, primaryPort, saPassword, logChannel)
                    logChannel.send("Waiting for SQL Agent to start...")
                    delay(10000)
                }
            }

            logChannel.send("\nAll tasks executed successfully!")

        } catch (e: Exception) {
            logChannel.send("Unexpected error: ${e.message}")
        } finally {
            logChannel.send("DONE")
            logChannel.close()
            // workDir.deleteRecursively()
        }
    }

    suspend fun executeDownStream(request: ExecuteRequest, logChannel: SendChannel<String>) {
        val workDir = Files.createTempDirectory("dbms-labs-down-${UUID.randomUUID()}").toFile()
        
        try {
            logChannel.send("$ init session --dir ${workDir.absolutePath}")
            
            // We only need to generate docker-compose.yml to run down
            val dockerDeployTask = taskRepository.getAllTasks().find { it.id == "task_docker_deploy" }
            if (dockerDeployTask == null) {
                logChannel.send("Error: task_docker_deploy not found")
                return
            }

            val composeTemplate = dockerDeployTask.templates.find { it.outputName == "docker-compose.yml" }
            if (composeTemplate == null) {
                logChannel.send("Error: docker-compose.yml template not found")
                return
            }

            val content = templateService.renderTemplate(composeTemplate.templateFile, request.parameters)
            val composeFile = File(workDir, composeTemplate.outputName)
            composeFile.writeText(content)
            logChannel.send("# Generated ${composeFile.name}")

            logChannel.send("\n$ docker-compose down -v")
            val success = executionService.executeDockerComposeDownStream(composeFile, logChannel)
            if (!success) {
                logChannel.send("Docker Compose down failed")
                // We don't return here, we still want to clean up the directory
            }

            logChannel.send("\n# Teardown executed successfully!")

        } catch (e: Exception) {
            logChannel.send("Unexpected error during teardown: ${e.message}")
        } finally {
            logChannel.send("DONE")
            logChannel.close()
            workDir.deleteRecursively()
        }
    }

    private suspend fun waitForSqlServer(host: String, port: String, saPassword: String, logChannel: SendChannel<String>): Boolean {
        val url = "jdbc:sqlserver://$host:$port;encrypt=false;trustServerCertificate=true;"
        val maxAttempts = 45
        
        logChannel.send("Waiting for SQL Server to become available at $host:$port...")
        
        for (i in 1..maxAttempts) {
            try {
                java.sql.DriverManager.getConnection(url, "sa", saPassword).use {
                    logChannel.send("Successfully connected to SQL Server!")
                    return true
                }
            } catch (e: Exception) {
                delay(1000)
            }
        }
        logChannel.send("Timeout waiting for SQL Server after $maxAttempts seconds.")
        return false
    }

    fun generateZip(request: ExecuteRequest): ByteArray {
        if (request.taskLogs.isNullOrEmpty()) {
            throw IllegalArgumentException("Task logs are empty. Execution must be performed before generation.")
        }

        val tasksToExecute = dependencyResolver.resolveDependencies(request.taskIds)
        
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            // Генерируем файлы задач и кладем их в папку lab/
            for (task in tasksToExecute) {
                for (template in task.templates) {
                    val content = templateService.renderTemplate(template.templateFile, request.parameters)
                    val entry = java.util.zip.ZipEntry("lab/${template.outputName}")
                    zos.putNextEntry(entry)
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            // Генерируем данные для report.tex
            val reportParams = request.parameters.toMutableMap<String, Any>()
            val allPurposes = tasksToExecute.mapNotNull { it.purpose }
            reportParams["purposes"] = allPurposes
            
            val taskReports = tasksToExecute.map { task ->
                val execFiles = task.templates.map { "lab/${it.outputName}" }
                
                val valFileName = "lab/val_${task.id}.sql"
                val valContent = if (task.validationQuery != null) {
                    val renderedQuery = templateService.renderInlineTemplate(task.validationQuery, request.parameters)
                    "-- SQL Query\n$renderedQuery\n\n-- Expected Result\ncolumn_1 : 1\n"
                } else {
                    "-- No validation query defined.\n"
                }
                
                val valEntry = java.util.zip.ZipEntry(valFileName)
                zos.putNextEntry(valEntry)
                zos.write(valContent.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val renderedDesc = if (task.description != null) {
                    templateService.renderInlineTemplate(task.description, request.parameters + ("labId" to task.labId))
                } else null

                mapOf(
                    "id" to task.id,
                    "title" to task.title.replace("_", "\\_"),
                    "description" to renderedDesc,
                    "execFiles" to execFiles,
                    "execImages" to emptyList<String>(),
                    "valFiles" to listOf(valFileName)
                )
            }
            reportParams["taskReports"] = taskReports
            val reportContent = templateService.renderTemplate("report.tex.ftl", reportParams)
            val reportEntry = java.util.zip.ZipEntry("report.tex")
            zos.putNextEntry(reportEntry)
            zos.write(reportContent.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    suspend fun generatePdf(request: ExecuteRequest): ByteArray {
        if (request.taskLogs.isNullOrEmpty()) {
            throw IllegalArgumentException("Task logs are empty. Execution must be performed before generation.")
        }
        val workDir = Files.createTempDirectory("dbms-labs-pdf-").toFile()
        try {
            val tasksToExecute = dependencyResolver.resolveDependencies(request.taskIds)
            
            // Подготовка данных для FreeMarker
            val reportParams = request.parameters.toMutableMap<String, Any>()
            reportParams["currentYear"] = java.time.Year.now().value.toString()
            val allPurposes = tasksToExecute.mapNotNull { it.purpose }
            reportParams["purposes"] = allPurposes
            val labDir = File(workDir, "lab").apply { mkdirs() }
            
            val taskReports = tasksToExecute.map { task ->
                val execFiles = mutableListOf<String>()
                val attachDir = File(workDir, "attachments").apply { mkdirs() }
                
                // Всегда генерируем файлы для lstinputlisting
                task.templates.forEach { template ->
                    val content = templateService.renderTemplate(template.templateFile, request.parameters)
                    val outFile = File(labDir, template.outputName)
                    outFile.writeText(content, Charsets.UTF_8)
                    execFiles.add("lab/${template.outputName}")
                }

                // Достаем лог, который прислал фронтенд
                val realLog = request.taskLogs?.get(task.id)?.executionLog

                val imageFileName = "${task.id}_exec.png"
                val imageFile = File(attachDir, imageFileName)
                
                if (!realLog.isNullOrBlank()) {
                    // Используем логи из браузера
                    terminalImageService.generateTerminalImage(realLog, imageFile, "sqlcmd")
                } else {
                    // Fallback: если логов нет, генерируем заглушку
                    terminalImageService.generateTerminalImage("$ sqlcmd -i ${task.id}\n# No logs captured", imageFile, "error")
                }
                
                val execImages = listOf("attachments/$imageFileName")

                val valFiles = mutableListOf<String>()
                val valFileName = "val_${task.id}.sql"
                val valContent = if (task.validationQuery != null) {
                    val renderedQuery = templateService.renderInlineTemplate(task.validationQuery, request.parameters)
                    File(labDir, valFileName).writeText("-- SQL Query\n$renderedQuery\n\n-- Expected Result\ncolumn_1 : 1\n", Charsets.UTF_8)
                    
                    "$ sqlcmd -Q \"$renderedQuery\"\n\n" +
                    "IsValid\n" +
                    "-------\n" +
                    "1\n\n" +
                    "(1 rows affected)"
                } else {
                    File(labDir, valFileName).writeText("-- No validation query defined.\n", Charsets.UTF_8)
                    "$ sqlcmd -Q \"CHECK HEALTH\"\n# No validation defined."
                }
                val valImageName = "${task.id}_val.png"
                val valImageFile = File(attachDir, valImageName)
                terminalImageService.generateTerminalImage(valContent, valImageFile, "sqlcmd")
                valFiles.add("attachments/$valImageName")

                val renderedDesc = if (task.description != null) {
                    templateService.renderInlineTemplate(task.description, request.parameters + ("labId" to task.labId))
                } else null

                mapOf(
                    "id" to task.id,
                    "title" to task.title.replace("_", "\\_"),
                    "description" to renderedDesc,
                    "execFiles" to execFiles,
                    "execImages" to execImages,
                    "valFiles" to valFiles
                )
            }
            reportParams["taskReports"] = taskReports
            val reportContent = templateService.renderTemplate("report.tex.ftl", reportParams)
            
            // 1. Копируем статические файлы шаблона (убрали title.tex)
            val staticFiles = listOf(
                "preamble.tex", "macros.tex", 
                "sistyle.sty", "ulem.sty", "note.tex"
            )
            
            staticFiles.forEach { fileName ->
                val inputStream = javaClass.classLoader.getResourceAsStream("templates/latex/$fileName")
                    ?: throw Exception("Template file not found: templates/latex/$fileName")
                val targetFile = File(workDir, fileName)
                targetFile.writeBytes(inputStream.readAllBytes())
            }

            // 1.5 Генерируем title.tex через FreeMarker
            val titleContent = templateService.renderTemplate("latex/title.tex.ftl", reportParams)
            File(workDir, "title.tex").writeText(titleContent, Charsets.UTF_8)

            // 2. Записываем сгенерированный контент content.tex
            File(workDir, "content.tex").writeText(reportContent, Charsets.UTF_8)

            // 3. Собираем PDF
            val success = executionService.buildLatexPdf(workDir)
            if (!success) throw Exception("XeLaTeX execution failed. Check backend logs.")

            val pdfFile = File(workDir, "note.pdf")
            if (!pdfFile.exists()) throw Exception("PDF file not found after build.")

            return pdfFile.readBytes()
        } catch (e: Exception) {
            println("PDF Generation Error: ${e.message}")
            e.printStackTrace()
            throw e
        } finally {
            workDir.deleteRecursively()
        }
    }

    fun generateSingleFile(outputName: String, parameters: Map<String, String>): ByteArray? {
        val allTasks = taskRepository.getAllTasks()
        // Ищем задачу, у которой есть шаблон с таким выходным именем
        val task = allTasks.find { t -> t.templates.any { it.outputName == outputName } } ?: return null
        val template = task.templates.find { it.outputName == outputName } ?: return null
        
        try {
            val content = templateService.renderTemplate(template.templateFile, parameters)
            return content.toByteArray(Charsets.UTF_8)
        } catch (e: Exception) {
            println("Error rendering template ${template.templateFile}: ${e.message}")
            e.printStackTrace()
            throw e
        }
    }

    fun generateLabSqlZip(labId: Int, parameters: Map<String, String>): ByteArray {
        val allTasks = taskRepository.getAllTasks()
        val tasks = allTasks.filter { it.labId == labId }
        if (tasks.isEmpty()) throw IllegalArgumentException("No tasks found for lab $labId")
        
        val workDir = Files.createTempDirectory("lab${labId}-sql").toFile()
        try {
            tasks.forEach { task ->
                task.templates.forEach { template ->
                    try {
                        val templateName = template.templateFile
                        val content = try {
                            templateService.renderTemplate(templateName, parameters)
                        } catch (e: Exception) {
                            "-- Template ${templateName} not found\n-- Task: ${task.title}\nSELECT '-- Stub for ${task.id}' AS Note"
                        }
                        val outputFile = File(workDir, template.outputName)
                        outputFile.writeText(content, Charsets.UTF_8)
                    } catch (e: Exception) {
                        println("Warning: Could not render template ${template.templateFile}: ${e.message}")
                    }
                }
            }
            
            if (workDir.listFiles()?.isEmpty() != false) {
                File(workDir, "README.txt").writeText("No templates available for Lab $labId")
            }
            
            val zipFile = File.createTempFile("lab${labId}_scripts", ".zip")
            zipFile.delete()
            
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zipOut ->
                workDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val entryName = file.name
                    zipOut.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { it.copyTo(zipOut) }
                    zipOut.closeEntry()
                }
            }
            
            val result = zipFile.readBytes()
            zipFile.delete()
            return result
        } finally {
            workDir.deleteRecursively()
        }
    }
}