package com.alvarado.sistemadecontrol

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaSelectorApps(idHijo: String, onVolver: () -> Unit) {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }

    // Aquí guardaremos la lista de aplicaciones que descargamos de Firebase
    var listaApps by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }

    // 1. ESCUCHAR LAS APPS DEL HIJO EN TIEMPO REAL
    LaunchedEffect(idHijo) {
        db.collection("usuarios").document(idHijo)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    cargando = false
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    // Descargamos el mapa de aplicaciones
                    val apps = snapshot.get("appsPermitidas") as? List<Map<String, Any>> ?: emptyList()
                    // Las ordenamos alfabéticamente por nombre para que se vea estético
                    listaApps = apps.sortedBy { it["nombre"].toString().lowercase() }
                }
                cargando = false
            }
    }

    Scaffold(
        containerColor = Color(0xFF0F0C10), // Corregido el color sin letras raras
        topBar = {
            TopAppBar(
                title = { Text("Aplicaciones Permitidas", color = Color.White, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingInterno ->
        if (cargando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White) // Tu ColorAcentoPrincipal
            }
        } else if (listaApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingInterno), contentAlignment = Alignment.Center) {
                Text("El teléfono del hijo aún no ha sincronizado sus aplicaciones.", color = Color.Gray)
            }
        } else {
            // 2. LISTA EN LAZYCOLUMN (Estilo elegante)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingInterno)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(listaApps) { index, app ->
                    val nombreApp = app["nombre"] as? String ?: "Aplicación"
                    val packageName = app["packageName"] as? String ?: ""
                    val permitida = app["permitida"] as? Boolean ?: true

                    // Tarjeta estilo Glass/Minimalista para cada App
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF1A1A24), // Tu ColorFondoTarjetaGlass o similar
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF2C2C35)) // Tu ColorBordeCard
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = nombreApp, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                Text(text = packageName, color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            }

                            // INTERRUPTOR (SWITCH)
                            Switch(
                                checked = permitida,
                                onCheckedChange = { nuevoEstado ->
                                    // 3. LOGICA AL MOVER EL SWITCH
                                    // Clonamos la lista actual para modificar el elemento correcto
                                    val listaModificada = listaApps.toMutableList()

                                    // Buscamos la app en la lista original desordenada de Firebase para actualizarla
                                    val appActualizada = hashMapOf(
                                        "nombre" to nombreApp,
                                        "packageName" to packageName,
                                        "permitida" to nuevoEstado
                                    )

                                    // Buscamos el índice real en la lista mutable y lo reemplazamos
                                    val indiceReal = listaModificada.indexOfFirst { it["packageName"] == packageName }
                                    if (indiceReal != -1) {
                                        listaModificada[indiceReal] = appActualizada
                                    }

                                    // Guardamos la lista completa modificada de vuelta en Firebase
                                    db.collection("usuarios").document(idHijo)
                                        .update("appsPermitidas", listaModificada)
                                        .addOnFailureListener {
                                            Toast.makeText(context, "Error al actualizar permiso", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color.Gray, // Tu color de acento o secundario
                                    uncheckedThumbColor = Color.DarkGray,
                                    uncheckedTrackColor = Color(0xFF2C2C35)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}