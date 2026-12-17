package com.example.escueladecarabineros.pantallas

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.datos.ErrorServidor
import com.example.escueladecarabineros.datos.ROL_DOCENTE
import com.example.escueladecarabineros.datos.ROL_ESTUDIANTE
import com.example.escueladecarabineros.datos.UsuarioAcceso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PantallaRegistro(
    usuarioAcceso: UsuarioAcceso,
    onRegisterSuccess: () -> Unit,
    onVolver: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var contra by remember { mutableStateOf("") }
    var repetirContra by remember { mutableStateOf("") }
    var verContra by remember { mutableStateOf(false) }
    var rolSeleccionado by remember { mutableStateOf(ROL_ESTUDIANTE) }
    var cargando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFD7EBD9)) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Registro de Usuario", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre de Usuario") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Correo electrónico") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = contra,
                onValueChange = { contra = it },
                label = { Text("Contraseña (mínimo 6 caracteres)") },
                singleLine = true,
                visualTransformation = if (verContra) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(onClick = { verContra = !verContra }) {
                        Text(if (verContra) "Ocultar" else "Ver")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = repetirContra,
                onValueChange = { repetirContra = it },
                label = { Text("Repetir contraseña") },
                singleLine = true,
                visualTransformation = if (verContra) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("Seleccione el Tipo de Usuario:")
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = rolSeleccionado == ROL_ESTUDIANTE,
                    onClick = { rolSeleccionado = ROL_ESTUDIANTE }
                )
                Text("Estudiante")
                Spacer(modifier = Modifier.width(16.dp))
                RadioButton(
                    selected = rolSeleccionado == ROL_DOCENTE,
                    onClick = { rolSeleccionado = ROL_DOCENTE }
                )
                Text("Docente")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val usuario = nombre.trim()
                    val correo = email.trim()
                    if (usuario.isBlank() || correo.isBlank() || contra.isBlank() || repetirContra.isBlank()) {
                        mensajeError = "Complete todos los campos"
                    } else if (usuario.length < 3) {
                        mensajeError = "El nombre de usuario debe tener al menos 3 caracteres"
                    } else if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
                        mensajeError = "Escriba un correo electrónico válido"
                    } else if (contra.length < 6) {
                        mensajeError = "La contraseña debe tener al menos 6 caracteres"
                    } else if (contra != repetirContra) {
                        mensajeError = "Las contraseñas no coinciden"
                    } else {
                        scope.launch {
                            cargando = true
                            mensajeError = ""
                            try {
                                usuarioAcceso.registrar(usuario, correo, contra, rolSeleccionado)
                                Toast.makeText(context, "Cuenta creada. Ya puedes iniciar sesión", Toast.LENGTH_LONG).show()
                                onRegisterSuccess()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: ErrorServidor) {
                                mensajeError = e.message ?: "No se pudo crear la cuenta"
                            } catch (e: Exception) {
                                mensajeError = "No se pudo crear la cuenta. Inténtalo de nuevo."
                            } finally {
                                cargando = false
                            }
                        }
                    }
                },
                enabled = !cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (cargando) "Registrando..." else "Registrar cuenta")
            }

            TextButton(onClick = onVolver) {
                Text("Volver al inicio de sesión")
            }

            if (mensajeError.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(mensajeError, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
