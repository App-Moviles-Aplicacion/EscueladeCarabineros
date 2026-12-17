package com.example.escueladecarabineros.datos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class ErrorArchivo(mensaje: String) : Exception(mensaje)

fun formatoTamano(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

object Archivos {
    fun hayInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val red = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(red) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    suspend fun guardarAdjunto(context: Context, uri: Uri): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val nombre = nombreDesdeUri(context, uri)
            val carpeta = File(context.filesDir, "materiales")
            carpeta.mkdirs()
            val destino = File(carpeta, "${System.currentTimeMillis()}_${limpiarNombre(nombre)}")
            val entrada = context.contentResolver.openInputStream(uri)
                ?: throw ErrorArchivo("No se pudo leer el archivo seleccionado")
            entrada.use { input ->
                destino.outputStream().use { salida -> input.copyTo(salida) }
            }
            Pair(nombre, destino.absolutePath)
        }
    suspend fun subirAdjunto(rutaLocal: String, nombre: String): String {
        val archivo = File(rutaLocal)
        if (!archivo.exists()) throw ErrorArchivo("No se encontró el archivo seleccionado")
        val rutaRemota = "${System.currentTimeMillis()}_${limpiarNombre(nombre)}"
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(archivo.extension.lowercase())
            ?: "application/octet-stream"
        Supabase.subirArchivo(rutaRemota, archivo, mime)
        return rutaRemota
    }
    private fun nombreDesdeUri(context: Context, uri: Uri): String {
        var nombre = ""
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        if (cursor != null) {
            cursor.use { c ->
                val indice = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (indice >= 0 && c.moveToFirst()) {
                    nombre = c.getString(indice) ?: ""
                }
            }
        }
        if (nombre.isBlank()) nombre = uri.lastPathSegment ?: "archivo"
        return nombre
    }
    suspend fun descargar(context: Context, material: Material, usuarioId: Int): Descarga =
        withContext(Dispatchers.IO) {
            val carpeta = File(context.filesDir, "descargas/$usuarioId")
            carpeta.mkdirs()

            val resultado: Pair<String, File> = when {
                material.archivoRuta.isNotBlank() -> bajarDeStorage(context, material, carpeta)
                material.contenido.isNotBlank() -> guardarTexto(material, carpeta)
                material.enlace.isNotBlank() -> bajarDeInternet(context, material, carpeta)
                else -> throw ErrorArchivo("Este material no tiene archivo, texto ni enlace para descargar")
            }

            Descarga(
                usuarioId = usuarioId,
                materialId = material.id,
                materialTitulo = material.titulo,
                nombreArchivo = resultado.first,
                ruta = resultado.second.absolutePath,
                tamano = resultado.second.length()
            )
        }

    private suspend fun bajarDeStorage(context: Context, material: Material, carpeta: File): Pair<String, File> {
        if (!hayInternet(context)) {
            throw ErrorArchivo("Sin conexión a internet. Conéctate para descargar este material.")
        }
        val nombre = material.archivoNombre.ifBlank { material.archivoRuta.substringAfterLast('/') }
        val destino = File(carpeta, "${material.id}_${limpiarNombre(nombre)}")
        try {
            Supabase.bajarArchivo(material.archivoRuta, destino)
        } catch (e: ErrorServidor) {
            destino.delete()
            throw ErrorArchivo(e.message ?: "No se pudo descargar el archivo")
        }
        return Pair(nombre, destino)
    }

    private fun guardarTexto(material: Material, carpeta: File): Pair<String, File> {
        val nombre = "${material.titulo}.txt"
        val destino = File(carpeta, "${material.id}_${limpiarNombre(nombre)}")
        destino.writeText(material.titulo + "\n\n" + material.contenido)
        return Pair(nombre, destino)
    }

    private fun bajarDeInternet(context: Context, material: Material, carpeta: File): Pair<String, File> {
        if (!hayInternet(context)) {
            throw ErrorArchivo("Sin conexión a internet. Conéctate para descargar este material.")
        }
        var destino: File? = null
        var conexion: HttpURLConnection? = null
        try {
            val con = URL(material.enlace).openConnection() as HttpURLConnection
            conexion = con
            con.connectTimeout = 15000
            con.readTimeout = 30000
            con.instanceFollowRedirects = true
            con.connect()

            val codigo = con.responseCode
            if (codigo !in 200..299) {
                throw ErrorArchivo("El servidor respondió con el código $codigo")
            }
            val tipoMime = (con.contentType ?: "").substringBefore(";").trim().lowercase()
            if (tipoMime == "text/html") {
                throw ErrorArchivo("El enlace lleva a una página web, no a un archivo descargable")
            }

            var nombre = nombreDesdeUrl(material.enlace)
            if (!nombre.contains('.')) {
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(tipoMime)
                if (extension != null) nombre = "$nombre.$extension"
            }

            val archivo = File(carpeta, "${material.id}_${limpiarNombre(nombre)}")
            destino = archivo
            con.inputStream.use { entrada ->
                archivo.outputStream().use { salida -> entrada.copyTo(salida) }
            }
            return Pair(nombre, archivo)
        } catch (e: ErrorArchivo) {
            destino?.delete()
            throw e
        } catch (e: IOException) {
            destino?.delete()
            throw ErrorArchivo("No se pudo descargar el material. Revisa tu conexión e inténtalo de nuevo.")
        } catch (e: Exception) {
            destino?.delete()
            throw ErrorArchivo("El enlace del material no se puede descargar")
        } finally {
            conexion?.disconnect()
        }
    }

    private fun nombreDesdeUrl(url: String): String {
        val ruta = url.substringBefore('?').substringBefore('#').trimEnd('/')
        val ultimo = Uri.decode(ruta.substringAfterLast('/'))
        return if (ultimo.isBlank() || ultimo.contains(':')) "material" else ultimo
    }

    fun limpiarNombre(nombre: String): String {
        val limpio = nombre.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (limpio.isBlank()) "archivo" else limpio.takeLast(80)
    }

    fun borrarArchivo(ruta: String) {
        if (ruta.isNotBlank()) File(ruta).delete()
    }
    fun abrir(context: Context, descarga: Descarga, mostrarTexto: (String, String) -> Unit): String {
        val archivo = File(descarga.ruta)
        if (!archivo.exists()) {
            return "El archivo ya no está en el dispositivo. Elimina la descarga y vuelve a descargarlo."
        }
        val extension = archivo.extension.lowercase()
        if (extension == "txt" || extension == "md") {
            mostrarTexto(descarga.materialTitulo, archivo.readText())
            return ""
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(uri, mime)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
            ""
        } catch (e: ActivityNotFoundException) {
            "No hay ninguna aplicación instalada para abrir este tipo de archivo"
        } catch (e: Exception) {
            "No se pudo abrir el archivo"
        }
    }
}
