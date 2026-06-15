package com.alvarado.sistemadecontrol

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ServicioBloqueoCritico : Service() {

    private var windowManager: WindowManager? = null
    private var vistaBloqueo: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // Inflamos el diseño de bloqueo
        vistaBloqueo = LayoutInflater.from(this).inflate(R.layout.layout_bloqueo, null)

        // 🚨 CONFIGURACIÓN RADICAL DE BANDERAS PARA EL WINDOW MANAGER
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or // 🚨 Fuerza a la vista a tapar la barra superior
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            x = 0
            y = 0
        }

        try {
            windowManager?.addView(vistaBloqueo, layoutParams)
            configurarContenidoVista()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun configurarContenidoVista() {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val uidHijo = auth.currentUser?.uid ?: ""

        val titulo = vistaBloqueo?.findViewById<TextView>(R.id.txt_titulo_bloqueo)
        val descripcion = vistaBloqueo?.findViewById<TextView>(R.id.txt_descripcion_bloqueo)
        val icono = vistaBloqueo?.findViewById<ImageView>(R.id.img_icono_bloqueo)
        val botonAlerta = vistaBloqueo?.findViewById<Button>(R.id.btn_alerta_padre)
        val botonRegresar = vistaBloqueo?.findViewById<Button>(R.id.btn_regresar_app)

        // Como el servicio corre de fondo, leemos qué tipo de bloqueo está activo
        val estaBloqueadoPorTiempo = ControlBloqueo.estaBloqueadoActivo

        if (estaBloqueadoPorTiempo) {
            titulo?.text = "TIEMPO AGOTADO"
            descripcion?.text = "Se ha alcanzado el límite diario.\nConsulta con tus padres para obtener más tiempo."
            icono?.setColorFilter(android.graphics.Color.parseColor("#039BE5"))
            botonAlerta?.visibility = View.VISIBLE
            botonRegresar?.visibility = View.GONE

            botonAlerta?.setOnClickListener {
                if (uidHijo.isNotEmpty()) {
                    // Llamamos a tu método de alerta global
                    enviarAlertaPanico(db, uidHijo, this)
                }
            }
        } else {
            // Bloqueo por aplicación restringida
            titulo?.text = "APLICACIÓN RESTRINGIDA"
            descripcion?.text = "No tienes permitido usar esta aplicación en tu horario de estudio."
            icono?.setColorFilter(android.graphics.Color.RED)
            botonAlerta?.visibility = View.GONE
            botonRegresar?.visibility = View.VISIBLE

            botonRegresar?.setOnClickListener {
                // 🚨 CAMBIO AQUÍ: Apagamos la variable del Servicio de Accesibilidad, no de la MainActivity
                DetectorBarraService.appProhibidaActiva = false

                val intentInicio = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intentInicio)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (vistaBloqueo != null && windowManager != null) {
            try {
                windowManager?.removeView(vistaBloqueo)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
