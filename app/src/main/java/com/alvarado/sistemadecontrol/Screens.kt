package com.alvarado.sistemadecontrol

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun PantallaLogin(onIrARegistro: () -> Unit, onEntrar: (String) -> Unit) {
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    // CAMBIO: Usamos ColorFondoNoche para el fondo total
    Surface(modifier = Modifier.fillMaxSize(), color = ColorFondoNoche) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            // Títulos en Blanco para resaltar sobre el negro
            Text(
                text = "Bienvenido",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text(
                text = "Inicia sesión para continuar",
                style = MaterialTheme.typography.bodyLarge,
                color = ColorTextoSecundario // Gris suave
            )

            Spacer(Modifier.height(48.dp))

            // Tus componentes elegantes ya deberían adaptarse al fondo oscuro
            CampoTextoElegante(valor = correo, alCambiar = { correo = it }, etiqueta = "Correo electrónico")
            Spacer(Modifier.height(20.dp))
            CampoTextoElegante(valor = clave, alCambiar = { clave = it }, etiqueta = "Contraseña", esPassword = true)

            Spacer(Modifier.height(40.dp))

            BotonPrincipalElegante(
                texto = "Entrar",
                onClick = {
                    if (!isPreview && correo.isNotEmpty() && clave.isNotEmpty()) {
                        auth.signInWithEmailAndPassword(correo.trim(), clave)
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    val uid = auth.currentUser?.uid
                                    uid?.let { id ->
                                        db.collection("usuarios").document(id).get()
                                            .addOnSuccessListener { doc ->
                                                val rol = doc.getString("rol") ?: "padre"
                                                onEntrar(rol)
                                            }
                                    }
                                } else {
                                    Toast.makeText(context, "Credenciales incorrectas", Toast.LENGTH_SHORT).show()
                                }
                            }
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text("¿Nuevo aquí?", color = ColorTextoSecundario)
                Text(
                    text = " Crea una cuenta",
                    color = Color.White, // En blanco para resaltar el enlace
                    modifier = Modifier.clickable { onIrARegistro() },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
@Composable
fun PantallaRegistro(onVolver: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var contra by remember { mutableStateOf("") }
    var esPadre by remember { mutableStateOf(true) }

    var contraVisible by remember { mutableStateOf(false) }
    var confirmarContraVisible by remember { mutableStateOf(false) }
    var confirmarContra by remember { mutableStateOf("") }

    val isPreview = LocalInspectionMode.current
    val scrollState = rememberScrollState()

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var cargando by remember { mutableStateOf(false) }


    Surface(modifier = Modifier.fillMaxSize(), color = ColorFondoNoche) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .verticalScroll(scrollState)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Crear Cuenta",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text(
                text = "Regístrate para comenzar a proteger",
                style = MaterialTheme.typography.bodyLarge,
                color = ColorTextoSecundario
            )

            Spacer(Modifier.height(40.dp))

            CampoTextoElegante(
                valor = nombre,
                alCambiar = { nombre = it },
                etiqueta = "Nombre completo"
            )

            Spacer(Modifier.height(16.dp))

            CampoTextoElegante(
                valor = correo,
                alCambiar = { correo = it },
                etiqueta = "Correo electrónico"
            )

            Spacer(Modifier.height(16.dp))

            // --- CAMPO CONTRASEÑA CON OJITO ---
            CampoTextoElegante(
                valor = contra,
                alCambiar = { contra = it },
                etiqueta = "Contraseña",
                esPassword = !contraVisible,
                iconoFinal = {
                    val imagen =
                        if (contraVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    IconButton(onClick = { contraVisible = !contraVisible }) {
                        Icon(
                            imageVector = imagen,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            // --- CAMPO CONFIRMAR CONTRASEÑA CON OJITO ---
            CampoTextoElegante(
                valor = confirmarContra,
                alCambiar = { confirmarContra = it },
                etiqueta = "Confirmar contraseña",
                esPassword = !confirmarContraVisible,
                iconoFinal = {
                    val imagen =
                        if (confirmarContraVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    IconButton(onClick = { confirmarContraVisible = !confirmarContraVisible }) {
                        Icon(
                            imageVector = imagen,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
            )

            Spacer(Modifier.height(24.dp))

            // --- SELECTOR DE ROL ---
            Text(
                "¿Quién usará esta cuenta?",
                color = ColorTextoSecundario,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ColorFondoTarjetaGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ColorBordeCard)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        "Hijo",
                        color = if (!esPadre) Color.White else ColorTextoSecundario,
                        fontWeight = if (!esPadre) FontWeight.Bold else FontWeight.Normal
                    )
                    Switch(
                        checked = esPadre,
                        onCheckedChange = { esPadre = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ColorTextoSecundario,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = ColorTextoSecundario.copy(alpha = 0.3f)
                        )
                    )
                    Text(
                        "Padre",
                        color = if (esPadre) Color.White else ColorTextoSecundario,
                        fontWeight = if (esPadre) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            Spacer(Modifier.height(40.dp))

            BotonPrincipalElegante(
                texto = if (cargando) "REGISTRANDO..." else "REGISTRARME",
                onClick = {
                    // 1. Validaciones mejoradas
                    if (nombre.isEmpty() || correo.isEmpty() || contra.isEmpty() || confirmarContra.isEmpty()) {
                        Toast.makeText(
                            context,
                            "Por favor, llena todos los campos",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (contra != confirmarContra) {
                        Toast.makeText(context, "Las contraseñas no coinciden", Toast.LENGTH_LONG)
                            .show()
                    } else if (contra.length < 6) {
                        Toast.makeText(context, "Mínimo 6 caracteres", Toast.LENGTH_LONG).show()
                    } else {
                        cargando = true
                        auth.createUserWithEmailAndPassword(correo, contra)
                            .addOnCompleteListener { tarea ->
                                if (tarea.isSuccessful) {
                                    val uid = auth.currentUser?.uid
                                    val datosUsuario = hashMapOf(
                                        "nombre" to nombre,
                                        "correo" to correo,
                                        "rol" to if (esPadre) "padre" else "hijo",
                                        "uid" to uid,
                                        "fechaRegistro" to System.currentTimeMillis()
                                    )

                                    if (uid != null) {
                                        db.collection("usuarios").document(uid)
                                            .set(datosUsuario)
                                            .addOnSuccessListener {
                                                cargando = false
                                                Toast.makeText(
                                                    context,
                                                    "¡Cuenta creada con éxito!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                onVolver()
                                            }
                                            .addOnFailureListener { e ->
                                                cargando = false
                                                Toast.makeText(
                                                    context,
                                                    "Error al guardar perfil: ${e.message}",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                    }
                                } else {
                                    cargando = false
                                    val msgError =
                                        tarea.exception?.localizedMessage ?: "Error al registrar"
                                    Toast.makeText(context, msgError, Toast.LENGTH_LONG).show()
                                }
                            }
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) {
                Text("¿Ya tienes cuenta? Inicia sesión", color = Color.White)
            }
        }
    }
}

@Composable
fun PantallaDeCargaRol(navController: NavHostController) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()

    LaunchedEffect(Unit) {
        val usuarioActual = auth.currentUser
        if (usuarioActual != null) {
            db.collection("usuarios").document(usuarioActual.uid).get()
                .addOnSuccessListener { doc ->
                    val rol = doc.getString("rol") ?: "padre"
                    val destino = if (rol == "padre") "dashboard_padre" else "dashboard_hijo"

                    navController.navigate(destino) {
                        // Ahora Android usará su propia función popUpTo correctamente
                        popUpTo("carga") {
                            inclusive = true
                        }
                    }
                }
                .addOnFailureListener {
                    navController.navigate("login") {
                        popUpTo("carga") { inclusive = true }
                    }
                }
        } else {
            navController.navigate("login") {
                popUpTo("carga") { inclusive = true }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorFondoNoche),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = ColorAcentoPrincipal)
            Spacer(Modifier.height(16.dp))
            Text("Verificando cuenta...", color = ColorTextoSecundario)
        }
    }
}

@Composable
fun PantallaAjustes(navController: NavHostController, onCerrarSesion: () -> Unit) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()

    // Estados para rol y diálogos
    var rolReal by remember { mutableStateOf("hijo") }
    var mostrarDialogoVincular by remember { mutableStateOf(false) }

    // Obtenemos el rol real directamente de Firestore para evitar errores de navegación
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("usuarios").document(uid).get().addOnSuccessListener { doc ->
                rolReal = doc.getString("rol")?.lowercase() ?: "hijo"
            }
        }
    }

    // Configuración del Escáner QR
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ScanContract(),
        onResult = { result ->
            if (result.contents != null) {
                vincularHijoLogica(
                    codigo = result.contents,
                    db = db,
                    auth = auth,
                    context = context,
                    onExito = { mostrarDialogoVincular = false }
                )
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorFondoNoche)
            .statusBarsPadding()
            .padding(24.dp)
    ) {
        // Botón Atrás
        IconButton(onClick = { navController.popBackStack() }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White)
        }

        Text(
            text = "Configuración",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        // --- SECCIÓN SOLO PARA PADRE (ADMINISTRACIÓN) ---
        if (rolReal == "padre") {
            Text(
                "Administración",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            TarjetaOpcionAjuste(
                titulo = "Vincular nuevo hijo",
                subtitulo = "Usa un código manual o QR",
                icono = Icons.Default.Add,
                onClick = { mostrarDialogoVincular = true }
            )

            Spacer(Modifier.height(24.dp))
        }

        // --- SECCIÓN GENERAL (CUENTA) ---
        Text(
            "Cuenta",
            color = Color.White.copy(alpha = 0.5f),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        TarjetaOpcionAjuste(
            titulo = "Cerrar Sesión",
            subtitulo = "Salir de la cuenta actual",
            icono = Icons.Default.ExitToApp,
            colorIcono = Color(0xFFFF5252), // Rojo para destacar
            onClick = onCerrarSesion
        )
    }

    // Diálogo de Vinculación (Protegido por rolReal)
    if (mostrarDialogoVincular && rolReal == "padre") {
        DialogoVincularHijo(
            onDescartar = { mostrarDialogoVincular = false },
            onExito = { mostrarDialogoVincular = false },
            onEscanearQR = {
                val options = ScanOptions().apply {
                    setPrompt("Apunta al QR del hijo")
                    setBeepEnabled(true)
                    setOrientationLocked(false)
                }
                scanLauncher.launch(options)
            }
        )
    }
}
@Composable
fun TarjetaOpcionAjuste(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    colorIcono: Color = ColorAcentoPrincipal, // Color por defecto
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)) // Asegura que el click respete la forma
            .clickable { onClick() },
        color = ColorFondoTarjetaGlass, // <--- Aquí usamos tu gris transparente
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp // Evita que Android le cambie el color por elevación
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Círculo de fondo suave para el icono
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colorIcono.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icono,
                    contentDescription = null,
                    tint = colorIcono,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(16.dp))

            Column {
                Text(
                    titulo,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    subtitulo,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun PantallaDetalleHijo(navController: NavHostController, hijoId: String, nombre: String) {
    val scrollState = rememberScrollState()
    val factorColapso = (scrollState.value / 300f).coerceIn(0f, 1f)
    val db = FirebaseFirestore.getInstance()

    // --- 1. ESTADOS ---
    var usoSegundos by remember { mutableLongStateOf(0L) }
    var limiteSegundos by remember { mutableLongStateOf(0L) }
    var monitoreoActivo by remember { mutableStateOf(true) }
    var mostrarDialogo by remember { mutableStateOf(false) }
    var nuevoLimiteTexto by remember { mutableStateOf("") }
    var mostrarDialogoEstudio by remember { mutableStateOf(false) }
    var tiempoEstudioSegundos by remember { mutableLongStateOf(0L) }
    var historicoSemanal by remember { mutableStateOf(mapOf<String, Long>()) }
    var bloqueoAppsActivo by remember { mutableStateOf(false) }

    // --- 2. FIREBASE ---
    LaunchedEffect(hijoId) {
        db.collection("usuarios").document(hijoId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    usoSegundos = snapshot.getLong("tiempoUsoDiario") ?: 0L
                    limiteSegundos = snapshot.getLong("tiempoRestante") ?: 0L
                    tiempoEstudioSegundos = snapshot.getLong("limiteEstudio") ?: 1500L
                    monitoreoActivo = snapshot.getBoolean("monitoreoActivo") ?: true
                    bloqueoAppsActivo = snapshot.getBoolean("bloqueoAppsActivo") ?: false // <-- NUEVA LECTURA
                    historicoSemanal = snapshot.get("historicoSemanal") as? Map<String, Long> ?: emptyMap()
                }
            }
    }

    Scaffold(containerColor = ColorFondoNoche) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {

            HeaderDetalleHijo(nombre = nombre, factorColapso = factorColapso) {
                navController.popBackStack()
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(Modifier.height(210.dp))

                Text(
                    "Progreso del Límite",
                    color = ColorTextoSecundario,
                    style = MaterialTheme.typography.labelMedium
                )

                GraficaSemanal(historico = historicoSemanal)

                Spacer(Modifier.height(24.dp))

                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GraficaProgresoCircular(
                        uso = usoSegundos,
                        limite = if (limiteSegundos > 0) limiteSegundos else 1L
                    )
                }

                Spacer(Modifier.height(24.dp))

                // --- 1. TARJETA DE PROTECCIÓN (EL CONTROL MAESTRO) ---
                Surface(
                    color = ColorFondoTarjetaGlass,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ColorBordeCard),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (monitoreoActivo) Color.White.copy(alpha = 0.1f) else Color(
                                0xFFFF5252
                            ).copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (monitoreoActivo) Icons.Default.Check else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = if (monitoreoActivo) Color.White else Color(0xFFFF5252),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Protección Activa",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (monitoreoActivo) "Límite aplicado" else "Modo libre",
                                color = ColorTextoSecundario,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Switch(
                            checked = monitoreoActivo,
                            onCheckedChange = {
                                db.collection("usuarios").document(hijoId)
                                    .update("monitoreoActivo", it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ColorTextoSecundario,
                                uncheckedThumbColor = Color(0xFFFF5252),
                                uncheckedTrackColor = Color(0xFFFF5252).copy(alpha = 0.3f)
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // --- 2. SESIÓN DE ESTUDIO ---
                TarjetaDispositivo(
                    titulo = "Sesión de Estudio",
                    subtitulo = "${formatearTiempo(tiempoEstudioSegundos)} restantes",
                    estaActivo = monitoreoActivo && tiempoEstudioSegundos > 0,
                    onClick = { mostrarDialogoEstudio = true }
                )

                Spacer(Modifier.height(8.dp))

                // --- 3. AJUSTAR LÍMITE ---
                TarjetaDispositivo(
                    titulo = "Límite de Pantalla",
                    subtitulo = "${formatearTiempo(limiteSegundos)} permitidos",
                    estaActivo = monitoreoActivo,
                    onClick = {
                        nuevoLimiteTexto = (limiteSegundos / 60).toString()
                        mostrarDialogo = true
                    }
                )

                Spacer(Modifier.height(8.dp))

                // --- 4A. EL SWITCH MAESTRO DE APPS (Copia fiel de la Tarjeta 1) ---
                Surface(
                    color = ColorFondoTarjetaGlass,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ColorBordeCard),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (monitoreoActivo && bloqueoAppsActivo) Color.White.copy(alpha = 0.1f) else Color(
                                0xFFFF5252
                            ).copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (monitoreoActivo && bloqueoAppsActivo) Icons.Default.Check else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = if (monitoreoActivo && bloqueoAppsActivo) Color.White else Color(
                                        0xFFFF5252
                                    ),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Filtro de Aplicaciones",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (!monitoreoActivo) "Monitoreo maestro apagado"
                                else if (bloqueoAppsActivo) "Bloqueo por aplicación encendido"
                                else "Bloqueo por aplicación apagado",
                                color = ColorTextoSecundario,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Switch(
                            checked = bloqueoAppsActivo,
                            onCheckedChange = { nuevoEstado ->
                                db.collection("usuarios").document(hijoId)
                                    .update("bloqueoAppsActivo", nuevoEstado)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ColorTextoSecundario,
                                uncheckedThumbColor = Color(0xFFFF5252),
                                uncheckedTrackColor = Color(0xFFFF5252).copy(alpha = 0.3f)
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // --- 4B. NUEVA TARJETA INDEPENDIENTE PARA CONFIGURAR APLICACIONES (SIEMPRE VISIBLE) ---
                TarjetaDispositivo(
                    titulo = "Configurar Permitidas",
                    subtitulo = "Seleccionar aplicaciones del dispositivo",
                    estaActivo = monitoreoActivo, // Se habilita si el monitoreo maestro está activo
                    onClick = {
                        navController.navigate("selector_apps/$hijoId")
                    }
                )

                Spacer(Modifier.height(120.dp))
            }
        }
    }

    // --- NUEVO DIALOGO PARA LÍMITE DE PANTALLA ---
    if (mostrarDialogo) {
        DialogoSelectorTiempo(
            titulo = "Ajustar Límite Diario",
            tiempoActualSegundos = limiteSegundos,
            onDismiss = { mostrarDialogo = false },
            onConfirmar = { nuevosSegundos ->
                db.collection("usuarios").document(hijoId)
                    .update("tiempoRestante", nuevosSegundos)
                mostrarDialogo = false
            }
        )
    }

    // --- NUEVO DIALOGO PARA SESIÓN DE ESTUDIO ---
    if (mostrarDialogoEstudio) {
        DialogoSelectorTiempo(
            titulo = "Tiempo de Estudio",
            tiempoActualSegundos = tiempoEstudioSegundos,
            onDismiss = { mostrarDialogoEstudio = false },
            onConfirmar = { nuevosSegundos ->
                db.collection("usuarios").document(hijoId).update(
                    "limiteEstudio", nuevosSegundos,
                    "monitoreoActivo", true,
                    "estaBloqueado", true
                )
                mostrarDialogoEstudio = false
            }
        )
    }
}

fun formatearTiempo(segundos: Long): String {
    val h = segundos / 3600
    val m = (segundos % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m} min"
}

fun formatearTiempoDetallado(segundos: Long): String {
    val h = segundos / 3600
    val m = (segundos % 3600) / 60
    val s = segundos % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoSelectorTiempo(
    titulo: String,
    tiempoActualSegundos: Long, // Usamos segundos para ser consistentes con tu DB
    onDismiss: () -> Unit,
    onConfirmar: (Long) -> Unit
) {
    // Calculamos horas y minutos iniciales.
    // El % 24 es VITAL para que si hay 133 horas, el reloj no explote y marque 13h (o lo que reste)
    val horasCalculadas = ((tiempoActualSegundos / 3600) % 24).toInt()
    val minutosCalculados = ((tiempoActualSegundos % 3600) / 60).toInt().coerceIn(0, 59)

    // CORRECCIÓN: Usamos las variables que acabamos de calcular arriba
    val state = rememberTimePickerState(
        initialHour = horasCalculadas,
        initialMinute = minutosCalculados,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1A1A),
        confirmButton = {
            TextButton(onClick = {
                // Convertimos lo seleccionado a segundos para Firebase
                val totalSegundos = (state.hour * 3600L) + (state.minute * 60L)
                onConfirmar(totalSegundos)
            }) {
                Text("ACEPTAR", color = Color(0xFF039BE5), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color.Gray)
            }
        },
        title = {
            Text(titulo, color = Color.White, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Color(0xFF2C2C2C),
                        selectorColor = Color(0xFF039BE5),
                        containerColor = Color(0xFF1A1A1A),
                        timeSelectorSelectedContainerColor = Color(0xFF039BE5).copy(alpha = 0.2f),
                        timeSelectorSelectedContentColor = Color(0xFF039BE5),
                        timeSelectorUnselectedContainerColor = Color(0xFF2C2C2C),
                        timeSelectorUnselectedContentColor = Color.White
                    )
                )
            }
        }
    )
}

@Composable
fun GraficaSemanal(historico: Map<String, Long>) {
    val diasOrdenados = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")

    // 1. Buscamos el máximo pero le sumamos un margen (20%) para que la barra más alta
    // no choque con el título de la gráfica.
    val maxUsoReal = historico.values.maxOrNull() ?: 0L
    val maxEscala = (maxUsoReal * 1.2f).coerceAtLeast(3600f)

    Surface(
        color = ColorFondoTarjetaGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ColorBordeCard),
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Actividad de la Semana", color = Color.White, fontWeight = FontWeight.Bold)

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp), // Altura fija del contenedor
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                diasOrdenados.forEach { dia ->
                    val segundosUso = historico[dia] ?: 0L
                    // 2. La fracción ahora es sobre la escala con margen.
                    // CoerceIn evita que la barra desaparezca (min 0.05) o explote (max 0.85)
                    val fraccionAltura = (segundosUso.toFloat() / maxEscala).coerceIn(0.05f, 0.85f)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight() // Esto es clave para que el Alignment.Bottom del Row funcione
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f), // Espacio flexible arriba de la barra
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .fillMaxHeight(fraccionAltura) // Altura proporcional controlada
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(Color(0xFFBB86FC), Color(0xFF039BE5))
                                        ),
                                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                                    )
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = dia,
                            color = ColorTextoSecundario,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun PantallaBloqueoHijo(db: FirebaseFirestore, userId: String) {
    val context = LocalContext.current
    val activity = context as? Activity

    // Estado para deshabilitar el botón tras el primer click (evita spam)
    var solicitudEnviada by remember { mutableStateOf(false) }

    // --- LÓGICA DE BLOQUEO DE SISTEMA ---
    SideEffect {
        activity?.window?.let { window ->
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val decorView = window.decorView
            val windowInsetsController = WindowCompat.getInsetsController(window, decorView)
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            try { activity.startLockTask() } catch (e: Exception) { }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(100.dp)
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "TIEMPO AGOTADO",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.sp),
                color = Color.White,
                fontWeight = FontWeight.Black
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Tu dispositivo está restringido por el horario de estudio.",
                textAlign = TextAlign.Center,
                color = Color.Gray,
                modifier = Modifier.padding(horizontal = 40.dp)
            )

            Spacer(Modifier.height(50.dp))

            // --- BOTÓN DE SOLICITUD DE TIEMPO ---
            Surface(
                onClick = {
                    if (!solicitudEnviada) {
                        val solicitud = hashMapOf(
                            "tipo" to "SOLICITUD_DESBLOQUEO",
                            "mensaje" to "Tu hijo solicita 15 minutos extra.",
                            "fecha" to FieldValue.serverTimestamp(),
                            "leido" to false
                        )

                        db.collection("usuarios").document(userId)
                            .collection("alertas").add(solicitud)
                            .addOnSuccessListener {
                                solicitudEnviada = true
                                Toast.makeText(context, "Solicitud enviada al padre", Toast.LENGTH_SHORT).show()
                            }
                    }
                },
                enabled = !solicitudEnviada,
                color = if (solicitudEnviada) Color.DarkGray.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(50.dp),
                border = BorderStroke(1.dp, if (solicitudEnviada) Color.Transparent else Color.White.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (solicitudEnviada) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (solicitudEnviada) Color(0xFF4CAF50) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (solicitudEnviada) "SOLICITUD ENVIADA" else "SOLICITAR TIEMPO EXTRA",
                        color = if (solicitudEnviada) Color.Gray else Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun PantallaRastreoHijo(navController: NavController, hijoId: String, nombreHijo: String) {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var latitud by remember { mutableDoubleStateOf(0.0) }
    var longitud by remember { mutableDoubleStateOf(0.0) }
    var cargando by remember { mutableStateOf(true) }

    // Escuchar Firebase
    LaunchedEffect(hijoId) {
        db.collection("usuarios").document(hijoId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    latitud = snapshot.getDouble("latitud") ?: 0.0
                    longitud = snapshot.getDouble("longitud") ?: 0.0
                    cargando = false
                }
            }
    }

    val direccionCompleta = obtenerDireccion(context, latitud, longitud)

    Scaffold(
        containerColor = Color(0xFF0D0D0D), // El negro profundo de tu Dashboard
        topBar = {
            // Un mini header elegante
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier.background(Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    "Ubicación en Tiempo Real",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    ) { paddingInterno ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingInterno)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // --- 1. AVATAR Y ESTADO ---
                Box(contentAlignment = Alignment.BottomEnd) {
                    AvatarUsuario(nombre = nombreHijo) // Reutilizamos tu componente de Avatar
                    // Circulito de "Vivo/Online"
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(Color(0xFF4CAF50), CircleShape)
                            .border(2.dp, Color.Black, CircleShape)
                    )
                }

                Text(
                    text = nombreHijo,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    modifier = Modifier.padding(top = 16.dp)
                )

                Text(
                    text = if(cargando) "Sincronizando satélites..." else "Señal GPS activa",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(40.dp))

                // --- 2. TARJETA ESTILO GLASS (DIRECCIÓN) ---
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White.copy(alpha = 0.05f), // Efecto cristal
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "Dirección Actual",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.Gray
                            )
                            Text(
                                text = if(latitud == 0.0) "Buscando..." else direccionCompleta,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- 3. TARJETA DE COORDENADAS ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CardCoordenada("Latitud", latitud.toString().take(10), Modifier.weight(1f))
                    CardCoordenada("Longitud", longitud.toString().take(10), Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.weight(1f))

                // --- 4. BOTÓN DE ACCIÓN MAESTRO ---
                Button(
                    onClick = {
                        if (latitud != 0.0) {
                            val uri = Uri.parse("google.navigation:q=$latitud,$longitud")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            intent.setPackage("com.google.android.apps.maps")
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(65.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("RASTREAR EN GOOGLE MAPS", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
fun CardCoordenada(label: String, valor: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.03f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            Text(valor, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

fun obtenerDireccion(context: Context, lat: Double, lon: Double): String {
    return try {
        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
        val direcciones = geocoder.getFromLocation(lat, lon, 1)
        if (direcciones?.isNotEmpty() == true) {
            direcciones[0].getAddressLine(0) // Devuelve Calle, Número, Ciudad
        } else {
            "Dirección no encontrada"
        }
    } catch (e: Exception) {
        "Cargando ubicación..."
    }
}