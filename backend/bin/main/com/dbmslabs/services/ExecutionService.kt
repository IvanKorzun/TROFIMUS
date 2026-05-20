package com.dbmslabs.services

import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.SendChannel

class ExecutionService {

    suspend fun executeCommandStream(
        command: List<String>, 
        workingDir: File, 
        logChannel: SendChannel<String>
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder(command)
                .directory(workingDir)
                .redirectErrorStream(true)
                .start()

            process.inputStream.bufferedReader().use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    logChannel.send(line ?: "")
                }
            }

            val exited = process.waitFor(5, TimeUnit.MINUTES)

            if (!exited) {
                process.destroyForcibly()
                logChannel.send("Error: Command timed out after 5 minutes.")
                return@withContext false
            }

            return@withContext process.exitValue() == 0
        } catch (e: Exception) {
            logChannel.send("Exception executing command: ${e.message}")
            return@withContext false
        }
    }
    suspend fun isContainerRunning(containerName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("docker", "ps", "-q", "-f", "name=$containerName")
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            return@withContext output.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }
    suspend fun executeSqlScriptStream(
        scriptFile: File,
        server: String,
        user: String,
        pass: String,
        logChannel: SendChannel<String>,
        targetContainer: String = "sql-primary"
    ): Boolean {
        val command = listOf(
            "docker", "exec", "-i", targetContainer,
            "/opt/mssql-tools18/bin/sqlcmd",
            "-S", "localhost",
            "-U", user,
            "-P", pass,
            "-No",
            "-b"
        )
        
        return withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder(command)
                    .directory(scriptFile.parentFile)
                    .redirectErrorStream(true)
                    .start()

                process.outputStream.bufferedWriter().use { writer ->
                    writer.write(scriptFile.readText())
                }

                process.inputStream.bufferedReader().use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        logChannel.send(line ?: "")
                    }
                }

                val exited = process.waitFor(5, TimeUnit.MINUTES)

                if (!exited) {
                    process.destroyForcibly()
                    logChannel.send("Error: Command timed out after 5 minutes.")
                    return@withContext false
                }

                return@withContext process.exitValue() == 0
            } catch (e: Exception) {
                logChannel.send("Exception executing command: ${e.message}")
                return@withContext false
            }
        }
    }

    suspend fun executeRawSqlStream(
        sql: String, server: String, user: String, pass: String,
        logChannel: SendChannel<com.dbmslabs.models.ConsoleOutput>, targetContainer: String, parameters: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        try {
            val port = if (targetContainer == "sql-secondary") parameters["secondaryPort"] ?: "1434" else parameters["primaryPort"] ?: "1433"
            val isDocker = System.getenv("KTOR_ENV") == "production"
            val host = if (isDocker) "host.docker.internal" else "localhost"
            val url = "jdbc:sqlserver://$host:$port;encrypt=false;user=$user;password=$pass;loginTimeout=5;"

            java.sql.DriverManager.getConnection(url).use { conn ->
                conn.createStatement().use { stmt ->
                    
                    // Запрашиваем имя сервера и пишем его в лог
                    try {
                        stmt.executeQuery("SELECT @@SERVERNAME AS SrvName").use { rs ->
                            if (rs.next()) {
                                val srvName = rs.getString("SrvName") ?: "Unknown"
                                logChannel.send(com.dbmslabs.models.ConsoleOutput(type = "text", content = "=== [ Имя сервера: $srvName ] ==="))
                            }
                        }
                    } catch (e: Exception) {
                        // Игнорируем ошибку, продолжаем выполнение запроса пользователя
                    }

                    val batches = sql.split(Regex("(?i)^\\s*GO\\s*$", RegexOption.MULTILINE))
                    for (batch in batches) {
                        if (batch.trim().isEmpty()) continue
                        
                        var hasResults = stmt.execute(batch)
                        while (hasResults || stmt.updateCount != -1) {
                            if (hasResults) {
                                stmt.resultSet.use { rs ->
                                    val meta = rs.metaData
                                    val cols = (1..meta.columnCount).map { meta.getColumnName(it).takeIf { n -> !n.isNullOrBlank() } ?: "Column_$it" }
                                    val rows = mutableListOf<List<String>>()
                                    while (rs.next()) {
                                        rows.add((1..meta.columnCount).map { rs.getString(it) ?: "NULL" })
                                    }
                                    logChannel.send(com.dbmslabs.models.ConsoleOutput(type = "table", columns = cols, rows = rows))
                                }
                            } else {
                                logChannel.send(com.dbmslabs.models.ConsoleOutput(type = "text", content = "Rows affected: ${stmt.updateCount}"))
                            }
                            hasResults = stmt.moreResults
                        }
                    }
                }
            }
        } catch (e: Exception) {
            logChannel.send(com.dbmslabs.models.ConsoleOutput(type = "error", content = e.message))
        }
    }

    suspend fun executeDockerComposeUpStream(
        composeFile: File,
        logChannel: SendChannel<String>
    ): Boolean {
        // Добавляем --force-recreate, чтобы изменения в environment (Agent) всегда применялись
        val command = listOf("docker", "compose", "-p", "sql-lab-generator", "-f", composeFile.name, "up", "-d", "--force-recreate")
        return executeCommandStream(command, composeFile.parentFile, logChannel)
    }

    suspend fun executeDockerComposeDownStream(
        composeFile: File,
        logChannel: SendChannel<String>
    ): Boolean {
        val command = listOf("docker", "compose", "-f", composeFile.name, "down", "-v")
        return executeCommandStream(command, composeFile.parentFile, logChannel)
    }

    suspend fun buildLatexPdf(workingDir: File): Boolean {
        val command = listOf(
            "docker", "run", "--rm", 
            "-v", "${workingDir.absolutePath}:/work", 
            "-w", "/work", 
            "kawunus:latex", 
            "xelatex", "-interaction=nonstopmode", "note.tex"
        )
        
        return withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder(command)
                    .directory(workingDir)
                    .redirectErrorStream(true)
                    .start()

                process.inputStream.bufferedReader().use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        println(line)
                    }
                }

                val exited = process.waitFor(5, TimeUnit.MINUTES)

                if (!exited) {
                    process.destroyForcibly()
                    return@withContext false
                }

                return@withContext File(workingDir, "note.pdf").exists()
            } catch (e: Exception) {
                println("Exception executing latex build: ${e.message}")
                return@withContext false
            }
        }
    }
}