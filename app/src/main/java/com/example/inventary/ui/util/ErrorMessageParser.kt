package com.example.inventary.ui.util

import android.util.Log
import com.example.inventary.BuildConfig
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException

object ErrorMessageParser {
    fun parse(
        e: Throwable,
        fallback: String = "Ocurrió un error inesperado. Intenta nuevamente."
    ): String {
        if (BuildConfig.DEBUG) {
            Log.e("InventaryError", "Detalle técnico del error", e)
        }

        val raw = e.message.orEmpty()
        val cleanFirstLine = raw
            .substringBefore("\nURL:")
            .substringBefore("URL:")
            .substringBefore("Headers:")
            .trim()

        return when {
            e is HttpRequestException ||
                raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("ConnectException", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ->
                "Sin conexión a Internet. Verifica tu red e intenta nuevamente."

            cleanFirstLine.contains("Código de invitación inválido", ignoreCase = true) ->
                "El código de invitación no es válido o el negocio está inactivo."

            cleanFirstLine.contains("Solo el propietario", ignoreCase = true) ->
                "Solo el propietario puede realizar esta acción."

            cleanFirstLine.contains("No tienes permisos", ignoreCase = true) ->
                "No cuentas con permisos suficientes para esta operación."

            cleanFirstLine.contains("duplicate key", ignoreCase = true) ->
                "Ya existe un registro con esos mismos datos."

            e is RestException && cleanFirstLine.isNotBlank() && cleanFirstLine.length <= 160 &&
                !cleanFirstLine.contains("Authorization", ignoreCase = true) &&
                !cleanFirstLine.contains("Bearer", ignoreCase = true) &&
                !cleanFirstLine.contains("apikey", ignoreCase = true) ->
                cleanFirstLine

            cleanFirstLine.isNotBlank() && cleanFirstLine.length <= 160 &&
                !cleanFirstLine.contains("Authorization", ignoreCase = true) &&
                !cleanFirstLine.contains("Bearer", ignoreCase = true) &&
                !cleanFirstLine.contains("apikey", ignoreCase = true) ->
                cleanFirstLine

            else -> fallback
        }
    }
}
