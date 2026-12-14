package com.company.HomeOasis.data

/** Un sensor de humedad tal como lo escribe el Arduino en homeoasis/estado/sensorN */
data class SensorEstado(
    val planta: String = "",
    val humedad: Int = 0,
    val humMin: Int = 0,
    val humMax: Int = 0,
    val regando: Boolean = false
) {
    val asignado: Boolean get() = planta.isNotBlank() && planta != "Sin asignar"
}

data class Niveles(val aguaOK: Boolean = false, val fertOK: Boolean = false)

data class Sistema(
    val procesoIniciado: Boolean = false,
    val fasePulso: String = "",       // PAUSADO | OPTIMO | REGANDO | ABSORBIENDO
    val purgaActiva: Boolean = false,
    val modoPurga: String = "",       // SOLO_AGUA | SOLO_FERT | AMBOS
    val tiempoPurgaSeg: Int = 15,
    val wifiRSSI: Int = 0,
    val ts: Long = 0                  // hora del servidor (opcional, ver LEEME)
)

/** Todo el nodo homeoasis/estado */
data class EstadoArduino(
    val sensor1: SensorEstado = SensorEstado(),
    val sensor2: SensorEstado = SensorEstado(),
    val niveles: Niveles = Niveles(),
    val sistema: Sistema = Sistema()
)

/** homeoasis/comandos */
data class Comandos(
    val accion: String = "NINGUNA",
    val tiempoPurga: Int = 15,
    val sensor1Planta: String = "",
    val sensor2Planta: String = ""
)
