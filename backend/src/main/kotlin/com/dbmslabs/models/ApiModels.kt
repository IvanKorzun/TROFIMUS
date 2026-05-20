package com.dbmslabs.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskLog(
    val executionLog: String,
    val validationLog: String
)

@Serializable
data class ExecuteRequest(
    val taskIds: List<String>,
    val parameters: Map<String, String>,
    val alreadyExecutedTaskIds: List<String> = emptyList(),
    val verbose: Boolean = false,
    val format: String = "zip",
    val screenshotBase64: String? = null,
    val taskLogs: Map<String, TaskLog>? = null
)

@Serializable
data class ExecuteResponse(
    val success: Boolean,
    val logs: String,
    val error: String? = null
)

@Serializable
data class ConsoleRequest(
    val targetContainer: String,
    val sql: String,
    val parameters: Map<String, String>
)

@Serializable
data class ConsoleOutput(
    val type: String, // "text", "table", "error"
    val content: String? = null,
    val columns: List<String>? = null,
    val rows: List<List<String>>? = null
)

@Serializable
data class ServerInfoRequest(
    val targetContainer: String,
    val parameters: Map<String, String>
)

@Serializable
data class ServerInfoResponse(
    val serverName: String?,
    val error: String? = null
)