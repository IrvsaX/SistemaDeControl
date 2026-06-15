package com.alvarado.sistemadecontrol

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.firebase.firestore.FirebaseFirestore
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

data class DatosUbicacion(val nombre: String, val coordenadas: GeoPoint)

@Composable
fun PantallaRastreoHijo() { // Quitamos el idHijo porque ahora cargamos todos
    val db = FirebaseFirestore.getInstance()
    // Lista de todos los hijos con ubicación válida
    var listaHijos by remember { mutableStateOf<List<DatosUbicacion>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }

    // Escuchador en tiempo real para TODOS los usuarios con rol "hijo"
    LaunchedEffect(Unit) {
        db.collection("usuarios")
            .whereEqualTo("rol", "hijo")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("Firestore", "Error: ${e.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val puntosCargados = snapshot.documents.mapNotNull { doc ->
                        val lat = doc.getDouble("latitud")
                        val lon = doc.getDouble("longitud")
                        val nombre = doc.getString("nombre") ?: "Dispositivo"

                        // Solo agregamos si las coordenadas existen y no son 0.0
                        if (lat != null && lon != null && lat != 0.0) {
                            DatosUbicacion(nombre, GeoPoint(lat, lon))
                        } else null
                    }
                    listaHijos = puntosCargados
                    cargando = false
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D))) {
        if (!cargando && listaHijos.isNotEmpty()) {
            val context = LocalContext.current

            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(12.0)
                        // Centramos el mapa en el primer hijo de la lista inicialmente
                        controller.setCenter(listaHijos[0].coordenadas)
                    }
                },
                update = { view ->
                    view.overlays.clear() // Limpiamos para no duplicar marcadores

                    listaHijos.forEach { hijo ->
                        val marker = Marker(view)
                        marker.position = hijo.coordenadas
                        marker.title = hijo.nombre
                        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        view.overlays.add(marker)
                    }
                    view.invalidate() // Refrescar mapa
                },
                modifier = Modifier.fillMaxSize()
            )

            // Tarjeta flotante con el conteo
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 50.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xAA1E1E1E)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Text(
                    text = "Dispositivos activos: ${listaHijos.size}",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (cargando) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = Color(0xFFBB86FC))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Buscando dispositivos...", color = Color.White)
            }
        } else {
            // Si termina de cargar pero la lista está vacía
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay dispositivos con GPS activo", color = Color.Gray)
            }
        }
    }
}