package com.company.HomeOasis.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val INPUT_SIZE = 640
private const val CONFIDENCE_THRESHOLD = 0.8f

private data class PlantDetection(
    val name: String,
    val confidence: Float,
    val box: FloatArray
)

@Composable
fun DetectorPlantaScreen(onPlantaDetectada: (sensor: Int, planta: String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<PlantDetection?>(null) }
    var message by remember { mutableStateOf("Toma una foto para buscar una planta.") }
    var loading by remember { mutableStateOf(false) }
    var sensorSeleccionado by remember { mutableStateOf(1) }
    var menuSensores by remember { mutableStateOf(false) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap == null) {
            message = "No se capturó ninguna imagen."
            return@rememberLauncherForActivityResult
        }
        image = bitmap
        result = null
        loading = true
        message = "Analizando imagen..."
        scope.launch {
            try {
                val detection = withContext(Dispatchers.Default) { PlantDetector.detect(context, bitmap) }
                result = detection
                message = if (detection == null) {
                    "No se detectó una planta con confianza suficiente. Intenta con mejor luz y encuadre."
                } else {
                    val nombreFirmware = nombrePlantaFirmware(detection.name)
                    if (nombreFirmware == null) {
                        "${detection.name} detectada, pero no está en el catálogo del sistema."
                    } else {
                        onPlantaDetectada(sensorSeleccionado, nombreFirmware)
                        "${detection.name} · ${(detection.confidence * 100).roundToInt()} % · asignada al Sensor $sensorSeleccionado. Esperando confirmación del Arduino."
                    }
                }
                if (detection != null) image = withContext(Dispatchers.Default) { annotate(bitmap, detection) }
            } catch (e: Exception) {
                message = e.message ?: "No se pudo ejecutar el detector."
            } finally {
                loading = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Paleta.Fondo).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Detector de plantas", color = Paleta.Titulo, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Elige el sensor; al detectar una planta compatible, se asignará automáticamente.", color = Paleta.Sutil, fontSize = 13.sp)
        OutlinedButton(onClick = { menuSensores = true }, enabled = !loading) {
            Text("Asignar al Sensor $sensorSeleccionado")
        }
        DropdownMenu(expanded = menuSensores, onDismissRequest = { menuSensores = false }) {
            (1..2).forEach { sensor ->
                DropdownMenuItem(
                    text = { Text("Sensor $sensor") },
                    onClick = { sensorSeleccionado = sensor; menuSensores = false }
                )
            }
        }
        Button(onClick = { camera.launch(null) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text("Abrir cámara y detectar")
        }
        if (loading) CircularProgressIndicator(color = Paleta.Titulo)
        Text(message, color = if (result == null && !loading) Paleta.Sutil else Paleta.Texto, fontSize = 15.sp)
        image?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "Foto analizada por el detector de plantas",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).background(Paleta.Tarjeta, RoundedCornerShape(12.dp))
            )
        }
    }
}

private fun nombrePlantaFirmware(nombre: String): String? = when (
    nombre.replace(" ", "").replace("_", "").lowercase()
) {
    "dolarnegro" -> "Dolar Negro"
    "potus" -> "Potus"
    "singonio" -> "Singonio"
    else -> null
}

private object PlantDetector {
    @Volatile private var session: OrtSession? = null
    @Volatile private var classNames: Map<Int, String>? = null
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    private fun load(context: Context): OrtSession {
        session?.let { return it }
        synchronized(this) {
            session?.let { return it }
            val modelBytes = context.assets.open("best.onnx").use { it.readBytes() }
            val options = OrtSession.SessionOptions()
            return env.createSession(modelBytes, options).also { session = it }
        }
    }

    private fun labels(context: Context): Map<Int, String> {
        classNames?.let { return it }
        val json = context.assets.open("plant_classes.json").bufferedReader().use { it.readText() }
        return synchronized(this) {
            classNames ?: JSONObject(json).let { obj ->
                obj.keys().asSequence().associate { key -> key.toInt() to obj.getString(key) }
            }.also { classNames = it }
        }
    }

    fun detect(context: Context, source: Bitmap): PlantDetection? {
        val ortSession = load(context)
        val padded = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val scale = min(INPUT_SIZE.toFloat() / source.width, INPUT_SIZE.toFloat() / source.height)
        val width = (source.width * scale).roundToInt()
        val height = (source.height * scale).roundToInt()
        val left = (INPUT_SIZE - width) / 2
        val top = (INPUT_SIZE - height) / 2
        val canvas = Canvas(padded)
        canvas.drawColor(AndroidColor.rgb(114, 114, 114))
        val resized = Bitmap.createScaledBitmap(source, width, height, true)
        canvas.drawBitmap(resized, left.toFloat(), top.toFloat(), null)

        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        padded.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val input = ByteBuffer.allocateDirect(3 * INPUT_SIZE * INPUT_SIZE * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        val planeSize = INPUT_SIZE * INPUT_SIZE
        for (i in pixels.indices) {
            val pixel = pixels[i]
            input.put(i, AndroidColor.red(pixel) / 255f)
            input.put(planeSize + i, AndroidColor.green(pixel) / 255f)
            input.put(2 * planeSize + i, AndroidColor.blue(pixel) / 255f)
        }
        input.rewind()

        val inputName = ortSession.inputNames.first()
        OnnxTensor.createTensor(env, input, longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())).use { tensor ->
            ortSession.run(mapOf(inputName to tensor)).use { outputs ->
                val output = outputs[0]
                val tensorInfo = output.info as? TensorInfo
                    ?: error("El modelo exportado no tiene una salida de detección compatible.")
                val values = mutableListOf<Float>()
                flatten(output.value, values)
                val shape = tensorInfo.shape
                val names = labels(context)
                val best = when {
                    shape.size >= 2 && shape.last() == 6L -> {
                        val rows = values.size / 6
                        (0 until rows).mapNotNull { row ->
                            val base = row * 6
                            makeDetection(
                                source, scale, left, top,
                                values[base], values[base + 1], values[base + 2], values[base + 3],
                                values[base + 4], values[base + 5].roundToInt(), names
                            )
                        }.maxByOrNull { it.confidence }
                    }
                    shape.size >= 2 && shape[shape.size - 2] == 6L -> {
                        val rows = values.size / 6
                        (0 until rows).mapNotNull { row ->
                            makeDetection(
                                source, scale, left, top,
                                values[row], values[rows + row], values[2 * rows + row], values[3 * rows + row],
                                values[4 * rows + row], values[5 * rows + row].roundToInt(), names
                            )
                        }.maxByOrNull { it.confidence }
                    }
                    shape.size == 3 && shape[0] == 1L && shape[1] == 4L + names.size -> {
                        // Salida cruda YOLO: [1, 4 + clases, predicciones], sin NMS.
                        // Elegimos la predicción de mayor confianza; así una salida vacía
                        // se convierte simplemente en "sin detección" y nunca se reshapea.
                        val count = shape[2].toInt()
                        var candidate: PlantDetection? = null
                        for (i in 0 until count) {
                            var classId = -1
                            var confidence = 0f
                            for (classIndex in names.keys) {
                                val score = values[(4 + classIndex) * count + i]
                                if (score > confidence) {
                                    confidence = score
                                    classId = classIndex
                                }
                            }
                            if (classId < 0 || confidence < CONFIDENCE_THRESHOLD) continue
                            val cx = values[i]
                            val cy = values[count + i]
                            val w = values[2 * count + i]
                            val h = values[3 * count + i]
                            val detection = makeDetection(
                                source, scale, left, top,
                                cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f,
                                confidence, classId, names
                            )
                            if (detection != null && (candidate == null || detection.confidence > candidate.confidence)) {
                                candidate = detection
                            }
                        }
                        candidate
                    }
                    else -> error("Salida ONNX inesperada: ${shape.contentToString()}.")
                }
                return best
            }
        }
    }

    private fun makeDetection(
        source: Bitmap,
        scale: Float,
        left: Int,
        top: Int,
        x1Model: Float,
        y1Model: Float,
        x2Model: Float,
        y2Model: Float,
        confidence: Float,
        classId: Int,
        names: Map<Int, String>
    ): PlantDetection? {
        if (confidence < CONFIDENCE_THRESHOLD || confidence > 1f) return null
        val x1 = ((x1Model - left) / scale).coerceIn(0f, source.width.toFloat())
        val y1 = ((y1Model - top) / scale).coerceIn(0f, source.height.toFloat())
        val x2 = ((x2Model - left) / scale).coerceIn(0f, source.width.toFloat())
        val y2 = ((y2Model - top) / scale).coerceIn(0f, source.height.toFloat())
        if (x2 <= x1 || y2 <= y1) return null
        return PlantDetection(names[classId] ?: "Clase $classId", confidence, floatArrayOf(x1, y1, x2, y2))
    }

    private fun flatten(value: Any?, out: MutableList<Float>) {
        when (value) {
            is Number -> out += value.toFloat()
            is FloatArray -> value.forEach(out::add)
            is DoubleArray -> value.forEach { out += it.toFloat() }
            is IntArray -> value.forEach { out += it.toFloat() }
            is Array<*> -> value.forEach { flatten(it, out) }
            else -> error("Tipo de salida ONNX no compatible: ${value?.javaClass?.name ?: "null"}")
        }
    }
}

private fun annotate(source: Bitmap, detection: PlantDetection): Bitmap {
    val result = source.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(result)
    val scale = max(source.width, source.height) / 480f
    val stroke = max(3f, 4f * scale)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.GREEN
        style = Paint.Style.STROKE
        strokeWidth = stroke
    }
    val b = detection.box
    canvas.drawRect(b[0], b[1], b[2], b[3], paint)
    paint.style = Paint.Style.FILL
    paint.textSize = max(18f, 24f * scale)
    val label = "${detection.name} ${(detection.confidence * 100).roundToInt()}%"
    val y = max(paint.textSize, b[1] - 8f * scale)
    canvas.drawText(label, b[0], y, paint)
    return result
}
