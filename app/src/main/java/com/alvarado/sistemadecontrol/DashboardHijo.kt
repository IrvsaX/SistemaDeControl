package com.alvarado.sistemadecontrol


import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode // Importante para el Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import android.Manifest

@Composable
fun PantallaDashboardHijo(navController: NavHostController) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val auth = if (!isPreview) FirebaseAuth.getInstance() else null
    val db = if (!isPreview) FirebaseFirestore.getInstance() else null
    val userId = auth?.currentUser?.uid
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // --- ESTADOS DE LA UI Y DATOS ---
    var nombreHijo by remember { mutableStateOf(if (isPreview) "(Hijo)" else "Cargando...") }
    var estaBocaAbajo by remember { mutableStateOf(false) }
    var segundosRestantes by remember { mutableIntStateOf(1500) }
    var tiempoFormateado by remember { mutableStateOf("25:00") }
    var tiempoMetaEstudio by remember { mutableLongStateOf(25 * 60L) }
    val progresoAnillo = segundosRestantes / 1500f
    var monitoreoActivo by remember { mutableStateOf(true) }

    // --- NUEVO: LANZADOR DE PERMISOS ---
    val launcherPermisosUbicacion = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val fineLocation = permisos[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocation = permisos[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineLocation || coarseLocation) {
            Log.d("GPS_DEBUG", "Permisos aceptados")
        } else {
            Toast.makeText(context, "Se necesita GPS para el control parental", Toast.LENGTH_LONG).show()
        }
    }

    // --- NUEVO: EFECTO PARA DISPARAR LA SOLICITUD AL ENTRAR ---
    LaunchedEffect(Unit) {
        val tieneFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!tieneFine) {
            launcherPermisosUbicacion.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // --- 1. LÓGICA DE FIREBASE (SINCRONIZACIÓN TIEMPOS DE ESTUDIO) ---
    LaunchedEffect(userId) {
        if (!isPreview && userId != null && db != null) {
            obtenerYSubirAppsInstaladas(context, userId)
            // NUEVO: LE DECIMOS A NUESTRO OBJETO CONTROLBLOQUEO QUE ENCIENDA EL VIGILANTE
            ControlBloqueo.iniciarEscuchaAppsBloqueadas(db, userId, context)
            db.collection("usuarios").document(userId).addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {

                    monitoreoActivo = snapshot.getBoolean("monitoreoActivo") ?: true
                    nombreHijo = snapshot.getString("nombre") ?: "Usuario"
                    val limitePadre = snapshot.getLong("tiempoRestante") ?: 1500L
                    tiempoMetaEstudio = limitePadre
                    val restanteBD = snapshot.getLong("limiteEstudio")?.toInt() ?: limitePadre.toInt()
                    segundosRestantes = restanteBD
                    val mins = restanteBD / 60
                    val segs = restanteBD % 60
                    tiempoFormateado = String.format("%02d:%02d", mins, segs)
                    val hoy = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                    val ultimaFecha = snapshot.getString("ultimaFechaReseteo") ?: ""

                    if (ultimaFecha != hoy) {
                        db.collection("usuarios").document(userId).update(
                            "tiempoRestante", limitePadre,
                            "tiempoUsoDiario", 0,
                            "ultimaFechaReseteo", hoy
                        )
                    }
                }
            }
        }
    }

    // --- 2. LÓGICA DEL SENSOR ---
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val listener = remember {
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val z = event?.values?.get(2) ?: 0f
                val nuevoEstado = z < -8.5

                if (nuevoEstado != estaBocaAbajo) {
                    estaBocaAbajo = nuevoEstado
                    if (!isPreview && userId != null) {
                        db?.collection("usuarios")?.document(userId)
                            ?.update("estadoEstudio", if (estaBocaAbajo) "Estudiando" else "Activo")
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
    }

    DisposableEffect(Unit) {
        sensorManager.registerListener(listener, acelerometro, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    // --- 3. LÓGICA DEL TEMPORIZADOR ---
    LaunchedEffect(estaBocaAbajo) {
        if (estaBocaAbajo && segundosRestantes > 0) {
            while (segundosRestantes > 0 && estaBocaAbajo) {
                kotlinx.coroutines.delay(1000L)
                segundosRestantes--

                val mins = segundosRestantes / 60
                val segs = segundosRestantes % 60
                tiempoFormateado = String.format("%02d:%02d", mins, segs)

                if (segundosRestantes % 10 == 0 && userId != null) {
                    db?.collection("usuarios")?.document(userId)
                        ?.update("limiteEstudio", segundosRestantes)
                }
            }

            if (segundosRestantes <= 0 && userId != null) {
                db?.collection("usuarios")?.document(userId)
                    ?.update("estaBloqueado", false, "monitoreoActivo", false, "estadoEstudio", "Terminado")
            }
        }
    }

    LaunchedEffect(Unit) {
        val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
            com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
            30000 // Intervalo de tiempo: 30 segundos (puedes subirlo a 60000 para 1 min)
        ).build()

        // 2. Definimos qué hacer cada que recibamos una ubicación
        val locationCallback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(p0: com.google.android.gms.location.LocationResult) {
                for (location in p0.locations) {
                    // Mandamos a Firebase automáticamente
                    enviarUbicacionAFirebase(location.latitude, location.longitude)
                    android.util.Log.d("GPS_DEBUG", "Actualización automática: ${location.latitude}")
                }
            }
        }

        // 3. Encendemos el rastreador
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                android.os.Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            android.util.Log.e("GPS_DEBUG", "Sin permisos para rastreo continuo")
        }
    }

    // --- 4. ANIMACIONES DE SCROLL ---
    val scrollState = rememberScrollState()
    val factorColapso = (scrollState.value / 300f).coerceIn(0f, 1f)

    val alturaHeader by animateDpAsState(targetValue = miLerp(190.dp, 85.dp, factorColapso))
    val radioEsquinas by animateDpAsState(targetValue = miLerp(40.dp, 24.dp, factorColapso))
    val tamañoTexto by animateFloatAsState(targetValue = miLerp(1f, 0.75f, factorColapso))

    Scaffold(
        bottomBar = { BarraNavegacionElegante(navController) },
        containerColor = ColorFondoNoche
    ) { paddingInterno ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingInterno).background(ColorFondoNoche)) {

            Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(200.dp))

                Text("Tiempo de Enfoque", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(16.dp))

                TarjetaTemporizadorCircular(estaBocaAbajo = estaBocaAbajo, tiempoTexto = tiempoFormateado, progreso = progresoAnillo)

                Spacer(Modifier.height(32.dp))
                Text("Restricciones Activas", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(16.dp))

                TarjetaDispositivo(titulo = "Límite de Tiempo", subtitulo = if (monitoreoActivo) "Protección Activa" else "Tiempo Libre", estaActivo = monitoreoActivo, onClick = {})
                Spacer(Modifier.height(6.dp))
                TarjetaDispositivo(titulo = "Ubicación", subtitulo = "Tiempo real", estaActivo = true, onClick = {})
                Spacer(Modifier.height(100.dp))
            }

            // HEADER COLAPSABLE
            Surface(
                modifier = Modifier.fillMaxWidth().height(alturaHeader).align(Alignment.TopCenter).statusBarsPadding()
                    .padding(horizontal = miLerp(0.dp, 16.dp, factorColapso), vertical = miLerp(0.dp, 6.dp, factorColapso)),
                color = ColorFondoTarjetaGlass,
                shape = RoundedCornerShape(
                    bottomStart = radioEsquinas, bottomEnd = radioEsquinas,
                    topStart = miLerp(0.dp, 24.dp, factorColapso), topEnd = miLerp(0.dp, 24.dp, factorColapso)
                ),
                shadowElevation = miLerp(0.dp, 10.dp, factorColapso)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    Box(modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = 1f - factorColapso }) {
                        IconButton(onClick = { navController.navigate("ajustes") }) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = ColorTextoSecundario)
                        }
                    }

                    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (factorColapso < 0.5f) {
                                Text("Holiwis", style = MaterialTheme.typography.titleMedium, color = ColorTextoSecundario,
                                    modifier = Modifier.graphicsLayer { alpha = 1f - factorColapso * 2 })
                            }
                            Text(text = nombreHijo, color = ColorTextoPrimario,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = MaterialTheme.typography.displaySmall.fontSize * tamañoTexto
                                )
                            )
                        }
                        Box(modifier = Modifier.graphicsLayer {
                            scaleX = miLerp(1f, 0.85f, factorColapso); scaleY = miLerp(1f, 0.85f, factorColapso)
                        }) {
                            AvatarUsuario(nombre = nombreHijo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PantallaVincularHijo(onVinculado: () -> Unit) {
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    var codigo by remember { mutableStateOf("...") }
    val context = LocalContext.current

    // 1. Generar y guardar el código en Firestore al abrir la pantalla
    LaunchedEffect(Unit) {
        val nuevoCodigo = VinculacionManager.generarCodigo() // Tu función de 6 dígitos
        val uid = auth.currentUser?.uid
        uid?.let {
            db.collection("usuarios").document(it)
                .update("codigoVinculacion", nuevoCodigo)
                .addOnSuccessListener {
                    codigo = nuevoCodigo
                }
                .addOnFailureListener {
                    Toast.makeText(context, "Error al generar código", Toast.LENGTH_SHORT).show()
                }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFFF5F5F5) // Un gris muy claro para que el QR resalte
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Vincular Dispositivo",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Pide a tu padre que escanee el código QR o ingresalo manualmente.",
                textAlign = TextAlign.Center,
                color = Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(40.dp))

            // --- EL AJUSTE IMPORTANTE AQUÍ ---
            // Solo mostramos el QR si el código ya se generó en Firebase
            if (codigo != "...") {
                VisualizadorQR(uid = codigo) // <-- Ahora el QR contiene el código de 6 dígitos
            } else {
                Box(
                    modifier = Modifier.size(250.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.Black)
                }
            }

            Spacer(Modifier.height(40.dp))

            // Cuadro del código manual con estilo elegante
            Text(
                "Código Manual",
                style = MaterialTheme.typography.labelLarge,
                color = Color.Gray
            )

            Spacer(Modifier.height(8.dp))

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color.Black.copy(alpha = 0.1f)),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = codigo,
                    modifier = Modifier.padding(horizontal = 40.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black,
                    letterSpacing = 4.sp
                )
            }
        }
    }
}