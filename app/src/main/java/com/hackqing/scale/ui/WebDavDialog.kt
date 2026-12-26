package com.hackqing.scale.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hackqing.scale.R
import com.hackqing.scale.backup.NAS_WEBDAV_URL
import com.hackqing.scale.backup.WebDavClient
import com.hackqing.scale.backup.WebDavConnectionStore
import com.hackqing.scale.backup.WebDavDestination
import com.hackqing.scale.backup.WebDavHttpException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WebDavDialog(
    onDismiss: () -> Unit,
    upload: suspend (WebDavClient) -> String,
) {
    val context = LocalContext.current
    val store = remember(context) { WebDavConnectionStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(NAS_WEBDAV_URL) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(store) {
        try {
            val saved = withContext(Dispatchers.IO) { store.load() }
            address = saved.address
            username = saved.username
            password = saved.password
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status = context.getString(R.string.webdav_credentials_unavailable)
        } finally {
            busy = false
        }
    }

    fun run(action: suspend (WebDavClient) -> String) {
        if (busy) return
        busy = true
        status = context.getString(R.string.webdav_working)
        val currentAddress = address
        val currentUsername = username
        val currentPassword = password
        scope.launch {
            try {
                status = withContext(Dispatchers.IO) {
                    val client = WebDavClient(WebDavDestination(currentAddress, currentUsername, currentPassword))
                    client.verify()
                    store.save(currentAddress, currentUsername, currentPassword)
                    action(client)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = when (e) {
                    is WebDavHttpException -> context.getString(R.string.webdav_http_error, e.status)
                    is IllegalArgumentException -> context.getString(R.string.webdav_invalid_connection)
                    is SSLException -> context.getString(R.string.webdav_tls_error)
                    else -> context.getString(R.string.webdav_error)
                }
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.webdav_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.webdav_address)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    enabled = !busy,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.webdav_username)) },
                    singleLine = true,
                    enabled = !busy,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.webdav_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !busy,
                )
                Button(enabled = !busy, onClick = {
                    run {
                        context.getString(R.string.webdav_connection_saved)
                    }
                }) { Text(stringResource(R.string.webdav_test)) }
                status?.let { Text(it) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { run(upload) }) { Text(stringResource(R.string.webdav_upload)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.webdav_close)) }
        },
    )
}
