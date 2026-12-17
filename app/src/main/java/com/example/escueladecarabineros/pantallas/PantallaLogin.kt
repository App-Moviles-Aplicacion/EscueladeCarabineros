package com.example.escueladecarabineros.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.R
import com.example.escueladecarabineros.datos.ErrorServidor
import com.example.escueladecarabineros.datos.Usuario
import com.example.escueladecarabineros.datos.UsuarioAcceso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PantallaLogin(
    usuarioAcceso: UsuarioAcceso,
    onLoginSuccess: (Usuario) -> Unit,
    onNavigateToRegister: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var contra by remember { mutableStateOf("") }
    var verContra by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFD7EBD9)) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_escudo),
                contentDescription = "Logo Escuela de Suboficiales",
                modifier = Modifier.height(140.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text("Escuela de Carabineros", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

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
                label = { Text("Contraseña") },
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

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (email.isNotBlank() && contra.isNotBlank()) {
                        scope.launch {
                            cargando = true
                            mensajeError = ""
                            try {
                                val usuario = usuarioAcceso.iniciarSesion(email.trim(), contra)
                                onLoginSuccess(usuario)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: ErrorServidor) {
                                mensajeError = e.message ?: "No se pudo iniciar sesión"
                            } catch (e: Exception) {
                                mensajeError = "No se pudo iniciar sesión. Inténtalo de nuevo."
                            } finally {
                                cargando = false
                            }
                        }
                    } else {
                        mensajeError = "Complete todos los campos"
                    }
                },
                enabled = !cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (cargando) "Ingresando..." else "Iniciar Sesión")
            }

            TextButton(onClick = onNavigateToRegister) {
                Text("¿No tienes cuenta? Regístrate aquí")
            }

            if (mensajeError.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(mensajeError, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
