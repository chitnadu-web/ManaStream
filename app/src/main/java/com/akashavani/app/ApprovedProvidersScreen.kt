package com.akashavani.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akashavani.app.data.ApprovedPlugin
import com.akashavani.app.data.ApprovedPluginCatalog
import com.akashavani.app.data.CloudStreamRuntime
import kotlinx.coroutines.launch

@Composable
fun ApprovedProvidersScreen() {
    var providers by remember { mutableStateOf<List<ApprovedPlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val providerMessages = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                providers = ApprovedPluginCatalog.fetch()
            } catch (exception: Exception) {
                error = exception.message ?: "Unable to load approved providers."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            CloudStreamRuntime.initialize(context)
            refresh()
        } catch (exception: Exception) {
            error = exception.message ?: "Unable to initialize the CloudStream API."
        }
    }

    Column(
        Modifier.fillMaxSize().background(Night).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("PROVIDERS", color = Aqua, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("Approved catalogue", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("${providers.size} reviewed providers", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { refresh() }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh", color = Aqua)
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        error?.let { Text(it, color = Color(0xFFFF9B75), style = MaterialTheme.typography.bodySmall) }
        if (!loading && error == null && providers.isEmpty()) {
            Text("No reviewed and enabled providers are available.", color = Muted)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(providers, key = { it.id }) { provider ->
                Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(provider.displayName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("v${provider.version}", color = Aqua, fontWeight = FontWeight.Bold)
                        }
                        Text(provider.repositoryName, color = Aqua, style = MaterialTheme.typography.labelSmall)
                        if (provider.description.isNotBlank()) {
                            Text(provider.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${provider.language} • CloudStream API ${provider.apiVersion}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Text("SHA-256: ${provider.sha256}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Button(
                            onClick = {
                                scope.launch {
                                    providerMessages[provider.id] = "Downloading and verifying…"
                                    try {
                                        ApprovedPluginCatalog.downloadAndVerify(context, provider)
                                        providerMessages[provider.id] =
                                            "Checksum and package manifest verified. Provider execution is not enabled in this build."
                                    } catch (exception: Exception) {
                                        providerMessages[provider.id] =
                                            exception.message ?: "Provider download or verification failed."
                                    }
                                }
                            },
                            enabled = providerMessages[provider.id] != "Downloading and verifying…"
                        ) {
                            Text(if (providerMessages[provider.id] == "Downloading and verifying…") "Verifying…" else "Download & verify")
                        }
                        providerMessages[provider.id]?.let {
                            Text(it, color = if (it.startsWith("Checksum and package manifest verified")) Gold else Muted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Text(
            "Only reviewed and enabled records are shown. A matching checksum confirms package integrity, not provider authorship or safety.",
            color = Muted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
