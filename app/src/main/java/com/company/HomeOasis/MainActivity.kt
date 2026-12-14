package com.company.HomeOasis

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.company.HomeOasis.ui.theme.ControlScreen
import com.company.HomeOasis.ui.theme.DetectorPlantaScreen
import com.company.HomeOasis.ui.theme.GraficosScreen
import com.company.HomeOasis.ui.theme.HomeOasisTheme
import com.company.HomeOasis.ui.theme.HomeOasisViewModel
import com.company.HomeOasis.ui.theme.LoginScreen
import com.company.HomeOasis.ui.theme.PanelScreen
import com.company.HomeOasis.ui.theme.Paleta
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HomeOasisTheme { Raiz() } }
    }
}

@Composable
private fun Raiz() {
    var sesion by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser != null) }
    if (!sesion) {
        LoginScreen { sesion = true }
    } else {
        Principal { FirebaseAuth.getInstance().signOut(); sesion = false }
    }
}

@Composable
private fun Principal(onSalir: () -> Unit) {
    val vm: HomeOasisViewModel = viewModel()
    var tab by remember { mutableIntStateOf(0) }
    ProcesoNotifications(vm)
    val pestanas = listOf(
        "Panel" to Icons.Default.Home,
        "Planta" to Icons.Default.Info,
        "Control" to Icons.Default.Settings,
        "Gráficos" to Icons.Default.Info
    )
    Scaffold(
        containerColor = Paleta.Fondo,
        bottomBar = {
            NavigationBar(containerColor = Paleta.Tarjeta) {
                pestanas.forEachIndexed { i, (nombre, icono) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icono, contentDescription = nombre) },
                        label = { Text(nombre) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> PanelScreen(vm, onSalir)
                1 -> DetectorPlantaScreen { sensor, planta -> vm.asignarPlanta(sensor, planta) }
                2 -> ControlScreen(vm)
                else -> GraficosScreen(vm)
            }
        }
    }
}

@Composable
private fun ProcesoNotifications(vm: HomeOasisViewModel) {
    val context = LocalContext.current
    val estado by vm.estado.collectAsState()
    var procesoAnterior by remember { mutableStateOf<Boolean?>(null) }
    val permisoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel("homeoasis_proceso", "Proceso de riego", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val procesoActual = estado?.sistema?.procesoIniciado
    LaunchedEffect(procesoActual) {
        if (procesoActual == null) return@LaunchedEffect
        val anterior = procesoAnterior
        procesoAnterior = procesoActual
        if (anterior == null || anterior == procesoActual) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return@LaunchedEffect

        val titulo = if (procesoActual) "Riego iniciado" else "Riego detenido"
        val mensaje = if (procesoActual) "HomeOasis inició el proceso de riego." else "El proceso de riego terminó o fue detenido."
        val aviso = NotificationCompat.Builder(context, "homeoasis_proceso")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(mensaje)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(if (procesoActual) 1 else 2, aviso)
    }
}
