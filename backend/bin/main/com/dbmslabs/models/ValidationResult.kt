package com.dbmslabs.models

import kotlinx.serialization.Serializable

@Serializable
data class ValidationResult(
    val taskId: String,
    val status: String, // "success", "error", "skipped"
    val message: String? = null,
    val proof: String? = null
)
