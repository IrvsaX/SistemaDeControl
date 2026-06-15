package com.alvarado.sistemadecontrol

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore

fun obtenerYSubirAppsInstaladas(context: Context, uidHijo: String) {
    val db = FirebaseFirestore.getInstance()
    val docRef = db.collection("usuarios").document(uidHijo)

    // 1. PRIMERO LEEMOS LOS ESTADOS ACTUALES EN FIREBASE PARA NO BORRAR NADA
    docRef.get().addOnSuccessListener { snapshot ->
        // Extraemos el arreglo actual de Firebase si es que ya existe
        val appsExistentesInFirebase = snapshot.get("appsPermitidas") as? List<Map<String, Any>> ?: emptyList()

        // Creamos un mapa rápido [PackageName -> Estado Permitida (true/false)] para buscar fácilmente
        val mapaEstadosActuales = appsExistentesInFirebase.associate {
            (it["packageName"] as? String ?: "") to (it["permitida"] as? Boolean ?: true)
        }

        // 2. Conseguimos el "prefecto" de Android
        val pm = context.packageManager

        // Le pedimos la lista de TODAS las aplicaciones que tiene el celular
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        // Aquí guardaremos la lista limpia y fusionada que le mandaremos a Firebase
        val listaAppsFirebase = mutableListOf<Map<String, Any>>()

        for (app in apps) {
            // 3. FILTRO CRÍTICO: Solo apps descargadas por el usuario, ignorando nuestra propia app para evitar bloqueos
            if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && app.packageName != context.packageName) {

                val nombreApp = app.loadLabel(pm).toString() // Ejemplo: "WhatsApp"
                val packageName = app.packageName          // Ejemplo: "com.whatsapp"

                // 🚨 EL TRUCO DE FUSIÓN:
                // Si la app ya existía en Firebase, extraemos su estado real (true o false).
                // Si es una app nueva que el niño acaba de instalar y no está en Firebase, se inicia en true.
                val estadoPermitidaActual = mapaEstadosActuales[packageName] ?: true

                // 4. Creamos el paquete de datos respetando la configuración previa del padre
                val datosApp = hashMapOf(
                    "nombre" to nombreApp,
                    "packageName" to packageName,
                    "permitida" to estadoPermitidaActual
                )

                listaAppsFirebase.add(datosApp)
            }
        }

        // 5. SUBIDA SEGURA A FIREBASE
        docRef.update("appsPermitidas", listaAppsFirebase)
            .addOnSuccessListener {
                Log.d("APPS_INFO", "¡Lista de aplicaciones sincronizada y fusionada con éxito!")
            }
            .addOnFailureListener { error ->
                Log.e("APPS_ERROR", "Error al actualizar la lista: ${error.message}")
            }
    }.addOnFailureListener { error ->
        Log.e("APPS_ERROR", "No se pudo leer Firebase antes de sincronizar: ${error.message}")
    }
}