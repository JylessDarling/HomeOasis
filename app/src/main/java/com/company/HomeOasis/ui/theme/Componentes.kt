package com.company.HomeOasis.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Seccion(titulo: String) {
    Text(
        titulo, color = Paleta.Titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
    )
}

@Composable
fun TarjetaBase(
    modifier: Modifier = Modifier,
    alineacion: Alignment.Horizontal = Alignment.Start,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .background(Paleta.Tarjeta, RoundedCornerShape(10.dp))
            .border(1.dp, Paleta.Borde, RoundedCornerShape(10.dp))
            .padding(12.dp),
        horizontalAlignment = alineacion,
        content = contenido
    )
}

/** Tarjeta grande de sensor (humedad, caudal). */
@Composable
fun TarjetaValor(etiqueta: String, valor: String, unidad: String, color: Color, modifier: Modifier = Modifier) {
    TarjetaBase(modifier, Alignment.CenterHorizontally) {
        Text(etiqueta, color = Color(0xFFCBD5E1), fontSize = 12.sp)
        Text(valor, color = color, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(unidad, color = Paleta.Sutil, fontSize = 11.sp)
    }
}

/** Tarjeta de estado (estanque, bomba, válvula). */
@Composable
fun TarjetaEstado(nombre: String, valor: String, color: Color, modifier: Modifier = Modifier) {
    TarjetaBase(modifier) {
        Text(nombre, color = Paleta.Sutil, fontSize = 11.sp)
        Text(valor, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TarjetaKpi(etiqueta: String, valor: String, unidad: String, modifier: Modifier = Modifier) {
    TarjetaBase(modifier, Alignment.CenterHorizontally) {
        Text(etiqueta, color = Paleta.Sutil, fontSize = 11.sp)
        Text("$valor $unidad", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** Reparte los elementos en filas de `columnas` celdas iguales. */
@Composable
fun <T> Rejilla(items: List<T>, columnas: Int, celda: @Composable (T, Modifier) -> Unit) {
    items.chunked(columnas).forEach { fila ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            fila.forEach { celda(it, Modifier.weight(1f)) }
            repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

data class Serie(val nombre: String, val valores: List<Float>, val color: Color)

/** Gráfico de líneas simple dibujado con Canvas (sin librerías externas). */
@Composable
fun GraficoLineas(
    titulo: String,
    series: List<Serie>,
    minY: Float,
    maxY: Float,
    banda: ClosedFloatingPointRange<Float>? = null
) {
    TarjetaBase(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(titulo, color = Paleta.Texto, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        val n = series.maxOfOrNull { it.valores.size } ?: 0
        if (n < 2) {
            Text("Esperando datos (se guarda 1 lectura por minuto)", color = Paleta.Sutil, fontSize = 12.sp)
        } else {
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                val w = size.width
                val h = size.height
                fun y(v: Float) = h - ((v - minY) / (maxY - minY)).coerceIn(0f, 1f) * h
                banda?.let {
                    drawRect(
                        Paleta.Ok.copy(alpha = 0.12f),
                        topLeft = Offset(0f, y(it.endInclusive)),
                        size = Size(w, y(it.start) - y(it.endInclusive))
                    )
                }
                series.forEach { s ->
                    val path = Path()
                    s.valores.forEachIndexed { i, v ->
                        val x = if (s.valores.size == 1) 0f else i * w / (s.valores.size - 1)
                        if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
                    }
                    drawPath(path, s.color, style = Stroke(width = 3f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            series.forEach { Text("● ${it.nombre}", color = it.color, fontSize = 11.sp) }
        }
    }
}
