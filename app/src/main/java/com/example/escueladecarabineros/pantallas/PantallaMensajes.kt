package com.example.escueladecarabineros.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.datos.AcademicoAcceso
import com.example.escueladecarabineros.datos.Mensaje
import com.example.escueladecarabineros.datos.ROL_DOCENTE
import com.example.escueladecarabineros.datos.ROL_ESTUDIANTE
import com.example.escueladecarabineros.datos.Usuario
import com.example.escueladecarabineros.datos.UsuarioAcceso
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Mensajes directos entre docente y estudiante (en los dos sentidos).
 * Lo usan ambas pantallas: el estudiante ve la lista de docentes y el docente la de estudiantes.
 */
@Composable
fun TabMensajes(
    usuarioId: Int,
    nombreUsuario: String,
    rol: String,
    usuarioAcceso: UsuarioAcceso,
    academicoAcceso: AcademicoAcceso,
    mensajes: List<Mensaje>,
    onActualizar: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val esDocente = rol == ROL_DOCENTE
    val rolContacto = if (esDocente) ROL_ESTUDIANTE else ROL_DOCENTE

    var contactos by remember { mutableStateOf(listOf<Usuario>()) }
    var contactoId by rememberSaveable { mutableStateOf(0) } // 0 = ninguna conversación abierta
    var texto by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf("") }

    LaunchedEffect(rolContacto) {
        try {
            contactos = usuarioAcceso.listarPorRol(rolContacto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Aviso.mostrar("No se pudo cargar la lista de contactos. Revisa tu conexión.")
        }
    }

    val contacto = contactos.find { it.id == contactoId }

    // El botón "atrás" vuelve a la lista de contactos en vez de salir de la pantalla
    BackHandler(enabled = contacto != null) {
        contactoId = 0
        texto = ""
        aviso = ""
    }

    // Mensajes de la conversación entre el usuario actual y un contacto
    fun deConversacion(contactoId: Int): List<Mensaje> {
        val estudianteId = if (esDocente) contactoId else usuarioId
        val docenteId = if (esDocente) usuarioId else contactoId
        return mensajes.filter { it.estudianteId == estudianteId && it.docenteId == docenteId }
    }

    if (contacto == null) {
        // ---------------- Lista de contactos ----------------
        Text("Mensajes", style = MaterialTheme.typography.titleMedium)
        Text(
            if (esDocente) "Conversa directamente con tus estudiantes." else "Conversa directamente con tus docentes.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (contactos.isEmpty()) {
            Text(
                if (esDocente) "Aún no hay estudiantes registrados." else "Aún no hay docentes registrados.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        contactos.forEach { c ->
            val conversacion = deConversacion(c.id)
            val ultimo = conversacion.lastOrNull()
            val sinLeer = conversacion.count { it.emisorId != usuarioId && !it.leido }

            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(c.nombre, style = MaterialTheme.typography.bodyLarge)
                    if (ultimo != null) {
                        val quien = if (ultimo.emisorId == usuarioId) "Tú" else ultimo.emisorNombre
                        Text("$quien: ${ultimo.contenido.take(60)}", style = MaterialTheme.typography.bodySmall)
                        Text(formatoFecha(ultimo.fecha), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Sin mensajes todavía", style = MaterialTheme.typography.bodySmall)
                    }
                    if (sinLeer > 0) {
                        Text(
                            "$sinLeer mensaje(s) sin leer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { contactoId = c.id }, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir conversación")
                    }
                }
            }
        }
    } else {
        // ---------------- Conversación ----------------
        val estudianteId = if (esDocente) contacto.id else usuarioId
        val docenteId = if (esDocente) usuarioId else contacto.id
        val conversacion = deConversacion(contacto.id)

        // Al abrir la conversación (o llegar un mensaje nuevo) se marcan como leídos los del otro
        LaunchedEffect(contacto.id, conversacion.size) {
            if (conversacion.any { it.emisorId != usuarioId && !it.leido }) {
                try {
                    academicoAcceso.marcarMensajesLeidos(estudianteId, docenteId, usuarioId)
                    onActualizar()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sin conexión: se marcarán como leídos la próxima vez
                }
            }
        }

        OutlinedButton(
            onClick = {
                contactoId = 0
                texto = ""
                aviso = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Volver a la lista")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Conversación con ${contacto.nombre}", style = MaterialTheme.typography.titleMedium)
        Text(if (esDocente) "Estudiante" else "Docente", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(8.dp))

        if (conversacion.isEmpty()) {
            Text("Aún no hay mensajes. Escribe el primero.", style = MaterialTheme.typography.bodySmall)
        }

        conversacion.forEach { m ->
            val propio = m.emisorId == usuarioId
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = if (propio) Arrangement.End else Arrangement.Start
            ) {
                Card(
                    modifier = Modifier.widthIn(max = 280.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (propio) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            if (propio) "Tú" else m.emisorNombre,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(m.contenido)
                        Text(formatoFecha(m.fecha), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it },
            label = { Text("Escribe un mensaje") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                if (texto.isNotBlank()) {
                    aviso = ""
                    scope.lanzarSeguro {
                        academicoAcceso.insertarMensaje(
                            Mensaje(
                                estudianteId = estudianteId,
                                docenteId = docenteId,
                                emisorId = usuarioId,
                                emisorNombre = nombreUsuario,
                                contenido = texto.trim()
                            )
                        )
                        texto = ""
                        onActualizar()
                    }
                } else {
                    aviso = "Escribe un mensaje antes de enviar"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enviar mensaje")
        }
        OutlinedButton(onClick = { onActualizar() }, modifier = Modifier.fillMaxWidth()) {
            Text("Actualizar")
        }
        if (aviso.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(aviso, color = MaterialTheme.colorScheme.error)
        }
    }
}
