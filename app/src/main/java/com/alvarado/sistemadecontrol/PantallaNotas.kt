package com.alvarado.sistemadecontrol

import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaNotas(
    fechaSeleccionada: String,
    navController: NavHostController,
    onGuardarNota: (String, String) -> Unit
) {
    var titulo by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }

    Scaffold(
        containerColor = Color(0xFF000000), // Negro total para el enfoque
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = fechaSeleccionada,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    TextButton(onClick = {
                        if (titulo.isNotBlank() || contenido.isNotBlank()) {
                            onGuardarNota(titulo, contenido)
                        }
                    }) {
                        Text(
                            text = "GUARDAR",
                            color = Color.White,
                            fontWeight = FontWeight.Black
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(Modifier.height(20.dp))

            // --- CAMPO TÍTULO ---
            BasicTextField(
                value = titulo,
                onValueChange = { titulo = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                cursorBrush = SolidColor(Color.White),
                decorationBox = { innerTextField ->
                    if (titulo.isEmpty()) {
                        Text(
                            text = "Título",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White.copy(alpha = 0.3f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    innerTextField()
                }
            )

            Spacer(Modifier.height(8.dp))

            // Línea divisoria minimalista
            Divider(color = Color.White.copy(alpha = 0.1f), thickness = 1.dp)

            Spacer(Modifier.height(24.dp))

            // --- CAMPO CONTENIDO ---
            BasicTextField(
                value = contenido,
                onValueChange = { contenido = it },
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = Color.White.copy(alpha = 0.8f),
                    lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.2f
                ),
                cursorBrush = SolidColor(Color.White),
                decorationBox = { innerTextField ->
                    if (contenido.isEmpty()) {
                        Text(
                            text = "Empieza a escribir tus notas aquí...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.3f)
                        )
                    }
                    innerTextField()
                }
            )
        }
    }
}


@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun PantallaDetalleNota(
    navController: NavHostController,
    notaId: String,
    fechaRegreso: String
) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var titulo by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }
    var hora by remember { mutableStateOf("") }
    var mostrarDialogoEliminar by remember { mutableStateOf(false) }

    LaunchedEffect(notaId) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("usuarios").document(uid)
                .collection("notas").document(notaId)
                .get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        titulo = doc.getString("titulo") ?: ""
                        contenido = doc.getString("contenido") ?: ""
                        // Si guardaste la fecha en Firebase, úsala aquí
                        hora = doc.getString("fecha") ?: ""
                    }
                }
        }
    }

    Scaffold(
        containerColor = Color(0xFF000000), // Negro total como la imagen
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                }

                Row {
                    IconButton(onClick = { navController.navigate("PantallaEditarNota/$notaId") }) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Color.White.copy(alpha = 0.7f))
                    }
                    IconButton(onClick = { mostrarDialogoEliminar = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Borrar", tint = Color.Red.copy(alpha = 0.7f))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 28.dp) // Más margen lateral para que se vea elegante
                .verticalScroll(rememberScrollState())
        ) {
            // Fecha sutil arriba (como en tu imagen de referencia)
            Text(
                text = hora,
                color = Color.Gray,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Light
            )

            Spacer(Modifier.height(12.dp))

            // Título grande y audaz
            Text(
                text = titulo,
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Spacer(Modifier.height(20.dp))

            // Línea divisoria muy fina (opcional, estilo minimalista)
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f), thickness = 0.5.dp)

            Spacer(Modifier.height(24.dp))

            // El contenido fluye libre (sin tarjeta) para imitar la imagen
            Text(
                text = contenido,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 32.sp, // Mucho espacio entre líneas para lectura fácil
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(100.dp)) // Espacio al final para que no pegue con el borde
        }
    }

    // El AlertDialog se mantiene igual pero puedes cambiar el containerColor a negro
    if (mostrarDialogoEliminar) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoEliminar = false },
            containerColor = Color(0xFF1A1A1A),
            title = { Text("¿Eliminar nota?", color = Color.White) },
            text = { Text("Esta acción no se puede deshacer.", color = Color.Gray) },
            confirmButton = {
                TextButton(onClick = {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        db.collection("usuarios").document(uid)
                            .collection("notas").document(notaId)
                            .delete()
                            .addOnSuccessListener {
                                navController.popBackStack()
                            }
                    }
                }) { Text("Eliminar", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoEliminar = false }) {
                    Text("Cancelar", color = Color.White)
                }
            }
        )
    }
}


@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun PantallaEditarNota(
    navController: NavHostController,
    notaId: String
) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var titulo by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(true) }

    // 1. Cargar los datos actuales de la nota
    LaunchedEffect(notaId) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("usuarios").document(uid)
                .collection("notas").document(notaId)
                .get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        titulo = doc.getString("titulo") ?: ""
                        contenido = doc.getString("contenido") ?: ""
                    }
                    cargando = false
                }
                .addOnFailureListener {
                    cargando = false
                    Toast.makeText(context, "Error al cargar la nota", Toast.LENGTH_SHORT).show()
                }
        }
    }

    Scaffold(
        containerColor = ColorFondoNoche,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.White)
                }
                Text(
                    "Editar Nota",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { padding ->
        if (cargando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(20.dp))

                // Campo de Título
                CampoTextoElegante(
                    valor = titulo,
                    alCambiar = { titulo = it },
                    etiqueta = "Título"
                )

                Spacer(Modifier.height(20.dp))

                // Campo de Contenido (puedes hacerlo más grande)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ColorFondoTarjetaGlass,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ColorBordeCard)
                ) {
                    TextField(
                        value = contenido,
                        onValueChange = { contenido = it },
                        placeholder = { Text("Escribe tu nota aquí...", color = ColorTextoSecundario) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                }

                Spacer(Modifier.height(40.dp))

                // Botón Guardar Cambios
                BotonPrincipalElegante(
                    texto = "GUARDAR CAMBIOS",
                    onClick = {
                        val uid = auth.currentUser?.uid
                        if (uid != null && (titulo.isNotBlank() || contenido.isNotBlank())) {
                            val actualizaciones = mapOf(
                                "titulo" to titulo,
                                "contenido" to contenido,
                                "ultimaEdicion" to com.google.firebase.Timestamp.now()
                            )

                            db.collection("usuarios").document(uid)
                                .collection("notas").document(notaId)
                                .update(actualizaciones)
                                .addOnSuccessListener {
                                    Toast.makeText(context, "Nota actualizada", Toast.LENGTH_SHORT).show()
                                    navController.popBackStack()
                                }
                                .addOnFailureListener {
                                    Toast.makeText(context, "Error al actualizar", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}