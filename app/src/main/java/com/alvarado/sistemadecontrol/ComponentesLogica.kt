package com.alvarado.sistemadecontrol

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.provider.Settings

object VinculacionManager {
    fun generarCodigo(): String {
        val caracteres = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6).map { caracteres.random() }.joinToString("")
    }
}

class MonitorPantallaReceiver(
    private val onScreenOn: () -> Unit,
    private val onScreenOff: () -> Unit
) : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SCREEN_ON -> onScreenOn()
            Intent.ACTION_SCREEN_OFF -> onScreenOff()
        }
    }
}

class ServicioMonitoreoUso : Service() {
    private var windowManager: WindowManager? = null

    private var viewBloqueo: View? = null

    private var viewEscudoBarra: View? = null
    private var tiempoInicio: Long = 0
    private var monitorReceiver: MonitorPantallaReceiver? = null
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val handlerCheck = Handler(Looper.getMainLooper())
    private val runnableCheck = object : Runnable {
        override fun run() {
            val tiempoActual = System.currentTimeMillis()
            val diferencial = (tiempoActual - tiempoInicio) / 1000

            if (diferencial >= 20) {
                actualizarTiempoActivo(diferencial)
                tiempoInicio = tiempoActual
            }

            revisarLimiteEnTiempoReal()
            handlerCheck.postDelayed(this, 15000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        crearCanalNotificacion()

        val notificacion = NotificationCompat.Builder(this, "monitor_canal")
            .setContentTitle("Protección Activa")
            .setContentText("Monitoreando tiempo de uso...")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build()

        startForeground(1, notificacion)
        tiempoInicio = System.currentTimeMillis()
        handlerCheck.post(runnableCheck)

        monitorReceiver = MonitorPantallaReceiver(
            onScreenOn = { tiempoInicio = System.currentTimeMillis() },
            onScreenOff = { guardarTiempoEnFirebase() }
        )

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(monitorReceiver, filter)

        // INYECTAMOS EL GUARDIÁN DE APPS AQUÍ DE FORMA SEGURA

        val userId = auth.currentUser?.uid
        if (userId != null) {
            Log.d("Vigilante", "Encendiendo el motor de ControlBloqueo para el usuario: $userId")
            ControlBloqueo.iniciarEscuchaAppsBloqueadas(db, userId, applicationContext)
        } else {
            Log.e("Vigilante", "No se pudo arrancar ControlBloqueo porque el UserId es nulo.")
        }
    }

    //overlay bloquueo

    // --- NUEVAS FUNCIONES DE CAPA DE BLOQUEO (OVERLAY) ---
    private fun mostrarCapaBloqueo() {
        if (viewBloqueo != null) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val inflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater

        // Inflamos el XML que creaste
        viewBloqueo = inflater.inflate(R.layout.layout_bloqueo, null)

        val tipoCapa = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            tipoCapa,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )

        Handler(Looper.getMainLooper()).post {
            try {
                if (viewBloqueo?.parent == null) {
                    windowManager?.addView(viewBloqueo, params)
                    Log.d("Vigilante", "Capa de bloqueo mostrada")
                }
            } catch (e: Exception) {
                Log.e("Vigilante", "Error al añadir capa: ${e.message}")
            }
        }
    }

    private fun quitarCapaBloqueo() {
        Handler(Looper.getMainLooper()).post {
            try {
                if (viewBloqueo != null && viewBloqueo?.parent != null) {
                    windowManager?.removeView(viewBloqueo)
                    viewBloqueo = null
                    Log.d("Vigilante", "Capa de bloqueo quitada")
                }
            } catch (e: Exception) {
                Log.e("Vigilante", "Error al quitar capa: ${e.message}")
            }
        }
    }

    private fun mostrarEscudoBarra() {
        if (viewEscudoBarra != null) return // Si ya está puesto, no hacemos nada

        val wm = getSystemService(WINDOW_SERVICE) as WindowManager

        // Creación de una vista vacía pero con lógica táctil
        viewEscudoBarra = View(this).apply {
            // Le damos un fondo transparente para que no altere visualmente el diseño
            setBackgroundColor(android.graphics.Color.TRANSPARENT)

            // Interceptamos el evento touch y devolvemos 'true' para decirle a Android:
            // "Yo ya procesé este toque, no se lo pases a nadie más (ni a la barra de notificaciones)"
            setOnTouchListener { _, event ->
                Log.d("GUARDIAN_ESCUDO", "Gesto bloqueado en la parte superior: ${event.action}")
                true
            }
        }

        val tipoCapa = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // 🚨 CONFIGURACIÓN CRÍTICA DE FLAGS DEL WINDOW MANAGER
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            // 35dp de alto aprox en pixeles (ajusta según requieras, suficiente para cubrir el área del notch/barra)
            (35 * resources.displayMetrics.density).toInt(),
            tipoCapa,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Forzamos a que se alinee perfectamente arriba (TOP) de la pantalla
            gravity = android.view.Gravity.TOP
        }

        Handler(Looper.getMainLooper()).post {
            try {
                if (viewEscudoBarra?.parent == null) {
                    wm.addView(viewEscudoBarra, params)
                    Log.d("GUARDIAN_ESCUDO", "🛡️ Escudo invisible superior colocado con éxito.")
                }
            } catch (e: Exception) {
                Log.e("GUARDIAN_ESCUDO", "Error al colocar escudo: ${e.message}")
            }
        }
    }

    private fun quitarEscudoBarra() {
        Handler(Looper.getMainLooper()).post {
            try {
                if (viewEscudoBarra != null && viewEscudoBarra?.parent != null) {
                    val wm = getSystemService(WINDOW_SERVICE) as WindowManager
                    wm.removeView(viewEscudoBarra)
                    viewEscudoBarra = null
                    Log.d("GUARDIAN_ESCUDO", "🛡️ Escudo invisible superior removido.")
                }
            } catch (e: Exception) {
                Log.e("GUARDIAN_ESCUDO", "Error al quitar escudo: ${e.message}")
            }
        }
    }

    // --- 2. NUEVA FUNCIÓN DE VIGILANCIA EN TIEMPO REAL ---
    private fun revisarLimiteEnTiempoReal() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("usuarios").document(userId).addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener

            if (snapshot != null && snapshot.exists()) {
                val uso = snapshot.getLong("tiempoUsoDiario") ?: 0L
                val limite = snapshot.getLong("tiempoRestante") ?: 0L
                val monitoreoActivo = snapshot.getBoolean("monitoreoActivo") ?: true

                if (monitoreoActivo && uso >= limite && limite > 0) {
                    if (Settings.canDrawOverlays(this)) {
                        mostrarCapaBloqueo()
                        mostrarEscudoBarra()
                    } else {
                        solicitarPermisoOverlay()
                        lanzarPantallaBloqueo()
                    }
                } else {
                    quitarCapaBloqueo()
                    quitarEscudoBarra()
                }
            }
        }
    }

    private fun guardarTiempoEnFirebase() {
        val userId = auth.currentUser?.uid ?: return
        val tiempoTranscurrido = (System.currentTimeMillis() - tiempoInicio) / 1000

        if (tiempoTranscurrido > 0) {
            val docRef = db.collection("usuarios").document(userId)

            docRef.get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val hoy = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                    val ultimaFecha = snapshot.getString("ultimaFechaUso") ?: ""

                    if (hoy != ultimaFecha) {
                        // Si cambió el día justo al apagar la pantalla, reiniciamos
                        docRef.update(
                            "tiempoUsoDiario", tiempoTranscurrido,
                            "ultimaFechaUso", hoy
                        )
                    } else {
                        // Si es el mismo día, incrementamos normal
                        docRef.update("tiempoUsoDiario", FieldValue.increment(tiempoTranscurrido))
                    }

                    // Después de guardar, reiniciamos el tiempoInicio para que no cuente doble
                    tiempoInicio = System.currentTimeMillis()
                    revisarLimiteEnTiempoReal()
                }
            }
        }
    }

    private fun solicitarPermisoOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    private fun lanzarPantallaBloqueo() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("ACCION", "BLOQUEAR_POR_APP")
        }
        try { startActivity(intent)
            Log.d("GUARDIAN", "Intent de bloqueo enviado a MainActivity")
        } catch (e: Exception) {
            Log.e("GUARDIAN", "Error al lanzar la actividad: ${e.message}")
        }
    }

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel("monitor_canal", "Monitoreo", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(canal)
        }
    }

    private fun actualizarTiempoActivo(segundosAumentar: Long) {
        val firebaseAuth = com.google.firebase.auth.FirebaseAuth.getInstance()
        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        val userId = firebaseAuth.currentUser?.uid ?: return

        val docRef = firestore.collection("usuarios").document(userId)

        docRef.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                // 1. Obtenemos la fecha actual
                val hoy = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                val ultimaFecha = snapshot.getString("ultimaFechaUso") ?: ""

                // Dentro de actualizarTiempoActivo o guardarTiempoEnFirebase
                if (hoy != ultimaFecha) {
                    val formatoDia = SimpleDateFormat("EEE", Locale("es", "MX"))
                    val calendario = Calendar.getInstance()
                    calendario.add(Calendar.DATE, -1)
                    val nombreDiaAnterior = formatoDia.format(calendario.time)
                        .lowercase()
                        .replace(".", "") // Algunos sistemas ponen "mié.", esto lo limpia a "mié"

                    val tiempoDiaAnterior = snapshot.getLong("tiempoUsoDiario") ?: 0L

                    // CORRECCIÓN: Usamos update con los pares de datos directamente
                    docRef.update(
                        "tiempoUsoDiario", segundosAumentar,
                        "ultimaFechaUso", hoy,
                        "historicoSemanal.$nombreDiaAnterior", tiempoDiaAnterior
                    ).addOnSuccessListener {
                        Log.d("Vigilante", "Día nuevo: histórico de $nombreDiaAnterior guardado ($tiempoDiaAnterior seg)")
                    }
                    Log.d("Vigilante", "Día nuevo: contador a 0")
                } else {
                    // 3. SIGUE SIENDO EL MISMO DÍA: Sumamos normalmente
                    docRef.update("tiempoUsoDiario", com.google.firebase.firestore.FieldValue.increment(segundosAumentar))
                }

                // Siempre revisamos el límite después de intentar actualizar
                revisarLimiteEnTiempoReal()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        quitarCapaBloqueo()
        quitarEscudoBarra()
        handlerCheck.removeCallbacks(runnableCheck)
        monitorReceiver?.let { unregisterReceiver(it) }
        super.onDestroy()
    }
}

fun lanzarNotificacionAlerta(context: Context, nombreHijo: String) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "alertas_padre"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(channelId, "Alertas de Control", NotificationManager.IMPORTANCE_HIGH)
        notificationManager.createNotificationChannel(channel)
    }

    val notification = NotificationCompat.Builder(context, channelId)
        .setContentTitle("¡Tiempo Agotado!")
        .setContentText("$nombreHijo ha alcanzado su límite diario y su dispositivo se ha bloqueado.")
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()

    notificationManager.notify(nombreHijo.hashCode(), notification)
}

fun enviarUbicacionAFirebase(latitud: Double, longitud: Double) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val db = FirebaseFirestore.getInstance()

    val datosUbicacion = hashMapOf(
        "latitud" to latitud,
        "longitud" to longitud,
        "ultimaActualizacion" to com.google.firebase.Timestamp.now()
    )

    db.collection("usuarios").document(uid)
        .update(datosUbicacion as Map<String, Any>) // Usamos update para no borrar lo demás
        .addOnSuccessListener {
            Log.d("GPS_DEBUG", "Ubicación enviada: $latitud, $longitud")
        }
        .addOnFailureListener { e ->
            Log.e("GPS_DEBUG", "Error al enviar: ${e.message}")
        }


}
