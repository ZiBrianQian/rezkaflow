package com.rezkamodern.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rezkamodern.ui.navigation.RezkaUiPalette

@Composable
fun LoginDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (username: String, password: String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = RezkaUiPalette.Elevated,
        titleContentColor = RezkaUiPalette.TextPrimary,
        textContentColor = RezkaUiPalette.TextPrimary,
        title = {
            Text(
                text = "Вход в аккаунт HDRezka",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Авторизация нужна для синхронизации закладок и списка «Смотрю позже». Скачивание и просмотр доступны без входа.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RezkaUiPalette.TextSecondary
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Логин или email") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RezkaUiPalette.Surface,
                        unfocusedContainerColor = RezkaUiPalette.Surface,
                        focusedBorderColor = RezkaUiPalette.Accent,
                        unfocusedBorderColor = RezkaUiPalette.Border,
                        focusedTextColor = RezkaUiPalette.TextPrimary,
                        unfocusedTextColor = RezkaUiPalette.TextPrimary,
                        focusedLabelColor = RezkaUiPalette.Accent,
                        unfocusedLabelColor = RezkaUiPalette.TextSecondary,
                        cursorColor = RezkaUiPalette.Accent
                    )
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Скрыть пароль" else "Показать пароль",
                                tint = RezkaUiPalette.TextSecondary
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RezkaUiPalette.Surface,
                        unfocusedContainerColor = RezkaUiPalette.Surface,
                        focusedBorderColor = RezkaUiPalette.Accent,
                        unfocusedBorderColor = RezkaUiPalette.Border,
                        focusedTextColor = RezkaUiPalette.TextPrimary,
                        unfocusedTextColor = RezkaUiPalette.TextPrimary,
                        focusedLabelColor = RezkaUiPalette.Accent,
                        unfocusedLabelColor = RezkaUiPalette.TextSecondary,
                        cursorColor = RezkaUiPalette.Accent
                    )
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = RezkaUiPalette.Error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(username.trim(), password) },
                enabled = !isLoading && username.isNotBlank() && password.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = RezkaUiPalette.OnAccent
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = RezkaUiPalette.OnAccent,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Войти")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Отмена", color = RezkaUiPalette.TextSecondary)
            }
        }
    )
}
