package com.example.escueladecarabineros.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.datos.AcademicoAcceso
import com.example.escueladecarabineros.datos.Asignatura
import com.example.escueladecarabineros.datos.Consulta
import com.example.escueladecarabineros.datos.Material
import com.example.escueladecarabineros.datos.TIPOS_MATERIAL
import com.example.escueladecarabineros.datos.Unidad
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.example.escueladecarabineros.datos.Archivos
import com.example.escueladecarabineros.datos.ErrorArchivo
import com.example.escueladecarabineros.datos.ErrorServidor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.example.escueladecarabineros.datos.Mensaje
import com.example.escueladecarabineros.datos.ROL_DOCENTE
import com.example.escueladecarabineros.datos.UsuarioAcceso
import com.example.escueladecarabineros.datos.AsignaturaDocente
import com.example.escueladecarabineros.datos.Usuario
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

@Composable
fun PantallaDocente(
    academicoAcceso: AcademicoAcceso,
    usuarioAcceso: UsuarioAcceso,
    usuarioId: Int,
    nombreUsuario: String,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var pestana by rememberSaveable { mutableStateOf(0) }
    var asignaturas by remember { mutableStateOf(listOf<Asignatura>()) }
    var unidades by remember { mutableStateOf(listOf<Unidad>()) }
    var materiales by remember { mutableStateOf(listOf<Material>()) }
    var consultas by remember { mutableStateOf(listOf<Consulta>()) }
    var mensajes by remember { mutableStateOf(listOf<Mensaje>()) }
    var errorServidor by remember { mutableStateOf("") }
    var asignaturaDocentes by remember { mutableStateOf(listOf<AsignaturaDocente>()) }
    var docentes by remember { mutableStateOf(listOf<Usuario>()) }
    // Pestañas por las que fue pasando (para volver "atrás" como en una app real). Ej: "0,2,3"
    var historial by rememberSaveable { mutableStateOf("") }

    // Trae los datos desde Supabase (todas las consultas a la vez, para que sea más rápido)
    suspend fun cargar() {
        try {
            coroutineScope {
                val pAsignaturas = async { academicoAcceso.listarAsignaturas() }
                val pUnidades = async { academicoAcceso.listarUnidades() }
                val pMateriales = async { academicoAcceso.listarMateriales() }
                val pConsultas = async { academicoAcceso.consultasDeDocente(usuarioId) }
                val pAsigDocentes = async { academicoAcceso.listarAsignaturaDocentes() }
                val pDocentes = async { usuarioAcceso.listarPorRol(ROL_DOCENTE) }
                val pMensajes = async { academicoAcceso.mensajesDeUsuario(usuarioId) }
                asignaturas = pAsignaturas.await()
                unidades = pUnidades.await()
                materiales = pMateriales.await()
                consultas = pConsultas.await()
                asignaturaDocentes = pAsigDocentes.await()
                docentes = pDocentes.await()
                mensajes = pMensajes.await()
            }
            errorServidor = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorServidor = if (e is ErrorServidor) (e.message ?: "Error de conexión") else "No se pudo cargar la información"
        }
    }

    LaunchedEffect(Unit) { cargar() }

    // En Consultas y Mensajes revisa si llegó algo nuevo cada pocos segundos
    LaunchedEffect(pestana) {
        val actual = pestana
        if (actual == 2 || actual == 3) {
            while (true) {
                delay(5000)
                try {
                    if (actual == 2) {
                        consultas = academicoAcceso.consultasDeDocente(usuarioId)
                    } else {
                        mensajes = academicoAcceso.mensajesDeUsuario(usuarioId)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sin conexión: se vuelve a intentar en el próximo ciclo
                }
            }
        }
    }

    val pendientes = consultas.filter { it.respuesta.isEmpty() }.size
    val mensajesNuevos = mensajes.count { it.emisorId != usuarioId && !it.leido }

    // Asignaturas que dicta este docente
    val misIds = asignaturaDocentes.filter { it.docenteId == usuarioId }.map { it.asignaturaId }
    val misAsignaturas = asignaturas.filter { misIds.contains(it.id) }

    // Cada pestaña guarda su propio estado y su posición de scroll
    val holder = rememberSaveableStateHolder()

    // Ir a otra pestaña recordando de dónde vienes
    fun irA(nueva: Int) {
        if (nueva != pestana) {
            historial = if (historial.isEmpty()) "$pestana" else "$historial,$pestana"
            pestana = nueva
        }
    }

    // "Atrás" vuelve a la pestaña anterior, como en una app real. Solo sale de la app cuando no queda historial
    BackHandler(enabled = historial.isNotEmpty()) {
        val partes = historial.split(",")
        pestana = partes.last().toInt()
        historial = partes.dropLast(1).joinToString(",")
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFD7EBD9)) {
        // safeDrawingPadding: deja el contenido fuera de la barra de estado, la barra de navegación y el teclado
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {

            EncabezadoPanel(
                saludo = "Hola, $nombreUsuario",
                rol = "Panel Docente",
                onLogout = onLogout
            )

            Spacer(modifier = Modifier.height(12.dp))

            BarraPestanas(
                titulos = listOf(
                    "Mis asignaturas",
                    "Publicar material",
                    "Consultas ($pendientes)",
                    "Mensajes ($mensajesNuevos)"
                ),
                seleccionada = pestana,
                onSeleccion = { irA(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Cada pestaña tiene su propio scroll: al volver "atrás" queda justo donde estaba
            Box(modifier = Modifier.weight(1f)) {
                holder.SaveableStateProvider(pestana) {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        AvisoServidor(
                            mensaje = errorServidor,
                            onReintentar = { scope.lanzarSeguro { cargar() } }
                        )
                        when (pestana) {
                            0 -> TabMisAsignaturas(
                                asignaturas = asignaturas,
                                asignaturaDocentes = asignaturaDocentes,
                                docentes = docentes,
                                consultas = consultas,
                                usuarioId = usuarioId,
                                academicoAcceso = academicoAcceso,
                                onActualizar = { scope.lanzarSeguro { cargar() } }
                            )
                            1 -> if (misAsignaturas.isEmpty()) {
                                SinAsignaturas(onIr = { irA(0) })
                            } else {
                                TabPublicar(
                                    asignaturas = misAsignaturas,
                                    unidades = unidades,
                                    materiales = materiales,
                                    academicoAcceso = academicoAcceso,
                                    onActualizar = { scope.lanzarSeguro { cargar() } }
                                )
                            }
                            2 -> TabConsultasDocente(
                                asignaturas = misAsignaturas,
                                consultas = consultas,
                                academicoAcceso = academicoAcceso,
                                onActualizar = { scope.lanzarSeguro { cargar() } }
                            )
                            else -> TabMensajes(
                                usuarioId = usuarioId,
                                nombreUsuario = nombreUsuario,
                                rol = ROL_DOCENTE,
                                usuarioAcceso = usuarioAcceso,
                                academicoAcceso = academicoAcceso,
                                mensajes = mensajes,
                                onActualizar = { scope.lanzarSeguro { cargar() } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPublicar(
    asignaturas: List<Asignatura>,
    unidades: List<Unidad>,
    materiales: List<Material>,
    academicoAcceso: AcademicoAcceso,
    onActualizar: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var asignaturaSel by remember { mutableStateOf(0) } // 0 = la primera por defecto
    var unidadSel by remember { mutableStateOf(0) }
    var tipoSel by remember { mutableStateOf(TIPOS_MATERIAL[0]) }
    var titulo by remember { mutableStateOf("") }
    var enlace by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }
    var archivoNombre by remember { mutableStateOf("") }
    var archivoRuta by remember { mutableStateOf("") }
    var publicando by remember { mutableStateOf(false) }

    // Selector de archivos del teléfono (PDF, imágenes, documentos...)
    val context = LocalContext.current
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.lanzarSeguro {
                try {
                    // Si había otro archivo adjunto sin publicar, se descarta
                    Archivos.borrarArchivo(archivoRuta)
                    val adjunto = Archivos.guardarAdjunto(context, uri)
                    archivoNombre = adjunto.first
                    archivoRuta = adjunto.second
                    mensaje = ""
                } catch (e: Exception) {
                    mensaje = "No se pudo adjuntar el archivo seleccionado"
                }
            }
        }
    }

    val asignaturaActual = asignaturas.find { it.id == asignaturaSel } ?: asignaturas.firstOrNull()
    val unidadesDeAsignatura = unidades.filter { it.asignaturaId == asignaturaActual?.id }
    val unidadActual = unidadesDeAsignatura.find { it.id == unidadSel } ?: unidadesDeAsignatura.firstOrNull()

    Text("Publicar material de estudio", style = MaterialTheme.typography.titleMedium)

    // ---- Asignatura ----
    Spacer(modifier = Modifier.height(12.dp))
    Text("Asignatura:", style = MaterialTheme.typography.bodyLarge)
    SelectorDesplegable(
        textoActual = asignaturaActual?.let { "${it.codigo} · ${it.nombre}" } ?: "Sin asignaturas",
        opciones = asignaturas.map { "${it.codigo} · ${it.nombre}" },
        onElegir = { i ->
            asignaturaSel = asignaturas[i].id
            unidadSel = 0
        }
    )


    Spacer(modifier = Modifier.height(12.dp))
    Text("Unidad temática:", style = MaterialTheme.typography.bodyLarge)
    SelectorDesplegable(
        textoActual = unidadActual?.let { "Unidad ${it.numero}: ${it.nombre}" } ?: "Sin unidades",
        opciones = unidadesDeAsignatura.map { "Unidad ${it.numero}: ${it.nombre}" },
        onElegir = { i -> unidadSel = unidadesDeAsignatura[i].id }
    )


    Spacer(modifier = Modifier.height(12.dp))
    Text("Tipo de material:", style = MaterialTheme.typography.bodyLarge)
    TIPOS_MATERIAL.forEach { tipo ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = tipoSel == tipo,
                onClick = { tipoSel = tipo }
            )
            Text(tipo)
        }
    }


    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = titulo,
        onValueChange = { titulo = it },
        label = { Text("Título del material") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = enlace,
        onValueChange = { enlace = it },
        label = { Text("Enlace (opcional)") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = contenido,
        onValueChange = { contenido = it },
        label = { Text("Texto del material (opcional)") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))
    Text("Archivo adjunto:", style = MaterialTheme.typography.bodyLarge)
    if (archivoNombre.isNotEmpty()) {
        Text(archivoNombre, style = MaterialTheme.typography.bodySmall)
    } else {
        Text("Ninguno seleccionado", style = MaterialTheme.typography.bodySmall)
    }
    Spacer(modifier = Modifier.height(4.dp))
    OutlinedButton(
        onClick = { selector.launch(arrayOf("*/*")) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (archivoNombre.isEmpty()) "Adjuntar archivo (PDF, imagen, etc.)" else "Cambiar archivo")
    }
    if (archivoNombre.isNotEmpty()) {
        OutlinedButton(
            onClick = {
                Archivos.borrarArchivo(archivoRuta)
                archivoNombre = ""
                archivoRuta = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Quitar archivo")
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Button(
        onClick = {
            if (unidadActual == null) {
                mensaje = "Seleccione una unidad"
            } else if (titulo.isBlank()) {
                mensaje = "Escriba el título del material"
            } else if (enlace.isNotBlank() && !enlace.trim().startsWith("http://") && !enlace.trim().startsWith("https://")) {
                mensaje = "El enlace debe comenzar con http:// o https://"
            } else {
                scope.lanzarSeguro {
                    publicando = true
                    mensaje = ""
                    try {
                        // El archivo se sube a Supabase Storage; en el material queda guardada su ruta
                        var rutaRemota = ""
                        if (archivoRuta.isNotEmpty()) {
                            rutaRemota = Archivos.subirAdjunto(archivoRuta, archivoNombre)
                        }
                        academicoAcceso.insertarMaterial(
                            Material(
                                unidadId = unidadActual.id,
                                titulo = titulo.trim(),
                                tipo = tipoSel,
                                enlace = enlace.trim(),
                                contenido = contenido.trim(),
                                archivoNombre = archivoNombre,
                                archivoRuta = rutaRemota
                            )
                        )
                        Archivos.borrarArchivo(archivoRuta)
                        titulo = ""
                        enlace = ""
                        contenido = ""
                        archivoNombre = ""
                        archivoRuta = ""
                        mensaje = "Material publicado con éxito"
                        onActualizar()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ErrorServidor) {
                        mensaje = e.message ?: "No se pudo publicar el material"
                    } catch (e: ErrorArchivo) {
                        mensaje = e.message ?: "No se pudo subir el archivo"
                    } catch (e: Exception) {
                        mensaje = "No se pudo publicar el material. Inténtalo de nuevo."
                    } finally {
                        publicando = false
                    }
                }
            }
        },
        enabled = !publicando,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (publicando) "Publicando..." else "Publicar material")
    }

    if (mensaje.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(mensaje, color = MaterialTheme.colorScheme.primary)
    }


    if (unidadActual != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("Materiales de esta unidad:", style = MaterialTheme.typography.bodyLarge)
        val materialesUnidad = materiales.filter { it.unidadId == unidadActual.id }
        if (materialesUnidad.isEmpty()) {
            Text("Aún no hay materiales publicados.", style = MaterialTheme.typography.bodySmall)
        }
        materialesUnidad.forEach { m ->
            val adjunto = if (m.archivoNombre.isNotEmpty()) " · archivo: ${m.archivoNombre}" else ""
            Text("• ${m.titulo} (${m.tipo}) · ${formatoFecha(m.fecha)}$adjunto", style = MaterialTheme.typography.bodySmall)
        }
    }
}


@Composable
private fun TabConsultasDocente(
    asignaturas: List<Asignatura>,
    consultas: List<Consulta>,
    academicoAcceso: AcademicoAcceso,
    onActualizar: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var consultaResponder by remember { mutableStateOf<Consulta?>(null) }
    var textoRespuesta by remember { mutableStateOf("") }

    val consultaActual = consultaResponder

    // "Atrás" cierra el formulario de respuesta
    BackHandler(enabled = consultaActual != null) {
        textoRespuesta = ""
        consultaResponder = null
    }

    if (consultaActual != null) {

        Text("Responder consulta", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text("De: ${consultaActual.emisorNombre}", style = MaterialTheme.typography.bodySmall)
        Text("${consultaActual.contexto} · ${consultaActual.materialTitulo}", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(4.dp))
        Text(consultaActual.asunto, style = MaterialTheme.typography.bodyLarge)
        Text(consultaActual.contenido)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = textoRespuesta,
            onValueChange = { textoRespuesta = it },
            label = { Text("Tu respuesta") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (textoRespuesta.isNotBlank()) {
                    scope.lanzarSeguro {
                        academicoAcceso.responder(
                            consultaActual.id,
                            textoRespuesta.trim(),
                            System.currentTimeMillis()
                        )
                        textoRespuesta = ""
                        consultaResponder = null
                        onActualizar()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enviar respuesta")
        }
        OutlinedButton(
            onClick = {
                textoRespuesta = ""
                consultaResponder = null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cancelar")
        }

    } else {

        Text("Consultas de mis estudiantes", style = MaterialTheme.typography.titleMedium)
        Text(
            "Aquí solo ves las consultas dirigidas a ti, ordenadas por asignatura.",
            style = MaterialTheme.typography.bodySmall
        )

        if (asignaturas.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Aún no dictas ninguna asignatura. Actívalas en Mis asignaturas para recibir consultas.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        asignaturas.forEach { a ->
            val deAsignatura = consultas.filter { it.asignaturaId == a.id }
            val pendientes = deAsignatura.filter { it.respuesta.isEmpty() }
            // Primero las pendientes, después las respondidas
            val ordenadas = pendientes + deAsignatura.filter { it.respuesta.isNotEmpty() }

            CabeceraGrupo(
                titulo = "${a.codigo} · ${a.nombre}",
                detalle = "${pendientes.size} pendiente(s) de ${deAsignatura.size}"
            )

            if (ordenadas.isEmpty()) {
                Text("Sin consultas en esta asignatura.", style = MaterialTheme.typography.bodySmall)
            }

            ordenadas.forEach { c ->
                TarjetaConsultaDocente(consulta = c, onResponder = { consultaResponder = c })
            }
        }
    }
}

@Composable
private fun TarjetaConsultaDocente(consulta: Consulta, onResponder: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(consulta.asunto, style = MaterialTheme.typography.bodyLarge)
            Text("De: ${consulta.emisorNombre}", style = MaterialTheme.typography.bodySmall)
            Text("${consulta.contexto} · ${consulta.materialTitulo}", style = MaterialTheme.typography.bodySmall)
            Text(formatoFecha(consulta.fecha), style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(consulta.contenido)
            Spacer(modifier = Modifier.height(8.dp))

            if (consulta.respuesta.isEmpty()) {
                Text("Estado: Pendiente de respuesta", color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onResponder, modifier = Modifier.fillMaxWidth()) {
                    Text("Responder")
                }
            } else {
                Text(
                    "Respondida el ${formatoFecha(consulta.fechaRespuesta)}",
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Tu respuesta: ${consulta.respuesta}")
            }
        }
    }
}

/** El docente elige qué asignaturas dicta. Solo en esas publica material y recibe consultas. */
@Composable
private fun TabMisAsignaturas(
    asignaturas: List<Asignatura>,
    asignaturaDocentes: List<AsignaturaDocente>,
    docentes: List<Usuario>,
    consultas: List<Consulta>,
    usuarioId: Int,
    academicoAcceso: AcademicoAcceso,
    onActualizar: () -> Unit
) {
    val scope = rememberCoroutineScope()

    Text("Mis asignaturas", style = MaterialTheme.typography.titleMedium)
    Text(
        "Activa las asignaturas que dictas. Solo podrás publicar material en ellas y solo recibirás las consultas de sus estudiantes.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (asignaturas.isEmpty()) {
        Text("No hay asignaturas cargadas.", style = MaterialTheme.typography.bodySmall)
    }

    asignaturas.forEach { a ->
        val dictoYo = asignaturaDocentes.any { it.asignaturaId == a.id && it.docenteId == usuarioId }
        val otros = asignaturaDocentes
            .filter { it.asignaturaId == a.id && it.docenteId != usuarioId }
            .mapNotNull { ad -> docentes.find { it.id == ad.docenteId }?.nombre }
        val pendientes = consultas.count { it.asignaturaId == a.id && it.respuesta.isEmpty() }

        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.nombre, style = MaterialTheme.typography.bodyLarge)
                        Text("Código: ${a.codigo}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = dictoYo,
                        onCheckedChange = { activar ->
                            scope.lanzarSeguro {
                                if (activar) {
                                    academicoAcceso.dictarAsignatura(a.id, usuarioId)
                                } else {
                                    academicoAcceso.dejarDeDictarAsignatura(a.id, usuarioId)
                                }
                                onActualizar()
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (dictoYo) "La dictas tú" else "No la dictas", style = MaterialTheme.typography.bodySmall)
                Text(
                    if (otros.isEmpty()) "Otros docentes: ninguno" else "Otros docentes: ${otros.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (dictoYo && pendientes > 0) {
                    Text("$pendientes consulta(s) pendiente(s)", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SinAsignaturas(onIr: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Aún no dictas ninguna asignatura", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Para publicar material primero elige tus asignaturas en la pestaña Mis asignaturas.")
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onIr, modifier = Modifier.fillMaxWidth()) {
                Text("Ir a Mis asignaturas")
            }
        }
    }
}
