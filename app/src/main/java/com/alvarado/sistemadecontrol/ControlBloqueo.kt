package com.alvarado.sistemadecontrol

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.*

object ControlBloqueo {

    var estaBloqueadoActivo: Boolean = false

    private var fusedLocationClient: FusedLocationProviderClient? = null

    // --- NUEVO: VARIABLES PARA EL GUARDIÁN DE APLICACIONES ---
    val listaPaquetesBloqueados = mutableListOf<String>()
    private var jobVigilante: Job? = null
    // Creamos un entorno seguro para que el bucle corra de fondo sin congelar la pantalla
    private val scopeGuardian = CoroutineScope(Dispatchers.Default + Job())

    fun inicializarGPS(context: Context) {
        if (fusedLocationClient == null) {
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        }
    }

    /**
     * ESCUCHA EN TIEMPO REAL LAS APPS DESACTIVADAS
     */
    fun iniciarEscuchaAppsBloqueadas(db: FirebaseFirestore, idHijo: String, context: Context) {
        db.collection("usuarios").document(idHijo)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("GUARDIAN", "Error en listener: ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    // 🚨 CORRECCIÓNaquí: Usamos "monitoreoActivo" que sí existe en tu Firebase
                    val monitoreoActivo = snapshot.getBoolean("monitoreoActivo") ?: false
                    Log.d("GUARDIAN", "Estado de Monitoreo Activo en Firebase: $monitoreoActivo")

                    // Obtenemos qué app está actualmente abierta en la pantalla
                    val appEnPantalla = obtenerAppEnPrimerPlano(context)

                    // Si la app prohibida está abierta, no permitas evasiones
                    val hijoIntentandoEvadir = listaPaquetesBloqueados.contains(appEnPantalla) || appEnPantalla == "com.example.sistemadecontrol"

                    // 🚨 Si el monitoreo general está apagado, pausamos el guardián
                    if (!monitoreoActivo) {
                        if (hijoIntentandoEvadir) {
                            Log.w("GUARDIAN", "Monitoreo apagado pero el usuario sigue en app restringida. Manteniendo firme.")
                            if (appEnPantalla != "com.example.sistemadecontrol") {
                                lanzarPantallaBloqueo(context)
                            }
                            return@addSnapshotListener
                        } else {
                            listaPaquetesBloqueados.clear()
                            jobVigilante?.cancel()
                            Log.d("GUARDIAN", "Monitoreo desactivado legítimamente. Guardián en pausa.")
                            return@addSnapshotListener
                        }
                    }

                    // 3. Procesamos el arreglo "appsPermitidas" de tu captura de Firestore
                    val apps = snapshot.get("appsPermitidas") as? List<Map<String, Any>> ?: emptyList()

                    val nuevaListaNegra = mutableListOf<String>()
                    for (app in apps) {
                        val permitida = app["permitida"] as? Boolean ?: true
                        val packageName = app["packageName"] as? String ?: ""

                        // Si permitida es false, el papá la bloqueó -> Va a la lista negra
                        if (!permitida && packageName.isNotEmpty()) {
                            nuevaListaNegra.add(packageName)
                        }
                    }

                    // Si la lista se vacía por error en pleno bloqueo, la ignoramos para evitar fugas
                    if (nuevaListaNegra.isEmpty() && hijoIntentandoEvadir) {
                        Log.w("GUARDIAN", "Se recibió lista vacía en pleno bloqueo. Ignorando actualización.")
                        return@addSnapshotListener
                    }

                    // Actualizamos la lista en memoria
                    listaPaquetesBloqueados.clear()
                    listaPaquetesBloqueados.addAll(nuevaListaNegra)
                    Log.d("GUARDIAN", "Lista negra actualizada con éxito: $listaPaquetesBloqueados")

                    // Arrancamos el bucle vigilante de fondo
                    arrancarBucleVigilante(context.applicationContext)
                }
            }
    }
    /**
     * EL BUCLE DE VIGILANCIA EN SEGUNDO PLANO
     */
    private fun arrancarBucleVigilante(context: Context) {
        // Si ya está activo, no creamos duplicados
        if (jobVigilante != null && jobVigilante!!.isActive) return

        jobVigilante = scopeGuardian.launch {
            while (isActive) {
                delay(1000L) // 1 segundo de respiro

                // Si la lista está vacía, no tiene caso gastar recursos comparando
                if (listaPaquetesBloqueados.isEmpty()) continue

                val appEnPantalla = obtenerAppEnPrimerPlano(context)

                if (listaPaquetesBloqueados.contains(appEnPantalla)) {
                    Log.w("GUARDIAN", "¡Intento de evasión detectado! Bloqueando: $appEnPantalla")

                    // Lanzamos la pantalla de bloqueo con Flags reforzadas para ganarle al sistema
                    val intentBloqueo = Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP) // Evita que se cicle infinitamente si ya está abierta
                        putExtra("ACCION", "BLOQUEAR_POR_APP")
                    }
                    context.startActivity(intentBloqueo)
                }
            }
        }
    }

    /**
     * REFORZADO: Pregunta al sistema qué paquete exacto está en pantalla.
     */
    private fun obtenerAppEnPrimerPlano(context: Context): String {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val horaActual = System.currentTimeMillis()

        // Buscamos las estadísticas del último componente del día de forma más amplia
        val listaStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, horaActual - (1000 * 60), horaActual)

        if (!listaStats.isNullOrEmpty()) {
            // Buscamos cuál es la app que registra el tiempo de uso más reciente y activo
            val statMasReciente = listaStats.maxByOrNull { it.lastTimeUsed }
            val appDetectada = statMasReciente?.packageName ?: ""

            // AGREGAMOS ESTE LOG PARA VER QUÉ APP ESTÁ VIENDO EL GUARDIÁN EN CADA SEGUNDO
            Log.d("GUARDIAN_BUCLE", "App detectada en pantalla: $appDetectada")

            return appDetectada
        }

        Log.w("GUARDIAN_BUCLE", "No se detectaron apps (¿Falta permiso de acceso a uso?)")
        return ""
    }

    /**
     * Obtiene la última coordenada conocida y la sube a Firestore.
     */
    fun enviarUbicacionAFirebase(db: FirebaseFirestore, idHijo: String) {
        try {
            fusedLocationClient?.lastLocation?.addOnSuccessListener { location ->
                if (location != null) {
                    val latitud = location.latitude
                    val longitud = location.longitude

                    val datosUbicacion = mapOf(
                        "latitud" to latitud,
                        "longitud" to longitud,
                        "ultimaActualizacion" to System.currentTimeMillis()
                    )

                    // Cambié "hijos" por "usuarios" para que coincida con tu base de datos principal
                    db.collection("usuarios").document(idHijo)
                        .update(datosUbicacion)
                        .addOnSuccessListener {
                            Log.d("GPS", "Ubicación enviada con éxito: $latitud, $longitud")
                        }
                        .addOnFailureListener { e ->
                            Log.e("GPS", "Error al actualizar Firestore: ${e.message}")
                        }
                }
            }
        } catch (e: SecurityException) {
            Log.e("GPS", "Error de permisos: ${e.message}")
        } catch (e: Exception) {
            Log.e("GPS", "Error desconocido: ${e.message}")
        }
    }

    private fun lanzarPantallaBloqueo(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("ACCION", "BLOQUEAR_POR_APP")
        }
        try {
            context.startActivity(intent)
            Log.d("GUARDIAN", "Intent de bloqueo enviado a MainActivity")
        } catch (e: Exception) {
            Log.e("GUARDIAN", "Error al lanzar la actividad: ${e.message}")
        }
    }
}