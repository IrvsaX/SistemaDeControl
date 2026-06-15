package com.alvarado.sistemadecontrol

import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun PantallaCalendarioNotas(navController: NavHostController) {
    val scrollState = rememberScrollState()
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()

    val hoy = LocalDate.now()
    var fechaSeleccionadaObj by remember { mutableStateOf(hoy) }

    // NUEVO: Controla qué mes y año estamos visualizando en la cuadrícula
    var mesMostrado by remember { mutableStateOf(hoy.withDayOfMonth(1)) }

    val formatterMesAnio = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "ES"))
    val formatterFirebase = DateTimeFormatter.ofPattern("d 'de' MMMM, yyyy", Locale("es", "ES"))

    // El título ahora depende del mes que estamos navegando
    val mesActualTexto = mesMostrado.format(formatterMesAnio).replaceFirstChar { it.uppercase() }
    val fechaParaFiltrar = fechaSeleccionadaObj.format(formatterFirebase)

    var listaNotas by remember { mutableStateOf(listOf<Map<String, Any>>()) }

    var diasConNotas by remember { mutableStateOf(setOf<String>()) }
    var mostrarSelectorAnio by remember { mutableStateOf(false) }

    LaunchedEffect(fechaSeleccionadaObj) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("usuarios").document(uid)
                .collection("notas")
                .whereEqualTo("fecha", fechaParaFiltrar)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null) {
                        listaNotas = snapshot.documents.mapNotNull { doc ->
                            val data = doc.data?.toMutableMap()
                            data?.set("id", doc.id)
                            data
                        }
                    }
                }
        }
    }

    // Este efecto busca todas las notas del usuario para marcar los puntos
    LaunchedEffect(auth.currentUser?.uid) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("usuarios").document(uid)
                .collection("notas")
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null) {
                        val fechas = snapshot.documents.mapNotNull { it.getString("fecha") }.toSet()
                        diasConNotas = fechas
                    }
                }
        }
    }

    Scaffold(
        bottomBar = { BarraNavegacionElegante(navController) },
        containerColor = ColorFondoNoche,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("PantallaNotas/$fechaParaFiltrar") },
                containerColor = Color.White,
                contentColor = Color.Black,
                shape = CircleShape
            ) { Icon(Icons.Default.Add, contentDescription = null) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(Modifier.height(40.dp))

            Text(
                text = "Calendario",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // Selector de Mes y Año con flechas
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clickable { mostrarSelectorAnio = true }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mesActualTexto,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                }

                Row {
                    IconButton(onClick = { mesMostrado = mesMostrado.minusMonths(1) }) {
                        Icon(
                            Icons.Default.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { mesMostrado = mesMostrado.plusMonths(1) }) {
                        Icon(
                            Icons.Default.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // --- CUADRÍCULA DEL MES ---
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ColorFondoTarjetaGlass,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ColorBordeCard)
            ) {
                Column(modifier = Modifier.padding(vertical = 20.dp, horizontal = 8.dp)) {
                    // Días de la semana
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Lu", "Ma", "Mi", "Ju", "Vi", "Sá", "Do").forEach { dia ->
                            Text(
                                text = dia, modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center, color = ColorTextoSecundario,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Generación de días del mes
                    val primerDiaDelMes = mesMostrado.withDayOfMonth(1)
                    val diaSemanaEmpieza = primerDiaDelMes.dayOfWeek.value // 1 (Lu) a 7 (Do)
                    val diasEnMes = mesMostrado.lengthOfMonth()

                    val totalCeldas = diasEnMes + (diaSemanaEmpieza - 1)
                    val filas = (totalCeldas + 6) / 7

                    repeat(filas) { fila ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            repeat(7) { columna ->
                                val celdaActual = fila * 7 + columna
                                val numeroDia = celdaActual - (diaSemanaEmpieza - 1)
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (numeroDia in 1..diasEnMes) {
                                        val fechaIterada = mesMostrado.withDayOfMonth(numeroDia)
                                        val fechaFormateada = fechaIterada.format(formatterFirebase)

                                        DiaCalendario(
                                            fecha = fechaIterada,
                                            esSeleccionado = fechaIterada == fechaSeleccionadaObj,
                                            tieneNotas = diasConNotas.contains(fechaFormateada),
                                            onClick = { fechaSeleccionadaObj = fechaIterada }
                                        )
                                    } else {
                                        // Si el número es inválido (vacío), no hacemos cálculos
                                        Spacer(Modifier.size(38.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // --- SECCIÓN DE NOTAS (IGUAL QUE ANTES) ---
            Spacer(Modifier.height(32.dp))
            Text(
                "Notas del día",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(16.dp))

            if (listaNotas.isEmpty()) {
                Text(
                    "No hay notas para este día.",
                    color = ColorTextoSecundario,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                listaNotas.forEach { nota ->
                    val idNota = nota["id"]?.toString() ?: ""
                    val titulo = nota["titulo"]?.toString() ?: "Sin título"
                    val contenido = nota["contenido"]?.toString() ?: ""
                    val horaNota = nota["hora"]?.toString() ?: "Nota guardada"

                    TarjetaNota(
                        titulo = titulo,
                        descripcion = contenido,
                        hora = horaNota,
                        onClick = {
                            if (idNota.isNotEmpty()) {
                                // CODIFICAMOS la fecha para que los espacios y comas no rompan la URL del NavHost
                                val fechaSegura = Uri.encode(fechaParaFiltrar)
                                navController.navigate("PantallaDetalleNota/$idNota/$fechaSegura")
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

        if (mostrarSelectorAnio) {
            AlertDialog(
                onDismissRequest = { mostrarSelectorAnio = false },
                containerColor = ColorFondoNoche,
                title = { Text("Seleccionar Año", color = Color.White) },
                text = {
                    LazyColumn(modifier = Modifier.height(250.dp)) {
                        items((1950..2060).toList()) { anio ->
                            Text(
                                text = anio.toString(),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mesMostrado = mesMostrado.withYear(anio)
                                        mostrarSelectorAnio = false
                                    }
                                    .padding(16.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        }
    }

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun DiaCalendario(
    fecha: LocalDate,
    esSeleccionado: Boolean,
    tieneNotas: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(38.dp) // Ancho fijo para que la cuadrícula sea perfecta
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (esSeleccionado) Color.White else Color.Transparent,
            modifier = Modifier.size(36.dp) // Un poquito más pequeño para el grid
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = fecha.dayOfMonth.toString(),
                    color = if (esSeleccionado) Color.Black else Color.White,
                    fontWeight = if (esSeleccionado) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp // Reducido un punto para el grid
                )
            }
        }

        // El puntito indicador
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(4.dp)
                .background(
                    color = if (tieneNotas) Color.White else Color.Transparent,
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun TarjetaNota(
    titulo: String,
    hora: String,
    descripcion: String,
    onClick: () -> Unit // Nuevo parámetro para la navegación
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() }, // Hacemos que toda la tarjeta sea clickable
        color = ColorFondoTarjetaGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ColorBordeCard)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween // Para separar la hora de un posible icono
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).background(Color.White, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = hora.uppercase(),
                        color = ColorTextoSecundario,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp
                    )
                }
                // Opcional: Un pequeño icono que indique que se puede entrar
                Icon(
                    Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = ColorTextoSecundario.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = titulo,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = descripcion,
                color = ColorTextoSecundario,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2, // Bajé a 2 para que sea un preview más limpio
                overflow = TextOverflow.Ellipsis // Agrega "..." si el texto es muy largo
            )
        }
    }
}
