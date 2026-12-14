package com.company.HomeOasis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Mismos colores que el panel web (HomeOasis). */
object Paleta {
    val Fondo = Color(0xFF0B132B)
    val Tarjeta = Color(0xFF17233D)
    val Borde = Color(0xFF2A3B5C)
    val Titulo = Color(0xFF38BDF8)
    val Texto = Color(0xFFE2E8F0)
    val Sutil = Color(0xFF94A3B8)
    val Ok = Color(0xFF4ADE80)
    val Agua = Color(0xFF38BDF8)
    val Fert = Color(0xFFF59E0B)
    val Alerta = Color(0xFFF87171)
}

@Composable
fun HomeOasisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Paleta.Titulo,
            background = Paleta.Fondo,
            surface = Paleta.Tarjeta,
            onBackground = Paleta.Texto,
            onSurface = Paleta.Texto
        ),
        content = content
    )
}
