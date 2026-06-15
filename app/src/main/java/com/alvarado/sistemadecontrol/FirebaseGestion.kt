package com.alvarado.sistemadecontrol

import java.io.File
import android.util.Base64
import com.google.firebase.firestore.FirebaseFirestore
import android.media.MediaPlayer
import java.io.FileOutputStream
import com.google.firebase.firestore.Query

fun subirAudioAFirestore(archivo: File, idHijo: String) {
    val db = FirebaseFirestore.getInstance()

    try {
        // Convertimos el archivo de audio a bytes y luego a texto (Base64)
        val bytes = archivo.readBytes()
        val audioBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

        val datosAudio = hashMapOf(
            "idHijo" to idHijo,
            "timestamp" to System.currentTimeMillis(),
            "audioData" to audioBase64, // Aquí va el audio convertido en texto
            "nombre" to archivo.name
        )

        // 1. Guardar en la colección global "audios_emergencia"
        db.collection("audios_emergencia")
            .add(datosAudio)
            .addOnSuccessListener {
                android.util.Log.d("FirestoreAudio", "¡Éxito! Audio guardado en la BD global")
            }
            .addOnFailureListener {
                android.util.Log.e("FirestoreAudio", "Error global: ${it.message}")
            }

        // 2. Buscar la última alerta de tipo "PANICO" o "SOS" en la subcolección del hijo y actualizarla
        db.collection("usuarios").document(idHijo)
            .collection("alertas")
            .whereEqualTo("tipo", "PANICO") // Puedes cambiar a "SOS" si es el tipo que usas
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot != null && !snapshot.isEmpty) {
                    val alertaId = snapshot.documents[0].id
                    db.collection("usuarios").document(idHijo)
                        .collection("alertas").document(alertaId)
                        .update("audioData", audioBase64)
                        .addOnSuccessListener {
                            android.util.Log.d("FirestoreAudio", "Alerta del hijo actualizada con audio")
                        }
                        .addOnFailureListener { e ->
                            android.util.Log.e("FirestoreAudio", "Error al actualizar alerta: ${e.message}")
                        }
                } else {
                    // Si no encuentra la de pánico, busca cualquier alerta reciente
                    db.collection("usuarios").document(idHijo)
                        .collection("alertas")
                        .orderBy("fecha", Query.Direction.DESCENDING)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { snap ->
                            if (snap != null && !snap.isEmpty) {
                                val alertaId = snap.documents[0].id
                                db.collection("usuarios").document(idHijo)
                                    .collection("alertas").document(alertaId)
                                    .update("audioData", audioBase64)
                            }
                        }
                }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("FirestoreAudio", "Error buscando alerta del hijo: ${e.message}")
            }

    } catch (e: Exception) {
        e.printStackTrace()
    }
}
class AudioReproductor {
    private var mediaPlayer: MediaPlayer? = null

    fun reproducirDesdeBase64(base64String: String, cacheDir: File) {
        try {
            // 1. Convertir el texto de vuelta a bytes
            val audioBytes = Base64.decode(base64String, Base64.DEFAULT)

            // 2. Crear un archivo temporal para que el MediaPlayer lo lea
            val tempFile = File.createTempFile("audio_temp", ".mp3", cacheDir)
            val fos = FileOutputStream(tempFile)
            fos.write(audioBytes)
            fos.close()

            // 3. Reproducir
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun detener() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}