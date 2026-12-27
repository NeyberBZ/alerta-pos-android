package com.alertaspos.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CajeroDto(
    val id: String,
    val nombre: String,
    val email: String? = null,
    val rol: String = "cajero",
    val activo: Boolean = true,
)
