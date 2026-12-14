package com.company.HomeOasis.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val VerdeBtn = Color(0xFF166534)
private val RojoBtn = Color(0xFF991B1B)
private val MoradoBtn = Color(0xFF6D28D9)
private val AzulBtn = Color(0xFF1D4ED8)
private val plantasDisponibles = listOf(
    "Sin asignar", "Dolar Negro", "Potus", "Singonio", "Sansevieria", "Tomate Cherry"
)

/** Envía órdenes al Arduino escribiendo homeoasis/comandos/accion. */
@Composable
fun ControlScreen(vm: HomeOasisViewModel) {
    val datos by vm.estado.collectAsState()
    val cmd by vm.comandos.collectAsState()
    var porConfirmar by remember { mutableStateOf<Pair<String, String>?>(null) }
    var modoPurgaSeleccionado by remember { mutableStateOf("PURGAR_AGUA") }

    val e = datos
    val aguaOk = e?.niveles?.aguaOK == true
    val fertOk = e?.niveles?.fertOK == true
    val hayPlanta = e != null && (e.sensor1.asignado || e.sensor2.asignado)
    val purgando = e?.sistema?.purgaActiva == true
    val enMarcha = e?.sistema?.procesoIniciado == true
    val puedeConfigurar = !enMarcha && !purgando
    val planta1Seleccionada = cmd.sensor1Planta.ifBlank { e?.sensor1?.planta ?: "Sin asignar" }
    val planta2Seleccionada = cmd.sensor2Planta.ifBlank { e?.sensor2?.planta ?: "Sin asignar" }
    val asignacionPendiente = e == null ||
        e.sensor1.planta != planta1Seleccionada || e.sensor2.planta != planta2Seleccionada

    Column(
        Modifier.fillMaxSize().background(Paleta.Fondo).verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Seccion("Asignar plantas a sensores")
        SelectorPlanta(
            sensor = 1,
            seleccionada = planta1Seleccionada,
            habilitado = puedeConfigurar
        ) { vm.asignarPlanta(1, it) }
        SelectorPlanta(
            sensor = 2,
            seleccionada = planta2Seleccionada,
            habilitado = puedeConfigurar
        ) { vm.asignarPlanta(2, it) }
        Text(
            if (puedeConfigurar) "El Arduino aplica el cambio al sincronizar con Firebase (hasta ~10 s)."
            else "Detén el proceso o la purga para cambiar las plantas.",
            color = Paleta.Sutil, fontSize = 12.sp
        )

        if (cmd.accion != "NINGUNA") {
            TarjetaBase(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text("Comando enviado: ${cmd.accion}", color = Paleta.Fert, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    "Esperando al Arduino (revisa los comandos cada ~10 s)",
                    color = Paleta.Sutil, fontSize = 11.sp
                )
            }
        }

        Seccion("Riego automático por pulsos")
        Text(
            if (enMarcha) "Estado: EN MARCHA" else "Estado: PAUSADO",
            color = if (enMarcha) Paleta.Ok else Paleta.Fert,
            fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Boton("INICIAR PROCESO", VerdeBtn, hayPlanta && !enMarcha && !purgando && !asignacionPendiente) {
            porConfirmar = "INICIAR" to "iniciar el riego automático (se activarán bombas y válvulas cuando haga falta)"
        }
        Boton("DETENER PROCESO", RojoBtn, enMarcha) { vm.enviarAccion("DETENER") }
        if (!hayPlanta) {
            Text(
                "Para iniciar, asigna al menos una planta a un sensor.",
                color = Paleta.Sutil, fontSize = 12.sp
            )
        } else if (asignacionPendiente) {
            Text(
                "Esperando confirmación del Arduino para las asignaciones nuevas.",
                color = Paleta.Fert, fontSize = 12.sp
            )
        }

        Seccion("Purga y limpieza")
        TarjetaBase(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Duración de la purga", color = Paleta.Sutil, fontSize = 11.sp)
                    Text("${cmd.tiempoPurga} s", color = Paleta.Texto, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { vm.fijarTiempoPurga(cmd.tiempoPurga - 5) },
                    enabled = !purgando && cmd.tiempoPurga > 5,
                    colors = ButtonDefaults.buttonColors(containerColor = AzulBtn, disabledContainerColor = Paleta.Borde)
                ) { Text("−5", color = Color.White) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { vm.fijarTiempoPurga(cmd.tiempoPurga + 5) },
                    enabled = !purgando && cmd.tiempoPurga < 120,
                    colors = ButtonDefaults.buttonColors(containerColor = AzulBtn, disabledContainerColor = Paleta.Borde)
                ) { Text("+5", color = Color.White) }
            }
            Text("Rango permitido: 5 a 120 s", color = Paleta.Sutil, fontSize = 11.sp)
        }
        SelectorModoPurga(
            seleccionado = modoPurgaSeleccionado,
            habilitado = !purgando && !enMarcha,
            alSeleccionar = { modoPurgaSeleccionado = it }
        )
        val puedeIniciarPurga = !purgando && !enMarcha && when (modoPurgaSeleccionado) {
            "PURGAR_AGUA" -> aguaOk
            "PURGAR_FERT" -> fertOk
            else -> aguaOk && fertOk
        }
        Boton("INICIAR PURGA", MoradoBtn, puedeIniciarPurga) {
            val texto = when (modoPurgaSeleccionado) {
                "PURGAR_AGUA" -> "purgar con agua"
                "PURGAR_FERT" -> "purgar con fertilizante"
                else -> "purgar con agua y fertilizante"
            }
            porConfirmar = modoPurgaSeleccionado to "$texto durante ${cmd.tiempoPurga} s"
        }
        Boton("DETENER PURGA", RojoBtn, purgando) { vm.enviarAccion("DETENER_PURGA") }
        Text(
            "La purga tiene su propio inicio y no comparte el botón de inicio del proceso. Se bloquea si falta líquido o hay riego en marcha.",
            color = Paleta.Sutil, fontSize = 12.sp
        )
    }

    porConfirmar?.let { (accion, texto) ->
        AlertDialog(
            onDismissRequest = { porConfirmar = null },
            title = { Text("¿Confirmar?") },
            text = { Text("Vas a $texto.") },
            confirmButton = {
                TextButton(onClick = { vm.enviarAccion(accion); porConfirmar = null }) { Text("Sí, enviar") }
            },
            dismissButton = {
                TextButton(onClick = { porConfirmar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SelectorModoPurga(
    seleccionado: String,
    habilitado: Boolean,
    alSeleccionar: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    val opciones = listOf(
        "PURGAR_AGUA" to "Estanque Agua",
        "PURGAR_FERT" to "Estanque Fertirriego",
        "PURGAR_AMBOS" to "Ambos estanques"
    )
    val etiqueta = opciones.first { it.first == seleccionado }.second
    OutlinedButton(onClick = { expandido = true }, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
        Text("Modo de purga: $etiqueta", color = Paleta.Texto)
    }
    DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
        opciones.forEach { (accion, nombre) ->
            DropdownMenuItem(
                text = { Text(nombre) },
                onClick = { alSeleccionar(accion); expandido = false }
            )
        }
    }
}

@Composable
private fun SelectorPlanta(
    sensor: Int,
    seleccionada: String,
    habilitado: Boolean,
    onSeleccionar: (String) -> Unit
) {
    var expandido by remember(sensor) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text("Sensor $sensor", color = Paleta.Sutil, fontSize = 12.sp)
        Box {
            OutlinedButton(onClick = { expandido = true }, enabled = habilitado) {
                Text(seleccionada, color = Paleta.Texto)
            }
            DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                plantasDisponibles.forEach { planta ->
                    DropdownMenuItem(
                        text = { Text(planta) },
                        onClick = {
                            onSeleccionar(planta)
                            expandido = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Boton(texto: String, color: Color, habilitado: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        colors = ButtonDefaults.buttonColors(containerColor = color, disabledContainerColor = Paleta.Borde),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) { Text(texto, color = Color.White, fontWeight = FontWeight.Bold) }
}
