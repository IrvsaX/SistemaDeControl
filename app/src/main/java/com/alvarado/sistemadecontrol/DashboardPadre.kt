package com.alvarado.sistemadecontrol


import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode // Importante para el Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.foundation.lazy.items // <--- ESTE falta para reconocer 'items'
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.LocationOn // Para GPS
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.graphicsLayer
import com.journeyapps.barcodescanner.ScanContract
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxSize
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun PantallaDashboard(navController: NavHostController) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    val auth = if (!isPreview) FirebaseAuth.getInstance() else null
    val db = if (!isPreview) FirebaseFirestore.getInstance() else null
    val userId = auth?.currentUser?.uid

    // Importar: com.journeyapps.barcodescanner.ScanContract y ScanOptions
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ScanContract(),
        onResult = { result ->
            if (result.contents != null) {
                // result.contents trae el código de 6 dígitos que escaneó
                vincularHijoLogica(result.contents, db!!, auth!!, context, { /* onExito */ })
            }
        }
    )

    var mostrarDialogoVinculacion by remember { mutableStateOf(false) }

    var nombreUsuario by remember { mutableStateOf(if (isPreview) "Irvin (Padre)" else "...") }
    var listaHijos by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    var monitoreoActivo by remember { mutableStateOf(true) }

    // --- LÓGICA DE SCROLL PARA COLAPSAR ---
    val lazyListState = rememberLazyListState()
    val factorColapso by remember {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset / 300f).coerceIn(0f, 1f)
        }
    }
    val alturaHeader by animateDpAsState(
        targetValue = miLerp(190.dp, 85.dp, factorColapso),
        animationSpec = spring(stiffness = Spring.StiffnessLow)
    )

    val radioEsquinas by animateDpAsState(
        targetValue = miLerp(40.dp, 24.dp, factorColapso)
    )

    val tamañoTexto by animateFloatAsState(
        targetValue = miLerp(1f, 0.75f, factorColapso)
    )

    LaunchedEffect(Unit) {
        // 1. Iniciar el servicio de notificaciones
        val intent = Intent(context, NotificacionService::class.java)
        context.startService(intent)

        val horaArranque = com.google.firebase.Timestamp.now()
        val uidPadre = auth?.currentUser?.uid ?: return@LaunchedEffect
        if (db == null) return@LaunchedEffect

        // --- MEJORA DE VELOCIDAD: ESCUCHA GLOBAL DE ALERTAS ---
        // Usamos collectionGroup para escuchar CUALQUIER alerta de pánico de una vez
        db.collectionGroup("alertas")
            .whereEqualTo("tipo", "PANICO")
            .whereEqualTo("leido", false)
            .whereGreaterThan("fecha", horaArranque)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    android.util.Log.e("Firebase", "Error en escucha global: ${error.message}")
                    return@addSnapshotListener
                }

                snapshots?.documentChanges?.forEach { dc ->
                    if (dc.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        val doc = dc.document

                        // Verificamos que esta alerta sea de un hijo vinculado a ESTE padre
                        // (Opcional si tus reglas de seguridad ya filtran esto)
                        val mensaje = doc.getString("mensaje") ?: "¡Necesito ayuda!"

                        // DISPARAR NOTIFICACIÓN RUIDOSA AL INSTANTE
                        dispararNotificacionAlarma(context, mensaje)

                        android.util.Log.d("SOS", "¡Alerta detectada en tiempo real!")
                    }
                }
            }

        // --- LÓGICA DE CONTROL DE TIEMPO (Se mantiene igual) ---
        db.collection("usuarios")
            .whereEqualTo("padreVinculado", uidPadre)
            .addSnapshotListener { snapshots, error ->
                if (error != null) return@addSnapshotListener

                snapshots?.documents?.forEach { hijoDoc ->
                    val nombreHijo = hijoDoc.getString("nombre") ?: "Hijo"
                    val uso = hijoDoc.getLong("tiempoUsoDiario") ?: 0L
                    val limite = hijoDoc.getLong("tiempoRestante") ?: 0L
                    val monitoreoActivoHijo = hijoDoc.getBoolean("monitoreoActivo") ?: true

                    if (uso >= limite && monitoreoActivoHijo && limite > 0) {
                        lanzarNotificacionAlerta(context, nombreHijo)
                    }
                }
            }
    }

    LaunchedEffect(userId) {
        if (!isPreview && userId != null && db != null) {
            db.collection("usuarios").document(userId).addSnapshotListener { snapshot, _ ->
                nombreUsuario = snapshot?.getString("nombre") ?: "Usuario"
                val idsHijos = snapshot?.get("hijosVinculados") as? List<String> ?: emptyList()
                if (idsHijos.isNotEmpty()) {
                    db.collection("usuarios").whereIn(FieldPath.documentId(), idsHijos)
                        .addSnapshotListener { querySnapshot, _ ->
                            listaHijos = querySnapshot?.documents?.map {
                                val data = it.data ?: emptyMap<String, Any>()
                                data + ("id" to it.id)
                            } ?: emptyList()
                        }
                }
            }
        }
    }



    Scaffold(
        bottomBar = { BarraNavegacionElegante(navController) },
        containerColor = ColorFondoNoche
    ) { paddingInterno ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingInterno)
                .background(ColorFondoNoche)
        ) {
            // --- 1. LISTA ÚNICA DE CONTENIDO ---
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                // Dejamos el espacio fijo del header original para que no salte
                contentPadding = PaddingValues(top = 200.dp, bottom = 24.dp)
            ) {
                item {
                    Text(
                        "Dispositivos Vinculados",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                }

                if (listaHijos.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No hay dispositivos vinculados", color = Color.Gray)
                        }
                    }
                } else {
                    items(listaHijos) { hijo ->
                        val nombreHijo = hijo["nombre"].toString()
                        val idHijo = hijo["id"].toString() // <--- Este es el ID que ya agregaste en el map
                        val estadoHijo = hijo["estadoEstudio"].toString()
                        val estaBocaAbajoReal = (estadoHijo == "Estudiando")

                        // Envolvemos tu tarjeta en un Box para encimarle el botón de GPS
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                                .fillMaxWidth()
                        ) {
                            // Tu tarjeta tal cual la tienes
                            TarjetaDispositivoDinamica(
                                nombre = nombreHijo,
                                estado = if (estaBocaAbajoReal) "Estudiando" else "Dispositivo en uso",
                                estaBocaAbajo = estaBocaAbajoReal,
                                onClick = {
                                    navController.navigate("detalle_hijo/$idHijo/$nombreHijo")
                                }
                            )

                            // BOTÓN GPS: Lo ponemos a la derecha, centrado verticalmente
                            IconButton(
                                onClick = {
                                    // Navegamos a la nueva pantalla de rastreo que creamos
                                    navController.navigate("rastreo_hijo/$idHijo/$nombreHijo")
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd) // Se alinea a la derecha de la tarjeta
                                    .padding(end = 16.dp) // Espacio para que no pegue al borde
                                    .size(40.dp)
                                    .background(Color.Black.copy(alpha = 0.3f), CircleShape) // Un fondo sutil para que resalte
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Rastreo",
                                    tint = Color(0xFF4CAF50), // Verde GPS
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            // --- 2. HEADER COLAPSABLE ANIMADO ---
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(alturaHeader)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(
                        horizontal = miLerp(0.dp, 16.dp, factorColapso),
                        vertical = miLerp(0.dp, 6.dp, factorColapso)
                    ),
                color = ColorFondoTarjetaGlass,
                shape = RoundedCornerShape(
                    bottomStart = radioEsquinas,
                    bottomEnd = radioEsquinas,
                    topStart = miLerp(0.dp, 24.dp, factorColapso),
                    topEnd = miLerp(0.dp, 24.dp, factorColapso)
                ),
                shadowElevation = miLerp(0.dp, 10.dp, factorColapso)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

                    // Botón de Ajustes (Fade suave)
                    Box(modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = 1f - factorColapso }) {
                        IconButton(onClick = { navController.navigate("ajustes") }) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = ColorTextoSecundario)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            // "Holiwis" desaparece suavemente
                            if (factorColapso < 0.5f) {
                                Text(
                                    "Holiwis",
                                    color = ColorTextoSecundario,
                                    modifier = Modifier.graphicsLayer { alpha = 1f - factorColapso * 2 }
                                )
                            }
                            Text(
                                text = nombreUsuario,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = MaterialTheme.typography.displaySmall.fontSize * tamañoTexto
                                ),
                                color = ColorTextoPrimario
                            )
                        }

                        // Avatar que se escala
                        Box(modifier = Modifier.graphicsLayer {
                            scaleX = miLerp(1f, 0.85f, factorColapso)
                            scaleY = miLerp(1f, 0.85f, factorColapso)
                        }) {
                            AvatarUsuario(nombre = nombreUsuario)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MapaAbierto(latitud: Double, longitud: Double) {
    val context = LocalContext.current

    // Recordamos la vista del mapa para que no se reinicie al recomponer
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.0)
        }
    }

    // Actualizamos la posición cuando cambien las coordenadas
    LaunchedEffect(latitud, longitud) {
        val startPoint = GeoPoint(latitud, longitud)
        mapView.controller.setCenter(startPoint)

        // Añadimos un marcador (el puntito)
        mapView.overlays.clear()
        val marker = Marker(mapView)
        marker.position = startPoint
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.title = "Ubicación del Dispositivo"
        mapView.overlays.add(marker)
        mapView.invalidate() // Refrescar mapa
    }

    // Metemos el mapa "clásico" dentro de Compose
    AndroidView(
        factory = { mapView },
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)) // Para que se vea "Glass" y redondeado
    )
}



fun dispararNotificacionAlarma(context: android.content.Context, mensaje: String) {
    val sonidoUri = android.net.Uri.parse("android.resource://${context.packageName}/raw/alertascp")
    val audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager

    // 1. FORZAR VOLUMEN AL MÁXIMO (Para que suene aunque esté en vibrar)
    try {
        val volumenMaximo = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM)
        audioManager.setStreamVolume(
            android.media.AudioManager.STREAM_ALARM,
            volumenMaximo,
            0 // 0 para que no muestre la barrita de volumen en pantalla
        )
    } catch (e: Exception) {
        android.util.Log.e("AudioError", "No se pudo subir el volumen: ${e.message}")
    }

    // 2. DISPARAR SONIDO DIRECTO CON MEDIAPLAYER
    try {
        val mp = android.media.MediaPlayer().apply {
            setDataSource(context, sonidoUri)
            // STREAM_ALARM es el canal que ignora el modo "Silencio/Vibrar"
            setAudioStreamType(android.media.AudioManager.STREAM_ALARM)
            prepare()
            isLooping = true // Sigue sonando hasta que lo detengas
            start()
        }
    } catch (e: Exception) {
        android.util.Log.e("AudioError", "Error en MediaPlayer: ${e.message}")
    }

    // 3. LA NOTIFICACIÓN VISUAL
    val ID_NOTIFICACION_SOS = 999
    val builder = androidx.core.app.NotificationCompat.Builder(context, "CANAL_SOS")
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle("¡ALERTA SOS ACTIVA!")
        .setContentText(mensaje)
        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
        .setCategory(androidx.core.app.NotificationCompat.CATEGORY_ALARM)
        .setSound(sonidoUri)
        .setVibrate(longArrayOf(0, 2000, 500, 2000))
        .setAutoCancel(true)
        .setOngoing(true) // Evita que se borre por accidente
        .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC) // Visible en pantalla bloqueada

    try {
        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(ID_NOTIFICACION_SOS, builder.build())
    } catch (e: Exception) {
        android.util.Log.e("Notificación", "Error: ${e.message}")
    }
}

@Composable
fun DialogoVincularHijo(onDescartar: () -> Unit, onExito: () -> Unit, onEscanearQR: () -> Unit) {
    // 0 = Selección, 1 = Código Manual
    var pasoActual by remember { mutableIntStateOf(0) }
    var codigoIngresado by remember { mutableStateOf("") }
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDescartar,
        shape = RoundedCornerShape(28.dp),
        containerColor = Color(0xFF1E1E1E),
        title = {
            Text(
                if (pasoActual == 0) "Vincular Dispositivo" else "Código Manual",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (pasoActual == 0) {
                    Text("¿Cómo deseas vincular el dispositivo de tu hijo?", color = Color.Gray)
                    Spacer(Modifier.height(24.dp))

                    // OPCIÓN 1: QR
                    Button(
                        onClick = {
                            onEscanearQR() // Abre la cámara
                            onDescartar() // Cierra el diálogo para que no estorbe al escanear
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(8.dp))
                        Text("Escanear Código QR", color = Color.Black)
                    }

                    Spacer(Modifier.height(12.dp))

                    // OPCIÓN 2: MANUAL
                    OutlinedButton(
                        onClick = { pasoActual = 1 },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                    ) {
                        Icon(Icons.Default.Dialpad, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Ingresar Código Manual", color = Color.White)
                    }
                } else {
                    // FORMULARIO MANUAL (Lo que ya tenías)
                    Text("Ingresa los 6 dígitos que aparecen en el otro celular.", color = Color.Gray)
                    Spacer(Modifier.height(16.dp))
                    CampoTextoElegante(
                        valor = codigoIngresado.uppercase(),
                        alCambiar = { if (it.length <= 6) codigoIngresado = it },
                        etiqueta = "Código de 6 dígitos"
                    )
                }
            }
        },
        confirmButton = {
            if (pasoActual == 1) {
                Button(
                    onClick = { /* Tu lógica de vinculación de 6 dígitos que ya tienes */ },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorAcentoPrincipal)
                ) {
                    Text("Vincular", color = Color.Black)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (pasoActual == 1) pasoActual = 0 else onDescartar() }) {
                Text(if (pasoActual == 1) "Atrás" else "Cancelar", color = Color.Gray)
            }
        }
    )
}

