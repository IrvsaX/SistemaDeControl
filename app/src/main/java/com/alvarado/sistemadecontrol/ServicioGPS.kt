package com.alvarado.sistemadecontrol

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*

class ServicioGPS : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        // Iniciamos el servicio en primer plano inmediatamente
        startForeground(1, crearNotificacion())
        solicitarUbicaciones()
    }

    @SuppressLint("MissingPermission") // Ya los pedimos en la pantalla, aquí los ignoramos para que compile
    private fun solicitarUbicaciones() {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 60000).build()

        fusedLocationClient.requestLocationUpdates(request, object : LocationCallback() {
            override fun onLocationResult(p0: LocationResult) {
                p0.lastLocation?.let {
                    // Llamamos a tu función que está en ComponentesLogica
                    enviarUbicacionAFirebase(it.latitude, it.longitude)
                }
            }
        }, Looper.getMainLooper())
    }

    private fun crearNotificacion(): Notification {
        // ID del canal (debe coincidir con el que crearemos en MainActivity)
        val channelId = "canal_gps"

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Protección Activa")
            .setContentText("El sistema está monitoreando la ubicación")
            // Usa un icono que ya tengas, por ejemplo el de Android por defecto o el de tu app
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}