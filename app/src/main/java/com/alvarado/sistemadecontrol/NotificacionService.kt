package com.alvarado.sistemadecontrol

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration

class NotificacionService : Service() {

    // 1. Evitamos que se creen múltiples listeners usando una variable para el registro
    private var listenerRegistro: ListenerRegistration? = null
    private var ultimoIdProcesado = ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        // 2. IMPORTANTE: Usamos un canal SILENCIOSO para el "Monitoreando"
        // Asegúrate de haber creado "CANAL_SERVICIO" en tu MainActivity
        val notification = NotificationCompat.Builder(this, "CANAL_SERVICIO")
            .setContentTitle("FocusMind Activo")
            .setContentText("Protegiendo a tus hijos...")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true) // Forzamos silencio total para esta notificación
            .build()

        startForeground(1, notification)

        val uidPadre = FirebaseAuth.getInstance().currentUser?.uid ?: return START_NOT_STICKY
        val db = FirebaseFirestore.getInstance()

        // 3. FILTRO DE TIEMPO: Solo alertas de este segundo en adelante
        val horaArranque = com.google.firebase.Timestamp.now()

        // Si ya había un listener, lo cerramos antes de abrir uno nuevo
        listenerRegistro?.remove()

        listenerRegistro = db.collection("usuarios")
            .whereEqualTo("padreVinculado", uidPadre)
            .addSnapshotListener { snapshots, _ ->
                snapshots?.documents?.forEach { hijoDoc ->
                    val nombreHijo = hijoDoc.getString("nombre") ?: "Hijo"

                    hijoDoc.reference.collection("alertas")
                        .whereEqualTo("tipo", "PANICO")
                        .whereEqualTo("leido", false)
                        .whereGreaterThan("fecha", horaArranque) // <-- CLAVE: Ignora lo viejo
                        .addSnapshotListener { alertaSnap, error ->
                            if (alertaSnap?.metadata?.hasPendingWrites() == true) return@addSnapshotListener
                            alertaSnap?.documentChanges?.forEach { dc ->
                                val alertaId = dc.document.id

                                if (dc.type == com.google.firebase.firestore.DocumentChange.Type.ADDED && alertaId != ultimoIdProcesado) {
                                    ultimoIdProcesado = alertaId // Registramos que ya la procesamos
                                    dispararNotificacionAlarma(this, "¡$nombreHijo necesita ayuda!")
                                }
                            }
                        }
                }
            }

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        listenerRegistro?.remove() // Limpiamos al cerrar
    }

    override fun onBind(intent: Intent?): IBinder? = null
}