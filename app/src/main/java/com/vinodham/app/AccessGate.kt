package com.vinodham.app

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val OFFLINE_GRACE_MS = 7L * 24 * 60 * 60 * 1000

private fun deviceId(context: Context): String =
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

private suspend fun checkAccess(context: Context, code: String): String = withContext(Dispatchers.IO) {
    val connection = (URL("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/check_access").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 15000
        readTimeout = 15000
        setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
        setRequestProperty("Content-Type", "application/json")
    }
    try {
        val body = JSONObject().put("p_code", code).put("p_device", deviceId(context)).toString()
        connection.outputStream.use { it.write(body.toByteArray()) }
        if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
        connection.inputStream.bufferedReader().use { it.readText() }.trim().trim('"')
    } finally {
        connection.disconnect()
    }
}

private fun explain(result: String) = when (result) {
    "invalid" -> "That code is not valid."
    "disabled" -> "This code has been disabled."
    "expired" -> "This code has expired."
    "device_limit" -> "This code is already used on the maximum number of devices."
    else -> "Could not verify the code."
}

@Composable
fun AccessGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var unlocked by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(AppPrefs.accessCode(context) != null && !AppPrefs.profileName(context).isNullOrBlank()) }
    var message by remember { mutableStateOf("") }
    var input by remember { mutableStateOf(AppPrefs.accessCode(context).orEmpty()) }
    var profileName by remember { mutableStateOf(AppPrefs.profileName(context).orEmpty()) }

    LaunchedEffect(Unit) {
        val saved = AppPrefs.accessCode(context) ?: return@LaunchedEffect
        if (AppPrefs.profileName(context).isNullOrBlank()) return@LaunchedEffect
        try {
            val result = checkAccess(context, saved)
            if (result == "ok") {
                AppPrefs.touchAccess(context)
                Entitlements.refresh(context, saved)
                unlocked = true
            } else {
                AppPrefs.clearAccess(context)
                message = explain(result)
            }
        } catch (_: Exception) {
            if (System.currentTimeMillis() - AppPrefs.lastAccessOk(context) < OFFLINE_GRACE_MS) { Entitlements.refresh(context, saved); unlocked = true }
            else message = "Connect to the internet to verify your access code."
        }
        checking = false
    }

    if (unlocked) {
        content()
        return
    }

    Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 420.dp).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Image(painterResource(R.drawable.vinodham_logo), "Vinodham", Modifier.size(96.dp).clip(RoundedCornerShape(22.dp)))
            Text("Welcome to Vinodham", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall)
            Text("Enter your name and the PIN provided by the admin.", color = Color(0xFFB8C2BC), style = MaterialTheme.typography.bodyMedium)
            if (checking) {
                CircularProgressIndicator(color = Aqua)
            } else {
                fun submit() {
                    val code = input.trim()
                    if (profileName.trim().isBlank()) {
                        message = "Enter your name."
                        return
                    }
                    if (code.length != 6) {
                        message = "Enter the 6-digit code."
                        return
                    }
                    scope.launch {
                        checking = true
                        message = ""
                        try {
                            val result = checkAccess(context, code)
                            if (result == "ok") {
                                AppPrefs.saveAccess(context, code)
                                AppPrefs.saveProfileName(context, profileName)
                                Entitlements.refresh(context, code)
                                unlocked = true
                            } else message = explain(result)
                        } catch (e: Exception) {
                            message = "Could not reach the server. Check your connection."
                        }
                        checking = false
                    }
                }
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it.take(40) },
                    singleLine = true,
                    label = { Text("Your name") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { value -> input = value.filter { it.isDigit() }.take(6) },
                    singleLine = true,
                    label = { Text("6-digit admin PIN") },
                    trailingIcon = { if (input.isNotEmpty()) TextButton(onClick = { input = input.dropLast(1) }) { Text("⌫", color = Aqua) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { submit() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night)) {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
            }
            if (message.isNotBlank()) Text(message, color = Color(0xFFFF9B75))
        }
    }
}
