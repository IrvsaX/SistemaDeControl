package com.alvarado.sistemadecontrol

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.content.Intent


class DetectorBarraService : AccessibilityService() {

    companion object {
        var appProhibidaActiva: Boolean = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            val packageName = event.packageName?.toString() ?: ""
            val tiempoAgotado = ControlBloqueo.estaBloqueadoActivo

            // 🚨 CASO A: Si el celular DEBE estar bloqueado
            if (tiempoAgotado || appProhibidaActiva) {
                if (packageName != "com.alvarado.sistemadecontrol" && packageName.isNotEmpty()) {
                    performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                    performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    forzarRegresoABloqueo()
                }
                return
            }

            // 🚨 CASO B: Vigilamos apps restringidas
            if (packageName.isNotEmpty() && packageName != "com.alvarado.sistemadecontrol") {
                if (packageName == "com.instagram.android" || packageName == "com.facebook.katana" || packageName == "com.android.settings") {
                    appProhibidaActiva = true
                    val intentBloqueo = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra("ACCION", "BLOQUEAR_POR_APP")
                    }
                    startActivity(intentBloqueo)
                }
            }
        }
    }

    private fun forzarRegresoABloqueo() {
        val intentForzar = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intentForzar)
    }

    override fun onInterrupt() {
    }
}