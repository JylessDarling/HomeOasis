package com.company.HomeOasis.data

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val TAG = "HomeOasis"

// Lectura tolerante: si falta un dato o tiene otro tipo, usa un valor por defecto
private fun DataSnapshot.texto(ruta: String, def: String = ""): String = child(ruta).value?.toString() ?: def
private fun DataSnapshot.entero(ruta: String, def: Int = 0): Int = (child(ruta).value as? Number)?.toInt() ?: def
private fun DataSnapshot.largo(ruta: String): Long = (child(ruta).value as? Number)?.toLong() ?: 0L
private fun DataSnapshot.logico(ruta: String, def: Boolean = false): Boolean = child(ruta).value as? Boolean ?: def

private fun leerSensor(s: DataSnapshot, nodo: String) = SensorEstado(
    planta = s.texto("$nodo/planta"),
    humedad = s.entero("$nodo/humedad"),
    humMin = s.entero("$nodo/humMin"),
    humMax = s.entero("$nodo/humMax"),
    regando = s.logico("$nodo/regando")
)

class HomeOasisRepository {
    private val raiz = FirebaseDatabase
        .getInstance("https://homeoasis-6aa86-default-rtdb.firebaseio.com")
        .reference.child("homeoasis")

    private fun <T> escuchar(consulta: Query, convertir: (DataSnapshot) -> T): Flow<T> = callbackFlow {
        Log.d(TAG, "Escuchando $consulta")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                Log.d(TAG, "Recibido de $consulta -> ${snapshot.value}")
                try {
                    trySend(convertir(snapshot))
                } catch (e: Exception) {
                    Log.e(TAG, "Error convirtiendo los datos de $consulta", e)
                    close(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Cancelado $consulta: ${error.message}")
                close(error.toException())
            }
        }
        consulta.addValueEventListener(listener)
        awaitClose { consulta.removeEventListener(listener) }
    }

    /** Lo que publica el Arduino cada ~10 s */
    fun estado(): Flow<EstadoArduino?> = escuchar(raiz.child("estado")) { s ->
        if (!s.exists()) null else EstadoArduino(
            sensor1 = leerSensor(s, "sensor1"),
            sensor2 = leerSensor(s, "sensor2"),
            niveles = Niveles(
                aguaOK = s.logico("niveles/aguaOK"),
                fertOK = s.logico("niveles/fertOK")
            ),
            sistema = Sistema(
                procesoIniciado = s.logico("sistema/procesoIniciado"),
                fasePulso = s.texto("sistema/fasePulso"),
                purgaActiva = s.logico("sistema/purgaActiva"),
                modoPurga = s.texto("sistema/modoPurga"),
                tiempoPurgaSeg = s.entero("sistema/tiempoPurgaSeg", 15),
                wifiRSSI = s.entero("sistema/wifiRSSI"),
                ts = s.largo("sistema/ts")
            )
        )
    }

    fun comandos(): Flow<Comandos> = escuchar(raiz.child("comandos")) { s ->
        Comandos(
            accion = s.texto("accion", "NINGUNA"),
            tiempoPurga = s.entero("tiempoPurga", 15),
            sensor1Planta = s.texto("sensor1Planta"),
            sensor2Planta = s.texto("sensor2Planta")
        )
    }

    /** INICIAR | DETENER | PURGAR_AGUA | PURGAR_FERT | PURGAR_AMBOS | DETENER_PURGA */
    fun enviarAccion(accion: String) {
        Log.d(TAG, "Enviando acción $accion")
        raiz.child("comandos").child("accion").setValue(accion)
    }

    fun fijarTiempoPurga(segundos: Int) {
        raiz.child("comandos").child("tiempoPurga").setValue(segundos.coerceIn(5, 120))
    }

    fun asignarPlanta(sensor: Int, planta: String) {
        require(sensor in 1..2) { "El sensor debe ser 1 o 2" }
        raiz.child("comandos").child("sensor${sensor}Planta").setValue(planta)
    }
}
