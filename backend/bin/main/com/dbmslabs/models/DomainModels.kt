package com.dbmslabs.models

import kotlinx.serialization.Serializable

@Serializable
data class Task(
    val id: String,
    val labId: Int,
    val title: String,
    val dependencies: List<String> = emptyList(),
    val requiredParameters: List<Parameter> = emptyList(),
    val templates: List<Template> = emptyList(),
    val validationQuery: String? = null,
    val purpose: String? = null,
    val description: String? = null
)

@Serializable
data class Parameter(
    val name: String,
    val type: String, // e.g., "string", "number", "boolean"
    val label: String,
    val defaultValue: String? = null
)

@Serializable
data class Template(
    val templateFile: String,
    val outputName: String
)
