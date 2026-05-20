package com.dbmslabs.services

import com.dbmslabs.models.ExecuteRequest
import com.dbmslabs.models.ValidationResult
import java.sql.DriverManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ValidationService(
    private val taskRepository: TaskRepository,
    private val templateService: TemplateService
) {

    suspend fun validateTasks(request: ExecuteRequest): List<ValidationResult> = withContext(Dispatchers.IO) {
        val results = mutableListOf<ValidationResult>()
        
        val primaryPort = request.parameters["primaryPort"] ?: "1433"
        val saPassword = request.parameters["saPassword"] ?: "StrongP@ssw0rd!"
        
        val isDocker = System.getenv("KTOR_ENV") == "production"
        val host = if (isDocker) "host.docker.internal" else "localhost"
        
        val connectionUrl = "jdbc:sqlserver://$host:$primaryPort;encrypt=false;user=sa;password=$saPassword"

        val tasksToValidate = taskRepository.getTasksByIds(request.taskIds)

        for (task in tasksToValidate) {
            if (task.validationQuery == null) {
                results.add(ValidationResult(task.id, "skipped", "No validation query defined"))
                continue
            }

            try {
                // ДОБАВЛЯЕМ СЕКРЕТНЫЙ ФЛАГ ДЛЯ ВАЛИДАЦИИ
                val execParams = request.parameters.toMutableMap<String, Any>()
                execParams["isActualRun"] = true

                // Render the query to replace variables like ${dbName}
                val renderedQuery = templateService.renderInlineTemplate(
                    content = task.validationQuery,
                    parameters = execParams
                )

                DriverManager.getConnection(connectionUrl).use { connection ->
                    connection.createStatement().use { statement ->
                        val resultSet = statement.executeQuery(renderedQuery)
                        if (resultSet.next()) {
                            val isValid = resultSet.getInt(1) == 1
                            
                            var proof: String? = null
                            if (request.verbose == true) {
                                val metaData = resultSet.metaData
                                val columnCount = metaData.columnCount
                                val headers = (1..columnCount).map { metaData.getColumnName(it).takeIf { n -> n.isNotBlank() } ?: "column_$it" }
                                val maxHeaderLen = headers.maxOf { it.length }
                                
                                val proofBuilder = StringBuilder()
                                proofBuilder.append("  ------ SQL Query ------\n")
                                proofBuilder.append(renderedQuery.prependIndent("  ")).append("\n")
                                proofBuilder.append("  ------ Query Result ------\n")
                                for (i in 1..columnCount) {
                                    val header = headers[i - 1].padEnd(maxHeaderLen)
                                    val value = resultSet.getString(i) ?: "NULL"
                                    // Отступ для многострочных значений (например, @@VERSION)
                                    val indent = "\n  " + " ".repeat(maxHeaderLen + 3)
                                    val formattedValue = value.trim().replace("\n", indent).replace("\t", "  ")
                                    proofBuilder.append("  $header : $formattedValue\n")
                                }
                                proofBuilder.append("  --------------------------")
                                proof = proofBuilder.toString()
                            }

                            if (isValid) {
                                results.add(ValidationResult(task.id, "success", proof = proof))
                            } else {
                                results.add(ValidationResult(task.id, "error", "Validation query returned 0", proof = proof))
                            }
                        } else {
                            results.add(ValidationResult(task.id, "error", "Validation query returned no results"))
                        }
                    }
                }
            } catch (e: Exception) {
                results.add(ValidationResult(task.id, "error", e.message))
            }
        }

        return@withContext results
    }
}