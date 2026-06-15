package com.alvarado.sistemadecontrol


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ReceptorArranque : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Verificamos que el evento sea el de "Encendido Completo"
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("SISTEMA", "Celular encendido. Verificando rol para iniciar servicios...")

            val auth = FirebaseAuth.getInstance()
            val db = FirebaseFirestore.getInstance()
            val uid = auth.currentUser?.uid

            if (uid != null) {
                // Consultamos rápido el rol en Firestore
                db.collection("usuarios").document(uid).get()
                    .addOnSuccessListener { snapshot ->
                        val rol = snapshot.getString("rol") ?: ""

                        if (rol == "hijo") {
                            Log.d("SISTEMA", "Es hijo, lanzando servicios desde el arranque.")
                            iniciarServiciosGlobales(context)
                        }
                    }
            }
        }
    }

    private fun iniciarServiciosGlobales(context: Context) {
        // Lanzamos el monitoreo
        val intentMonitoreo = Intent(context, ServicioMonitoreoUso::class.java)
        // Lanzamos el GPS
        val intentGPS = Intent(context, ServicioGPS::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intentMonitoreo)
            context.startForegroundService(intentGPS)
        } else {
            context.startService(intentMonitoreo)
            context.startService(intentGPS)
        }
    }
}