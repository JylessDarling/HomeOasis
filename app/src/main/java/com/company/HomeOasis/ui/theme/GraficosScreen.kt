package com.company.HomeOasis.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Gráficos de humedad. Los puntos se guardan en memoria mientras la app está abierta. */
@Composable
fun GraficosScreen(vm: HomeOasisViewModel) {
    val h by vm.historial.collectAsState()
    val datos by vm.estado.collectAsState()
    val e = datos

    Column(
        Modifier.fillMaxSize().background(Paleta.Fondo).verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Seccion("Humedad desde que abriste la app")
        Text(
            "El Arduino no guarda historial: los puntos se acumulan mientras la app está abierta.",
            color = Paleta.Sutil, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)
        )
        if (e == null) {
            Text("Sin datos todavía.", color = Paleta.Sutil, fontSize = 13.sp)
        } else {
            if (e.sensor1.asignado) {
                GraficoLineas(
                    titulo = "${e.sensor1.planta} (%) · óptimo ${e.sensor1.humMin}–${e.sensor1.humMax}",
                    series = listOf(Serie("Humedad", h.map { it.h1.toFloat() }, Paleta.Ok)),
                    minY = 0f, maxY = 100f,
                    banda = e.sensor1.humMin.toFloat()..e.sensor1.humMax.toFloat()
                )
            }
            if (e.sensor2.asignado) {
                GraficoLineas(
                    titulo = "${e.sensor2.planta} (%) · óptimo ${e.sensor2.humMin}–${e.sensor2.humMax}",
                    series = listOf(Serie("Humedad", h.map { it.h2.toFloat() }, Paleta.Agua)),
                    minY = 0f, maxY = 100f,
                    banda = e.sensor2.humMin.toFloat()..e.sensor2.humMax.toFloat()
                )
            }
            if (!e.sensor1.asignado && !e.sensor2.asignado) {
                Text("Asigna una planta desde Control o escanéala en Planta para ver su gráfico.", color = Paleta.Sutil, fontSize = 13.sp)
            }
        }
    }
}
