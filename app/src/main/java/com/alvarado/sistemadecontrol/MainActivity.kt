package com.alvarado.sistemadecontrol

import android.Manifest
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File


private fun crearCanalNotificaciones(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val canalSOS = NotificationChannel(
            "CANAL_SOS",
            "Alertas de Pánico",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            description = "Canal para notificaciones de emergencia de los hijos"
            enableVibration(true)
            // ESTO LE DA EL SONIDO DE ALERTA SÍSMICA AL CANAL
            val soundUri = Uri.parse("android.resource://${context.packageName}/raw/alertascp")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(soundUri, audioAttributes)
        }

        val canalServicio = NotificationChannel(
            "CANAL_SERVICIO",
            "Servicio de Monitoreo",
            NotificationManager.IMPORTANCE_LOW // Silencioso, solo icono arriba
        ).apply {
            description = "Mantiene la conexión con las alertas en segundo plano"
            setShowBadge(false)
        }

        manager.createNotificationChannel(canalSOS)
        manager.createNotificationChannel(canalServicio)
    }
}

class AudioGestion(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null

    fun iniciarGrabacion(nombreArchivo: String) {
        audioFile = File(context.cacheDir, "$nombreArchivo.mp3")
        mediaRecorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(audioFile?.absolutePath)
            prepare()
            start()
        }
    }

    fun detenerGrabacion(): File? {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaRecorder = null
        return audioFile
    }
}

class MainActivity : ComponentActivity() {

    private val handlerUbicacion = Handler(Looper.getMainLooper())
    private var tareaUbicacion: Runnable? = null
    private var bloquearPorAppActivo by mutableStateOf(false)
    private var escuchaDesbloqueoEnVivo: com.google.firebase.firestore.ListenerRegistration? = null
    override fun onResume() {
        super.onResume()
        val accion = intent.getStringExtra("ACCION")
        if (accion == "BLOQUEAR_POR_APP") {
            conectarEscuchaDesbloqueoInmediato()
            activarModoQuioscoOficial()
        }
    }

    private fun activarModoQuioscoOficial() {
        if (android.os.Debug.isDebuggerConnected()) return

        try {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val cn = android.content.ComponentName(this, MiAdministradorReceptor::class.java)

            // 1. Verificación de Administrador
            if (dpm.isAdminActive(cn)) {
                // --- FORZAR AFILIACIÓN EN TIEMPO DE EJECUCIÓN (Con control de versión) ---
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    try {
                        dpm.setAffiliationIds(cn, setOf("com.alvarado.sistemadecontrol"))
                    } catch (e: Exception) {
                        // Ignorar si ya está afiliado
                    }
                }
                // Aplicamos restricciones de interfaz
                dpm.addUserRestriction(cn, "no_status_bar")
                dpm.addUserRestriction(cn, "no_notification_shade")

                // --- AÑADIDO: Autorización programática para LockTask ---
                // Esto le dice al sistema que esta app tiene permiso de ser bloqueada en pantalla completa
                dpm.setLockTaskPackages(cn, arrayOf(packageName))

                dpm.setStatusBarDisabled(cn, true)

                android.util.Log.d("QUIOSCO", "Políticas aplicadas exitosamente.")
            } else {
                android.util.Log.e("QUIOSCO", "El administrador no está activo.")
                return // No tiene sentido continuar si no somos admin
            }

            // 2. Iniciar LockTask (Modo Quiosco)
            val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            if (am.lockTaskModeState == android.app.ActivityManager.LOCK_TASK_MODE_NONE) {
                // --- AJUSTE: Ejecutamos el startLockTask después de haber autorizado el paquete arriba ---
                startLockTask()
                android.util.Log.d("QUIOSCO", "LockTask iniciado.")
            }

            // 3. Activar modo inmersivo
            setImmersiveMode()

        } catch (e: Exception) {
            android.util.Log.e("QUIOSCO", "Error crítico en activarModoQuioscoOficial: ${e.message}")
        }
    }
    private fun setImmersiveMode() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        window.decorView.setOnSystemUiVisibilityChangeListener { visibility ->
            if ((visibility and android.view.View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                window.decorView.postDelayed({
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }, 500)
            }
        }
    }

    private fun desactivarModoQuioscoOficial() {
        try {
            val dpm =
                getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val cn = android.content.ComponentName(this, MiAdministradorReceptor::class.java)

            if (dpm.isProfileOwnerApp(packageName)) {
                dpm.setStatusBarDisabled(cn, false)
            }
            stopLockTask()
        } catch (e: Exception) {
            Log.e("QUIOSCO", "Error al liberar: ${e.message}")
        }
    }

    private var overlayView: android.view.View? = null

    private fun conectarEscuchaDesbloqueoInmediato() {
        val uidHijo = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

        // Cancelamos cualquier escucha previa para no duplicar hilos
        escuchaDesbloqueoEnVivo?.remove()

        escuchaDesbloqueoEnVivo = db.collection("usuarios").document(uidHijo)
            .addSnapshotListener { snapshot, error ->
                if (snapshot != null && snapshot.exists()) {

                    val usm =
                        getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
                    val hora = System.currentTimeMillis()
                    val stats = usm.queryUsageStats(
                        android.app.usage.UsageStatsManager.INTERVAL_DAILY,
                        hora - 10000,
                        hora
                    )
                    val appActual = stats?.maxByOrNull { it.lastTimeUsed }?.packageName ?: ""

                    val sigueBloqueada = ControlBloqueo.listaPaquetesBloqueados.contains(appActual)

                    if (!sigueBloqueada && appActual.isNotEmpty() && appActual != packageName) {
                        android.util.Log.d(
                            "MainActivity",
                            "¡El padre la desbloqueó en vivo! Cerrando pantalla de bloqueo."
                        )
                        desactivarModoQuioscoOficial()
                        bloquearPorAppActivo = false
                        finish()
                    }
                }
            }
    }

    private fun irAlHomeSeguro() {
        desactivarModoQuioscoOficial()
        // Rompemos la activity actual por completo para que no se quede congelada en el fondo
        escuchaDesbloqueoEnVivo?.remove()

        val intentHome = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intentHome)
        finish() // 👈 Forzamos la muerte limpia de la pantalla de bloqueo
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setImmersiveMode() // Fuerza la ocultación cada vez que la app recupera el foco
        }
    }

    private fun verificarPermisoOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        org.osmdroid.config.Configuration.getInstance().load(
            applicationContext,
            android.preference.PreferenceManager.getDefaultSharedPreferences(applicationContext)
        )
        org.osmdroid.config.Configuration.getInstance().userAgentValue = packageName

        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }

        if (mode != AppOpsManager.MODE_ALLOWED) {
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            startActivity(intent)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        crearCanalNotificaciones(this)

        val channel = NotificationChannel(
            "canal_gps",
            "Rastreo de Seguridad",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantiene la ubicación actualizada"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
        ControlBloqueo.inicializarGPS(this)
        verificarPermisoOverlay()

        if (intent?.getStringExtra("ACCION") == "BLOQUEAR_POR_APP") {
            bloquearPorAppActivo = true
        }

        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF000000)) {
                val navController = rememberNavController()
                val context = LocalContext.current
                val auth = FirebaseAuth.getInstance()
                val db = FirebaseFirestore.getInstance()

                var forzarBloqueo by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(forzarBloqueo) {
                    ControlBloqueo.estaBloqueadoActivo = forzarBloqueo

                    if (forzarBloqueo) {
                        // Llamamos a la función completa que configuramos arriba
                        activarModoQuioscoOficial()
                    } else {
                        desactivarModoQuioscoOficial()
                    }
                }

                val launcherPermiso = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { estaAceptado ->
                    if (estaAceptado) iniciarServiciosHijo(context)
                }

                LaunchedEffect(auth.currentUser) {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        db.collection("usuarios").document(uid).get()
                            .addOnSuccessListener { snapshot ->
                                val rol = snapshot.getString("rol") ?: ""
                                if (rol == "hijo") {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val permisoYaDado = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED

                                        if (permisoYaDado) iniciarServiciosHijo(context)
                                        else launcherPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        iniciarServiciosHijo(context)
                                    }
                                } else {
                                    context.stopService(
                                        Intent(
                                            context,
                                            ServicioMonitoreoUso::class.java
                                        )
                                    )
                                    context.stopService(Intent(context, ServicioGPS::class.java))
                                }
                            }
                    }
                }

                LaunchedEffect(auth.currentUser) {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        db.collection("usuarios").document(uid)
                            .addSnapshotListener { snapshot, _ ->
                                if (snapshot != null && snapshot.exists()) {
                                    val rol = snapshot.getString("rol") ?: ""
                                    if (rol == "padre") {
                                        forzarBloqueo = false
                                    } else {
                                        val uso = snapshot.getLong("tiempoUsoDiario") ?: 0L
                                        val tiempoPermitidoTotal =
                                            snapshot.getLong("tiempoRestante") ?: 0L
                                        val activo = snapshot.getBoolean("monitoreoActivo") ?: true

                                        forzarBloqueo =
                                            activo && (uso >= tiempoPermitidoTotal && tiempoPermitidoTotal > 0)
                                    }
                                }
                            }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "carga") {
                        composable("carga") { PantallaDeCargaRol(navController) }
                        composable("login") {
                            PantallaLogin(
                                onIrARegistro = { navController.navigate("registro") },
                                onEntrar = { rol ->
                                    val destino =
                                        if (rol == "padre") "dashboard_padre" else "dashboard_hijo"
                                    navController.navigate(destino) {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("registro") { PantallaRegistro(onVolver = { navController.popBackStack() }) }
                        composable("dashboard_padre") { PantallaDashboard(navController) }
                        composable("dashboard_hijo") {
                            var estaVinculado by remember { mutableStateOf(false) }
                            LaunchedEffect(auth.currentUser?.uid) {
                                auth.currentUser?.uid?.let { uid ->
                                    db.collection("usuarios").document(uid)
                                        .addSnapshotListener { s, _ ->
                                            estaVinculado = s?.contains("padreVinculado") ?: false
                                        }
                                }
                            }
                            if (estaVinculado) PantallaDashboardHijo(navController)
                            else PantallaVincularHijo(onVinculado = { estaVinculado = true })
                        }
                        composable("calendario_notas") { PantallaCalendarioNotas(navController) }
                        composable(
                            route = "PantallaNotas/{fecha}",
                            arguments = listOf(navArgument("fecha") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val fecha = backStackEntry.arguments?.getString("fecha") ?: "Sin fecha"
                            if (auth.currentUser != null) {
                                PantallaNotas(
                                    fechaSeleccionada = fecha,
                                    navController = navController,
                                    onGuardarNota = { titulo, contenido ->
                                        val uid = auth.currentUser?.uid
                                        if (uid != null && (titulo.isNotBlank() || contenido.isNotBlank())) {
                                            val nota = hashMapOf(
                                                "titulo" to titulo,
                                                "contenido" to contenido,
                                                "fecha" to fecha,
                                                "timestamp" to com.google.firebase.Timestamp.now()
                                            )
                                            db.collection("usuarios").document(uid)
                                                .collection("notas")
                                                .add(nota)
                                                .addOnSuccessListener {
                                                    navController.navigate("calendario_notas") {
                                                        popUpTo("calendario_notas") {
                                                            inclusive = true
                                                        }
                                                    }
                                                }
                                        }
                                    }
                                )
                            } else {
                                navController.navigate("login") { popUpTo(0) }
                            }
                        }
                        composable(
                            route = "PantallaDetalleNota/{notaId}/{fecha}",
                            arguments = listOf(
                                navArgument("notaId") { type = NavType.StringType },
                                navArgument("fecha") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val notaId = backStackEntry.arguments?.getString("notaId") ?: ""
                            val fecha = backStackEntry.arguments?.getString("fecha") ?: ""
                            PantallaDetalleNota(navController, notaId, fecha)
                        }
                        composable(
                            route = "PantallaEditarNota/{notaId}",
                            arguments = listOf(navArgument("notaId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("notaId") ?: ""
                            PantallaEditarNota(navController, id)
                        }
                        composable("ajustes") {
                            PantallaAjustes(
                                navController = navController,
                                onCerrarSesion = {
                                    auth.signOut()
                                    navController.navigate("login") { popUpTo(0) }
                                }
                            )
                        }
                        composable(
                            route = "detalle_hijo/{hijoId}/{nombreHijo}",
                            arguments = listOf(
                                navArgument("hijoId") { type = NavType.StringType },
                                navArgument("nombreHijo") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("hijoId") ?: ""
                            val nombre = backStackEntry.arguments?.getString("nombreHijo") ?: "Hijo"
                            PantallaDetalleHijo(navController, id, nombre)
                        }
                        composable(
                            route = "rastreo_hijo/{hijoId}/{nombreHijo}",
                            arguments = listOf(
                                navArgument("hijoId") { type = NavType.StringType },
                                navArgument("nombreHijo") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("hijoId") ?: ""
                            val nombre = backStackEntry.arguments?.getString("nombreHijo") ?: "Hijo"
                            PantallaRastreoHijo(navController, id, nombre)
                        }
                        composable("historial_alertas") {
                            val uidPadre = auth.currentUser?.uid ?: ""
                            PantallaHistorialAlertas(
                                db = db,
                                padreUid = uidPadre,
                                navController = navController
                            )
                        }
                        composable("mapa_general") { PantallaRastreoHijo() }
                        composable("selector_apps/{idHijo}") { backStackEntry ->
                            val idHijo = backStackEntry.arguments?.getString("idHijo") ?: ""
                            PantallaSelectorApps(
                                idHijo = idHijo,
                                onVolver = { navController.popBackStack() })
                        }
                    }

                    if (forzarBloqueo || bloquearPorAppActivo) {
                        val titulo =
                            if (forzarBloqueo) "TIEMPO AGOTADO" else "APLICACIÓN RESTRINGIDA"
                        val mensaje =
                            if (forzarBloqueo) "Límite diario alcanzado." else "Uso no permitido."
                        val colorIcono = if (forzarBloqueo) Color(0xFF039BE5) else Color.Red

                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Black
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Aquí podrías poner un Icon() en lugar de la imagen XML
                                Text(
                                    text = titulo,
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineLarge
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = mensaje,
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(modifier = Modifier.height(32.dp))

                                if (forzarBloqueo) {
                                    Button(onClick = {
                                        val uidHijo = auth.currentUser?.uid ?: ""
                                        if (uidHijo.isNotEmpty()) enviarAlertaPanico(
                                            db,
                                            uidHijo,
                                            context
                                        )
                                    }) {
                                        Text("ENVIAR ALERTA SOS")
                                    }
                                } else {
                                    Button(onClick = { irAlHomeSeguro() }) {
                                        Text("REGRESAR")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    private fun iniciarServiciosHijo(context: Context) {
        val intentMonitoreo = Intent(context, ServicioMonitoreoUso::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intentMonitoreo)
        } else {
            context.startService(intentMonitoreo)
        }

        val intentGPS = Intent(context, ServicioGPS::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intentGPS)
        } else {
            context.startService(intentGPS)
        }
        Log.d("SISTEMA", "Servicios de Monitoreo y GPS iniciados correctamente.")
    }
}