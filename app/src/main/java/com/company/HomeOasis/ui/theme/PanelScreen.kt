package com.company.HomeOasis.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.HomeOasis.data.SensorEstado
import kotlinx.coroutines.delay

private data class Item(val nombre: String, val valor: String, val color: Color)

private fun nivel(nombre: String, ok: Boolean?) = when (ok) {
    null -> Item(nombre, "--", Paleta.Sutil)
    true -> Item(nombre, "OK (Normal)", Paleta.Ok)
    false -> Item(nombre, "BAJO", Paleta.Alerta)
}

/** Mismos criterios de color que la pantalla del Arduino. */
private fun colorHumedad(h: Int, lo: Int, hi: Int): Color = when {
    h in lo..hi -> Paleta.Ok
    h in (lo - 10)..(hi + 10) -> Paleta.Fert
    else -> Paleta.Alerta
}

private fun nombreModo(m: String) = when (m) {
    "SOLO_AGUA" -> "solo agua"
    "SOLO_FERT" -> "solo fertilizante"
    "AMBOS" -> "agua y fertilizante"
    else -> m.lowercase()
}

@Composable
fun PanelScreen(vm: HomeOasisViewModel, onSalir: () -> Unit) {
    val datos by vm.estado.collectAsState()
    val ahora by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(1000) }
    }
    val e = datos
    val sis = e?.sistema

    // El Arduino sincroniza cada ~10 s y no lo hace mientras purga (hasta 120 s)
    val (textoCom, colorCom) = when {
        e == null -> "SIN DATOS" to Paleta.Alerta
        e.sistema.ts <= 0L -> "RECIBIENDO DATOS" to Paleta.Agua
        else -> {
            val umbral = if (e.sistema.purgaActiva) (e.sistema.tiempoPurgaSeg + 30) * 1000L else 40_000L
            if (ahora - e.sistema.ts > umbral) "ARDUINO SIN RESPUESTA" to Paleta.Alerta
            else "ONLINE" to Paleta.Ok
        }
    }

    val estanques = listOf(
        nivel("Estanque Agua", e?.niveles?.aguaOK),
        nivel("Estanque Fertirriego", e?.niveles?.fertOK)
    )
    val sistema = listOf(
        Item(
            "Proceso de riego",
            if (sis == null) "--" else if (sis.procesoIniciado) "EN MARCHA" else "PAUSADO",
            if (sis?.procesoIniciado == true) Paleta.Ok else Paleta.Fert
        ),
        Item(
            "Riego por pulsos",
            sis?.fasePulso?.ifBlank { "--" } ?: "--",
            when (sis?.fasePulso) {
                "REGANDO" -> Paleta.Agua
                "ABSORBIENDO" -> Paleta.Fert
                "OPTIMO" -> Paleta.Ok
                else -> Paleta.Sutil
            }
        ),
        Item(
            "Purga",
            if (sis == null) "--" else if (sis.purgaActiva) "ACTIVA · ${nombreModo(sis.modoPurga)}" else "INACTIVA",
            if (sis?.purgaActiva == true) Paleta.Fert else Paleta.Sutil
        ),
        Item("Señal WiFi del Arduino", sis?.let { "${it.wifiRSSI} dBm" } ?: "--", Paleta.Texto)
    )

    LazyColumn(
        Modifier.fillMaxSize().background(Paleta.Fondo),
        contentPadding = PaddingValues(12.dp)
    ) {
        item { Column { Encabezado(textoCom, colorCom, onSalir) } }
        item {
            Column {
                Seccion("Sensores de humedad")
                TarjetaSensor("SENSOR 1 · pin A0", e?.sensor1 ?: SensorEstado(), sis?.fasePulso ?: "")
                Spacer(Modifier.height(8.dp))
                TarjetaSensor("SENSOR 2 · pin A1", e?.sensor2 ?: SensorEstado(), sis?.fasePulso ?: "")
            }
        }
        item {
            Column {
                Seccion("Estanques")
                Rejilla(estanques, 2) { i, m -> TarjetaEstado(i.nombre, i.valor, i.color, m) }
            }
        }
        item {
            Column {
                Seccion("Sistema")
                Rejilla(sistema, 2) { i, m -> TarjetaEstado(i.nombre, i.valor, i.color, m) }
            }
        }
    }
}

@Composable
private fun TarjetaSensor(titulo: String, s: SensorEstado, fase: String) {
    TarjetaBase(Modifier.fillMaxWidth()) {
        Text(titulo, color = Paleta.Sutil, fontSize = 11.sp)
        if (!s.asignado) {
            Text("Sin planta asignada", color = Paleta.Fert, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Asígnala desde la app en Control o al escanearla en Planta", color = Paleta.Sutil, fontSize = 11.sp)
        } else {
            val color = colorHumedad(s.humedad, s.humMin, s.humMax)
            val (estadoTxt, estadoColor) = when {
                fase == "PAUSADO" -> "PAUSADO" to Paleta.Fert
                s.regando -> "REGANDO" to Paleta.Agua
                fase == "ABSORBIENDO" -> "ABSORBIENDO" to Paleta.Fert
                else -> "ÓPTIMO" to Paleta.Ok
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.planta, color = Paleta.Texto, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Óptimo: ${s.humMin}–${s.humMax} %", color = Paleta.Sutil, fontSize = 11.sp)
                }
                Text("${s.humedad} %", color = color, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).background(Paleta.Borde, RoundedCornerShape(5.dp))) {
                Box(
                    Modifier
                        .fillMaxWidth(s.humedad.coerceIn(0, 100) / 100f)
                        .height(10.dp)
                        .background(color, RoundedCornerShape(5.dp))
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(estadoTxt, color = estadoColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Encabezado(texto: String, color: Color, onSalir: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("HomeOasis — Panel IoT", color = Paleta.Titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Arduino GIGA R1 · riego por pulsos", color = Paleta.Sutil, fontSize = 12.sp)
        }
        TextButton(onClick = onSalir) { Text("Salir", color = Paleta.Sutil) }
    }
    Spacer(Modifier.height(8.dp))
    Box(
        Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(50))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) { Text(texto, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
}
