package com.company.HomeOasis.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.company.HomeOasis.data.Comandos
import com.company.HomeOasis.data.EstadoArduino
import com.company.HomeOasis.data.HomeOasisRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un punto del gráfico (solo vive mientras la app está abierta). */
data class Muestra(val ts: Long, val h1: Int, val h2: Int)

class HomeOasisViewModel(
    private val repo: HomeOasisRepository = HomeOasisRepository()
) : ViewModel() {

    private val modo = SharingStarted.WhileSubscribed(5_000)

    val estado: StateFlow<EstadoArduino?> = repo.estado()
        .catch { emit(null) }
        .stateIn(viewModelScope, modo, null)

    val comandos: StateFlow<Comandos> = repo.comandos()
        .catch { emit(Comandos()) }
        .stateIn(viewModelScope, modo, Comandos())

    private val _historial = MutableStateFlow<List<Muestra>>(emptyList())
    val historial: StateFlow<List<Muestra>> = _historial

    init {
        viewModelScope.launch {
            estado.collect { e ->
                if (e != null) {
                    _historial.value = (_historial.value +
                        Muestra(System.currentTimeMillis(), e.sensor1.humedad, e.sensor2.humedad)).takeLast(120)
                }
            }
        }
    }

    fun enviarAccion(accion: String) = repo.enviarAccion(accion)
    fun fijarTiempoPurga(segundos: Int) = repo.fijarTiempoPurga(segundos)
    fun asignarPlanta(sensor: Int, planta: String) = repo.asignarPlanta(sensor, planta)
}
