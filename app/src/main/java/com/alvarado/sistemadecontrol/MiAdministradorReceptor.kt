package com.alvarado.sistemadecontrol

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.os.UserManager

class MiAdministradorReceptor : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val cn = ComponentName(context, MiAdministradorReceptor::class.java)

        // 1. AFILIACIÓN (Solo si el dispositivo es compatible)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                dpm.setAffiliationIds(cn, setOf("com.alvarado.sistemadecontrol"))
            } catch (e: Exception) {
                // Ignorar
            }
        }

        dpm.addUserRestriction(cn, "no_status_bar")
        dpm.addUserRestriction(cn, "no_factory_reset")
        dpm.addUserRestriction(cn, "no_usb_file_transfer")
        dpm.addUserRestriction(cn, "no_notification_shade")
    }
}