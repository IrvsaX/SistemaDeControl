package com.alvarado.sistemadecontrol

// --- Animaciones ---
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.items

// --- Foundation & Layout ---
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions

// --- Material Icons (Mantenemos tus específicos) ---
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*

// --- Material 3 Components ---
import androidx.compose.material3.*

// --- Runtime & Compose Logic ---
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

// --- UI Graphics & Text ---
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Navigation ---
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// --- QR ---
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.remember
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.google.firebase.firestore.FieldValue
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

import androidx.compose.runtime.setValue
import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import com.google.firebase.firestore.Query
import kotlin.collections.emptyList

// ==========================================
// --- 1. PALETA DE COLORES MONOCROMÁTICA ---
// ==========================================

// Usamos el Negro Mate Profundo como fondo principal de la App.
val ColorFondoLuz = Color(0xFFFFFFFF) // Blanco Puro (para elementos destacados)
val ColorFondoNoche = Color(0xFF121212) // Negro Mate Profundo (Fondo Base)
val ColorTextoPrimario = Color(0xFFF5F5F7) // Blanco Suave (para texto en fondo negro)
val ColorTextoSecundario = Color(0xFF86868B) // Gris Suave (subtítulos y etiquetas)

val ColorAcentoPrincipal = Color(0xFFFFFFFF) // Blanco Puro para botones principales

// Colores de estado (para timeline/indicadores)
val ColorBordeCard = Color(0x1AFFFFFF) // Blanco muy transparente para bordes y divisiones

// Efecto Glassmorphism: Un blanco muy transparente para el fondo de las tarjetas.
val ColorFondoTarjetaGlass = Color(0x1AFFFFFF)

// ==========================================
// --- 2. COMPONENTES REUTILIZABLES ---
// ==========================================

// --- Botón Principal Elegante ---
// Mezcla el borde redondeado de la Img 2 con la altura elegante de la Img 1.
@Composable
fun BotonPrincipalElegante(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            // Fondo blanco para el botón principal
            containerColor = ColorAcentoPrincipal,
            contentColor = ColorFondoNoche // Texto negro sobre botón blanco
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
    ) {
        Text(text = texto, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}

// --- Campo de Texto Minimalista ---
// --- Campo de Texto Minimalista con soporte para "Ojito" ---
@Composable
fun CampoTextoElegante(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    esPassword: Boolean = false,
    modifier: Modifier = Modifier,
    iconoFinal: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta, color = ColorTextoSecundario) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        // Aquí se decide si se ocultan los puntos o se ve el texto
        visualTransformation = if (esPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (esPassword) KeyboardType.Password else KeyboardType.Email
        ),
        // ASIGNAMOS EL ÍCONO AQUÍ
        trailingIcon = iconoFinal,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ColorTextoPrimario,
            unfocusedTextColor = ColorTextoPrimario,
            focusedBorderColor = ColorAcentoPrincipal,
            unfocusedBorderColor = ColorBordeCard,
            focusedLabelColor = ColorAcentoPrincipal,
            unfocusedLabelColor = ColorTextoSecundario,
            cursorColor = ColorAcentoPrincipal,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        singleLine = true
    )
}

// --- Tarjeta de Sensor / Dispositivo ---
// Fusiona la estructura de tarjeta de la Img 2 con el indicador de estado circular de la Img 3.
@Composable
fun TarjetaDispositivo(titulo: String, subtitulo: String, estaActivo: Boolean, onClick: () -> Unit) {
    val colorRojoAcento = Color(0xFFFF5252)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), // Un pequeño respiro entre tarjetas
        color = ColorFondoTarjetaGlass, // Fondo transparente
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ColorBordeCard)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // --- CÍRCULO DINÁMICO ---
            Surface(
                shape = CircleShape,
                // Si está activo: Blanco traslúcido. Si es X: Rojo traslúcido.
                color = if (estaActivo) Color.White.copy(alpha = 0.1f) else colorRojoAcento.copy(alpha = 0.2f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (estaActivo) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = null,
                        // El icono cambia entre Blanco y el Rojo exacto
                        tint = if (estaActivo) Color.White else colorRojoAcento,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulo, color = Color.White, fontWeight = FontWeight.Bold)
                Text(text = subtitulo, color = ColorTextoSecundario, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// --- Cabecera de Dashboard con Hola y Avatar ---
// Toma la estructura de la Img 2.
@Composable
fun CabeceraDashboard(nombreUsuario: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Holiwis", style = MaterialTheme.typography.titleLarge, color = ColorTextoSecundario)
            Text(nombreUsuario, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = ColorTextoPrimario)
        }
        // Avatar circular de usuario
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(ColorTextoSecundario),
            contentAlignment = Alignment.Center
        ) {
            Text(nombreUsuario.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge, color = ColorTextoSecundario)
        }
    }
}

// --- BARRA DE HERRAMIENTAS MONOCROMÁTICA ---
@Composable
fun BarraNavegacionElegante(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = navBackStackEntry?.destination?.route
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    val audioGestion = remember { AudioGestion(context) }

    var rolUsuario by remember { mutableStateOf("") }

    var mostrarConfirmacionPanico by remember { mutableStateOf(false) }

    LaunchedEffect(auth.currentUser?.uid) {
        auth.currentUser?.uid?.let { uid ->
            db.collection("usuarios").document(uid).get().addOnSuccessListener {
                rolUsuario = it.getString("rol") ?: "hijo"
            }
        }
    }

    if (mostrarConfirmacionPanico) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacionPanico = false },
            containerColor = Color.Black,
            title = {
                Text(
                    text = "Confirmar Alerta SOS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "¿Deseas enviar una alerta de pánico inmediata a tus padres?",
                    color = Color.White.copy(alpha = 0.8f)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uid = auth.currentUser?.uid
                        if (uid != null) {
                            // 1. CREAR DOCUMENTO DE ALERTA AL INSTANTE (Sin audio aún)
                            val alertaRef = db.collection("usuarios").document(uid).collection("alertas").document()

                            val alertaInicial = hashMapOf(
                                "tipo" to "PANICO",
                                "mensaje" to "¡ALERTA SOS ACTIVADA! El usuario necesita ayuda inmediata.",
                                "fecha" to com.google.firebase.Timestamp.now(),
                                "leido" to false
                            )

                            // Se envía de inmediato para que el padre reciba la notificación YA
                            alertaRef.set(alertaInicial).addOnSuccessListener {
                                android.util.Log.d("FIREBASE_OK", "Alerta de texto enviada al instante")
                            }

                            // 2. INICIAR GRABACIÓN
                            val nombreAudio = "sos_${System.currentTimeMillis()}"
                            try {
                                audioGestion.iniciarGrabacion(nombreAudio)
                                Toast.makeText(context, "Grabando evidencia (10s)...", Toast.LENGTH_SHORT).show()

                                // 3. ESPERAR A QUE TERMINE PARA SUBIR EL AUDIO
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    val archivo = audioGestion.detenerGrabacion()

                                    if (archivo != null && archivo.exists()) {
                                        val bytes = archivo.readBytes()
                                        val audioBase64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

                                        // ACTUALIZAR LA ALERTA QUE YA CREAMOS ANTES
                                        alertaRef.update("audioData", audioBase64)
                                            .addOnSuccessListener {
                                                android.util.Log.d("FIREBASE_OK", "Audio añadido a la alerta")
                                                Toast.makeText(context, "¡Evidencia de audio enviada!", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                }, 10500)

                            } catch (e: Exception) {
                                android.util.Log.e("PANICO_ERROR", "Error: ${e.message}")
                            }
                        }
                        mostrarConfirmacionPanico = false
                    }
                ) {
                    Text("ENVIAR SOS", color = Color(0xFFFF5252), fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmacionPanico = false }) {
                    Text("CANCELAR", color = Color.White)
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
    NavigationBar(
        containerColor = ColorFondoTarjetaGlass, // Fondo
        tonalElevation = 0.dp,
        modifier = Modifier.clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        // --- BOTÓN 1: INICIO (DINÁMICO SEGÚN ROL) ---
        ItemNavegacionElegante(
            icon = Icons.Default.Home,
            label = "Inicio",
            estaSeleccionado = rutaActual == "dashboard_padre" || rutaActual == "dashboard_hijo",
            onClick = {
                val destino = if (rolUsuario == "padre") "dashboard_padre" else "dashboard_hijo"
                if (rutaActual != destino) {
                    navController.navigate(destino) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        )

        // --- BOTÓN 2: CALENDARIO / AGENDA ---
        ItemNavegacionElegante(
            icon = Icons.Default.DateRange,
            label = "Agenda",
            estaSeleccionado = rutaActual == "calendario_notas",
            onClick = {
                if (rutaActual != "calendario_notas") {
                    navController.navigate("calendario_notas") {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        )

        // --- BOTÓN 3: NUEVO - MAPA DE RASTREO (Solo para el Padre) ---
        if (rolUsuario == "padre") {
            ItemNavegacionElegante(
                icon = Icons.Default.LocationOn,
                label = "Mapa",
                estaSeleccionado = rutaActual?.startsWith("mapa_seguimiento") == true,
                onClick = {
                    navController.navigate("mapa_general") {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }

        // --- BOTÓN 4: Alertas / PÁNICO (Hijo) ---
        ItemNavegacionElegante(
            icon = if (rolUsuario == "padre") Icons.Default.List else Icons.Default.Notifications,
            label = if (rolUsuario == "padre") "Alertas" else "Pánico",
            // Aplicamos el color rojo si es hijo para que resalte
            colorIcono = if (rolUsuario == "hijo") Color(0xFFFF5252) else Color.White,
            estaSeleccionado = rutaActual?.startsWith("historial_alertas") == true,
            onClick = {
                if (rolUsuario == "padre") {
                    navController.navigate("historial_alertas") {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                } else {
                    // Abrimos el diálogo de confirmación
                    mostrarConfirmacionPanico = true
                }
            }
        )
    }
}



fun enviarAlertaPanico(db: FirebaseFirestore, uid: String, context: Context) {
    android.util.Log.d("ALERTA_DEBUG", "Intentando enviar SOS para el UID: $uid")

    val alerta = hashMapOf(
        "tipo" to "PANICO",
        "mensaje" to "¡ALERTA SOS ACTIVADA! El usuario necesita ayuda inmediata.",
        "fecha" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
        "leido" to false,
        "nivelPrioridad" to "ALTA"
    )

    // 2. Importante: Asegúrate de que la ruta sea usuarios -> UID -> alertas
    db.collection("usuarios").document(uid)
        .collection("alertas")
        .add(alerta)
        .addOnSuccessListener { doc ->
            android.util.Log.d("ALERTA_DEBUG", "SOS guardado con éxito. ID: ${doc.id}")
            Toast.makeText(context, "ALERTA SOS ENVIADA AL PADRE", Toast.LENGTH_LONG).show()
        }
        .addOnFailureListener { e ->
            android.util.Log.e("ALERTA_DEBUG", "Error al enviar SOS", e)
            Toast.makeText(context, "Error al enviar alerta: ${e.message}", Toast.LENGTH_SHORT).show()
        }
}

@Composable
fun PantallaHistorialAlertas(db: FirebaseFirestore, padreUid: String, navController: NavHostController) {
    val context = LocalContext.current
    // Instanciamos el reproductor y lo recordamos
    val reproductor = remember { AudioReproductor() }

    var gruposByHijo by remember { mutableStateOf(emptyList<GrupoAlertasHijo>()) }
    var cargando by remember { mutableStateOf(true) }

    // --- FUNCIÓN PARA MARCAR COMO LEÍDA ---
    val marcarAlertaComoLeida = { hijoId: String, alertaId: String ->
        db.collection("usuarios").document(hijoId)
            .collection("alertas").document(alertaId)
            .update("leido", true)
    }

    LaunchedEffect(Unit) {
        if (padreUid.isEmpty()) return@LaunchedEffect

        db.collection("usuarios")
            .whereEqualTo("padreVinculado", padreUid)
            .addSnapshotListener { hijosSnapshot, _ ->
                if (hijosSnapshot == null) {
                    cargando = false
                    return@addSnapshotListener
                }

                val nuevosGrupos = mutableListOf<GrupoAlertasHijo>()

                hijosSnapshot.documents.forEach { hijoDoc ->
                    val nombreHijo = hijoDoc.getString("nombre") ?: "Hijo"
                    val hijoId = hijoDoc.id

                    // Escuchamos las alertas de cada hijo
                    hijoDoc.reference.collection("alertas")
                        .orderBy("fecha", Query.Direction.DESCENDING)
                        .addSnapshotListener { alertasSnap, _ ->
                            val lista = alertasSnap?.map { d ->
                                AlertaModel(
                                    id = d.id,
                                    tipo = d.getString("tipo") ?: "",
                                    mensaje = d.getString("mensaje") ?: "",
                                    fecha = d.getTimestamp("fecha"),
                                    leido = d.getBoolean("leido") ?: false,
                                    // Agregamos el campo audioData por si la alerta lo trae directamente
                                    audioData = d.getString("audioData")
                                )
                            } ?: emptyList()

                            val index = nuevosGrupos.indexOfFirst { it.hijoId == hijoId }
                            if (index != -1) {
                                nuevosGrupos[index] = GrupoAlertasHijo(nombreHijo, lista, hijoId)
                            } else {
                                nuevosGrupos.add(GrupoAlertasHijo(nombreHijo, lista, hijoId))
                            }

                            gruposByHijo = nuevosGrupos.toList()
                            cargando = false
                        }
                }
                if (hijosSnapshot.isEmpty) cargando = false
            }
    }

    Scaffold(
        bottomBar = { BarraNavegacionElegante(navController) },
        containerColor = Color(0xFF0D0D0D) // ColorFondoNoche
    ) { padding ->
        if (cargando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFFBB86FC))
            }
        } else if (gruposByHijo.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin actividad reciente", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                item { Spacer(Modifier.height(40.dp)) }

                item {
                    Text(
                        text = "Centro de Control",
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                gruposByHijo.forEach { grupo ->
                    // Encabezado con el nombre del hijo
                    item {
                        Text(
                            text = grupo.nombreHijo.uppercase(),
                            modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                            color = Color(0xFFBB86FC),
                            fontWeight = FontWeight.Black
                        )
                    }

                    items(grupo.alertas) { alerta ->
                        // Aquí usamos tu TarjetaAlertaOscura pero le pasamos la lógica del audio
                        TarjetaAlertaOscura(
                            alerta = alerta,
                            hijoId = grupo.hijoId,
                            onMarcarLeida = { hId, aId -> marcarAlertaComoLeida(hId, aId) },
                            onPlayAudio = { base64 ->
                                reproductor.reproducirDesdeBase64(base64, context.cacheDir)
                            }
                        )
                    }
                }

                item { Spacer(Modifier.height(100.dp)) }
            }
        }
    }
}
@Composable
fun TarjetaAlertaOscura(alerta: AlertaModel, hijoId: String, onMarcarLeida: (String, String) -> Unit, onPlayAudio: (String) -> Unit // Agregamos el callback para el reproducto
) {
    val esPanico = alerta.tipo == "PANICO" || alerta.tipo == "SOS"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            // Rojo muy oscuro si es pánico no leído, si no, gris premium
            containerColor = if (esPanico && !alerta.leido) Color(0xFF2C1414) else Color(0xFF1A1A1A)
        ),
        shape = RoundedCornerShape(20.dp), // Esquinas un poco más redondeadas
        border = BorderStroke(
            width = 1.dp,
            color = if (esPanico && !alerta.leido) Color.Red.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icono circular de estado
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = if (esPanico && !alerta.leido) Color.Red.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (esPanico) Icons.Default.Warning else Icons.Default.Notifications,
                        contentDescription = null,
                        tint = if (esPanico && !alerta.leido) Color.Red else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(16.dp))

                // Contenido de texto
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (esPanico) "¡ALERTA DE PÁNICO!" else alerta.tipo,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (esPanico && !alerta.leido) Color.Red else Color(0xFFBB86FC),
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = alerta.mensaje,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = alerta.fecha?.toDate()?.toLocaleString() ?: "Reciente",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }

                // Botón de check (Marcar como leída)
                if (!alerta.leido) {
                    IconButton(
                        onClick = { onMarcarLeida(hijoId, alerta.id) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Marcar como leída",
                            tint = Color(0xFF03DAC5) // Verde azulado para el "check"
                        )
                    }
                }
            }

            // Debug temporal: Esto te dirá si la app cree que hay audio o no
            Text(
                text = "Audio detectado: ${if (alerta.audioData != null) "SÍ" else "NO"}",
                color = Color.Yellow,
                fontSize = 10.sp
            )

            // --- SECCIÓN DE AUDIO (Solo si existe audioData) ---
            if (!alerta.audioData.isNullOrEmpty()) {
                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { onPlayAudio(alerta.audioData) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (esPanico) Color.Red.copy(alpha = 0.2f) else Color(
                            0xFF333333
                        )
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "REPRODUCIR EVIDENCIA DE AUDIO",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
@Composable
fun TarjetaAlertaElegante(alerta: AlertaModel) {
    val esPanico = alerta.tipo == "PANICO"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (esPanico) Color(0xFFFFDAD6) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = if (esPanico) BorderStroke(1.dp, Color.Red.copy(alpha = 0.3f)) else null
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(if (esPanico) Color.Red else Color(0xFF2196F3), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (esPanico) Icons.Default.Warning else Icons.Default.Notifications,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(alerta.mensaje, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    text = alerta.fecha?.toDate()?.toLocaleString() ?: "Reciente",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }
    }
}
@Composable
fun RowScope.ItemNavegacionElegante(icon: ImageVector, label: String, estaSeleccionado: Boolean, onClick: () -> Unit, colorIcono: Color = Color.White) {
    NavigationBarItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                // Si está seleccionado o es el de pánico, brilla
                tint = if (estaSeleccionado) Color(0xFFBB86FC) else colorIcono
            )
        },
        label = { Text(label, color = if (estaSeleccionado) Color.White else Color.Gray) },
        selected = estaSeleccionado,
        onClick = onClick,
        colors = NavigationBarItemDefaults.colors(
            indicatorColor = Color.White.copy(alpha = 0.1f)
        )
    )
}

// --- Estado de Estudio Unificado ---
// Reemplazamos el Cyan por gris y blanco para un diseño más limpio.
@Composable
fun EstadoEstudioCard(estaBocaAbajo: Boolean, tiempoTexto: String) {
    // Si está boca abajo, usamos blanco para resaltar. Si no, usamos gris.
    val colorEstado = if (estaBocaAbajo) Color.White else ColorTextoSecundario
    val texto = if (estaBocaAbajo) "MODO ESTUDIO: ACTIVO" else "SISTEMA ACTIVO"

    Surface(
        color = ColorFondoTarjetaGlass, // Fondo transparente
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ColorBordeCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = texto, fontWeight = FontWeight.ExtraBold, color = colorEstado, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (estaBocaAbajo) "Tiempo restante: $tiempoTexto" else "Protección en tiempo real",
                    color = ColorTextoSecundario,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (estaBocaAbajo) {
                Text(
                    text = tiempoTexto,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

// --- Tarjeta de Dispositivo Dinámica (Unificada) ---
@Composable
fun TarjetaDispositivoDinamica(nombre: String, estado: String, estaBocaAbajo: Boolean, onClick: () -> Unit) {
    // Usamos blanco para estudio activo, gris para activo normal.
    val colorEstado = if (estaBocaAbajo) Color.White else ColorTextoSecundario

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = ColorFondoTarjetaGlass // Fondo transparente
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.Transparent, // Fondo transparente para que se vea el fondo de la Card
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ColorBordeCard) // Borde gris sutil
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icono con círculo de estado
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = colorEstado.copy(alpha = 0.1f) // Círculo gris transparente
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = colorEstado,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    // Puntito de luz monocromático
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (estaBocaAbajo) Color.White else Color.Transparent) // Solo brilla en modo estudio
                            .border(2.dp, ColorFondoNoche, CircleShape) // Borde negro
                    )
                }

                Spacer(Modifier.width(16.dp))

                Column {
                    Text(nombre, color = ColorTextoPrimario, fontWeight = FontWeight.Bold)
                    Text(
                        text = estado,
                        color = ColorTextoSecundario,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

// --- Temporizador Circular Unificado (Monocromático) ---
@Composable
fun TarjetaTemporizadorCircular(estaBocaAbajo: Boolean, tiempoTexto: String, progreso: Float) {
    val colorProgreso = if (estaBocaAbajo) Color.White else ColorTextoSecundario

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp), // Altura equivalente a dos tarjetas
        color = ColorFondoTarjetaGlass, // Fondo transparente
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ColorBordeCard)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Anillo de fondo (blanco muy transparente)
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.size(140.dp),
                    color = Color.White.copy(alpha = 0.05f),
                    strokeWidth = 8.dp,
                    strokeCap = StrokeCap.Round
                )
                // Anillo de progreso real (Monocromático)
                CircularProgressIndicator(
                    progress = { progreso },
                    modifier = Modifier.size(140.dp),
                    color = colorProgreso,
                    strokeWidth = 8.dp,
                    strokeCap = StrokeCap.Round
                )
                // Tiempo al centro
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tiempoTexto,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = if (estaBocaAbajo) "ESTUDIANDO" else "PAUSADO",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColorTextoSecundario
                    )
                }
            }
        }
    }
}

@Composable
fun AvatarUsuario(nombre: String) {
    // Obtenemos la primera letra y la hacemos mayúscula
    val inicial = nombre.firstOrNull()?.uppercase() ?: "?"

    Surface(
        modifier = Modifier.size(56.dp), // Tamaño del avatar
        shape = CircleShape,
        color = ColorFondoTarjetaGlass, // Fondo transparente
        border = BorderStroke(1.dp, ColorBordeCard) // Borde sutil
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = inicial,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ColorTextoSecundario // Letra gris
            )
        }
    }
}

@Composable
fun HeaderDetalleHijo(nombre: String, factorColapso: Float, onBackClick: () -> Unit) {
    // Animamos los valores internos igual que en las otras pantallas
    val alturaHeader by animateDpAsState(targetValue = miLerp(190.dp, 85.dp, factorColapso), label = "altura")
    val radioEsquinas by animateDpAsState(targetValue = miLerp(40.dp, 24.dp, factorColapso), label = "radio")
    val tamañoTexto by animateFloatAsState(targetValue = miLerp(1f, 0.75f, factorColapso), label = "texto")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(alturaHeader)
            .statusBarsPadding()
            .padding(
                horizontal = miLerp(0.dp, 16.dp, factorColapso),
                vertical = miLerp(0.dp, 6.dp, factorColapso)
            ),
        color = ColorFondoTarjetaGlass,
        shape = RoundedCornerShape(
            bottomStart = radioEsquinas,
            bottomEnd = radioEsquinas,
            topStart = miLerp(0.dp, 24.dp, fraction = factorColapso),
            topEnd = miLerp(0.dp, 24.dp, fraction = factorColapso)
        ),
        // Añadimos un borde sutil para que se note dónde termina el header
        border = BorderStroke(0.5.dp, ColorBordeCard),
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {

            // BOTÓN REGRESAR (Sustituye al de Ajustes)
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.align(Alignment.TopStart).padding(top = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Regresar",
                    tint = Color.White // Icono blanco
                )
            }

            Row(
                modifier = Modifier.fillMaxSize().padding(start = 48.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (factorColapso < 0.5f) {
                        Text(
                            "Estadísticas de",
                            style = MaterialTheme.typography.titleSmall,
                            color = ColorTextoSecundario,
                            modifier = Modifier.graphicsLayer { alpha = 1f - factorColapso * 2 }
                        )
                    }
                    Text(
                        text = nombre,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.displaySmall.fontSize * tamañoTexto
                        ),
                        color = Color.White, // Texto blanco
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Avatar con la inicial del hijo
                Box(modifier = Modifier.graphicsLayer {
                    scaleX = miLerp(1f, 0.85f, fraction = factorColapso)
                    scaleY = miLerp(1f, 0.85f, fraction = factorColapso)
                }) {
                    AvatarUsuario(nombre = nombre)
                }
            }
        }
    }
}
// --- Gráfica de Progreso Monocromática (Unificada) ---
@Composable
fun GraficaProgresoCircular(uso: Long, limite: Long) {
    val porcentaje = if (limite > 0) (uso.toFloat() / limite.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
            // Fondo del anillo: Gris intermedio para que sea visible
            CircularProgressIndicator(
                progress = { 1f },
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF353535),
                strokeWidth = 14.dp,
                strokeCap = StrokeCap.Round,
            )
            // Progreso: Blanco Puro
            CircularProgressIndicator(
                progress = { porcentaje },
                modifier = Modifier.fillMaxSize(),
                color = Color.White,
                strokeWidth = 14.dp,
                strokeCap = StrokeCap.Round,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${(porcentaje * 100).toInt()}%",
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(text = "Uso diario", color = ColorTextoSecundario, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun VisualizadorQR(uid: String) {
    val bitmap = remember(uid) { generarBitmapQR(uid) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .size(280.dp)
                .padding(16.dp),
            color = Color.White, // Fondo blanco para que el QR se lea bien
            shape = RoundedCornerShape(16.dp)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Código QR de vinculación",
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

fun generarBitmapQR(datos: String): Bitmap? {
    return try {
        val size = 512 // Tamaño del código QR
        val bits = QRCodeWriter().encode(datos, BarcodeFormat.QR_CODE, size, size)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)

        for (x in 0 until size) {
            for (y in 0 until size) {
                // Si el bit es verdadero, pintamos negro, si no, blanco
                bitmap.setPixel(x, y, if (bits[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bitmap
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

fun vincularHijoLogica(
    codigo: String,
    db: FirebaseFirestore,
    auth: FirebaseAuth,
    context: android.content.Context,
    onExito: () -> Unit
) {
    val padreId = auth.currentUser?.uid ?: return

    // Buscamos al hijo que tenga ese código de 6 dígitos
    db.collection("usuarios")
        .whereEqualTo("codigoVinculacion", codigo.uppercase())
        .get()
        .addOnSuccessListener { docs ->
            if (!docs.isEmpty) {
                val hijoId = docs.documents[0].id

                // 1. Agregamos al hijo a la lista del padre
                db.collection("usuarios").document(padreId)
                    .update("hijosVinculados", FieldValue.arrayUnion(hijoId))

                // 2. Vinculamos al hijo con el padre y borramos el código para que no se reuse
                db.collection("usuarios").document(hijoId)
                    .update(mapOf(
                        "padreVinculado" to padreId,
                        "codigoVinculacion" to null
                    ))
                    .addOnSuccessListener {
                        Toast.makeText(context, "¡Dispositivo vinculado con éxito!", Toast.LENGTH_SHORT).show()
                        onExito()
                    }
            } else {
                Toast.makeText(context, "Código QR o manual no válido", Toast.LENGTH_SHORT).show()
            }
        }
        .addOnFailureListener {
            Toast.makeText(context, "Error al conectar con la base de datos", Toast.LENGTH_SHORT).show()
        }
}

//FUNCIONES LERP SCROLL
fun miLerp(start: Dp, stop: Dp, fraction: Float): Dp {
    return start + (stop - start) * fraction
}

fun miLerp(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}

data class AlertaModel(
    val id: String = "",
    val tipo: String = "",
    val mensaje: String = "",
    val fecha: com.google.firebase.Timestamp? = null,
    val leido: Boolean = false,
    val audioData: String? = null
)

data class GrupoAlertasHijo(
    val nombreHijo: String,
    val alertas: List<AlertaModel>,
    val hijoId: String
)