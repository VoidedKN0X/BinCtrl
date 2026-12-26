package com.vknxworks.binctrl.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.binctrl.BuildConfig
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.ChosenFile
import com.vknxworks.binctrl.data.settings.BackupFormatException
import com.vknxworks.binctrl.data.settings.SettingsBackups
import com.vknxworks.binctrl.data.settings.SettingsExport
import com.vknxworks.binctrl.ui.components.CtrlAlertDialog
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.lock.AppLock
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/**
 * Backup and restore of your addresses and settings as a JSON file in a place you pick (the same format as
 * BinCtrl for Linux, so a file from either restores on the other). Never the PIN or the app lock; a restore says
 * what it replaces and asks first, and privacy settings only get stricter.
 */
@Composable
fun BackupGroup() {
    val context = LocalContext.current
    val c = context.container
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SettingsExport?>(null) }

    fun toast(id: Int) = Toast.makeText(context, id, Toast.LENGTH_LONG).show()

    val shut by c.addresses.unreadable.collectAsStateWithLifecycle()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        // In the app's scope, so leaving Settings right after picking the file doesn't cut the file short.
        c.appScope.launch {
            // Android may have ended BinCtrl while the file was picked: wait for both, and never write a file without them.
            val addresses = c.addresses.current()
            val settings = c.settings.saved()
            if (addresses == null || settings == null) {
                val why = if (addresses == null) R.string.backup_unreadable else R.string.settings_file_unreadable
                withContext(Dispatchers.IO) { ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
                withContext(Dispatchers.Main) { Toast.makeText(app, why, Toast.LENGTH_LONG).show() }
                return@launch
            }
            val saved = if (c.addresses.aside.value) R.string.backup_saved_without_some else R.string.saved
            val text = SettingsBackups.export(
                SettingsBackups.from(
                    addresses, settings, PulseAccent.enabled, PulseAccent.reduceTransparency,
                    BuildConfig.VERSION_NAME, OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                ),
            )
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
                }
            }.isSuccess
            if (!ok) withContext(Dispatchers.IO) { ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
            withContext(Dispatchers.Main) {
                Toast.makeText(app, if (ok) saved else R.string.couldnt_write, Toast.LENGTH_LONG).show()
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            // What the backup replaces is said first, so it has to be known.
            if (c.addresses.current() == null) {
                toast(R.string.backup_unreadable)
                return@launch
            }
            if (c.settings.saved() == null) {
                toast(R.string.settings_file_unreadable)
                return@launch
            }
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readSmall(context, uri) } ?: throw BackupFormatException(newer = false)
                SettingsBackups.parse(text)
            }
            result.onSuccess { pending = it }.onFailure { e ->
                toast(if (e is BackupFormatException && e.newer) R.string.backup_too_new else R.string.backup_not_valid)
            }
        }
    }

    Group(stringResource(R.string.backup_title), footer = stringResource(R.string.backup_footer)) {
        GroupRow(
            stringResource(R.string.backup_save),
            stringResource(R.string.backup_save_sub),
            icon = Icons.Outlined.FileDownload,
            onClick = { if (shut) toast(R.string.backup_unreadable) else { AppLock.expectReturn(); save.launch("binctrl-backup-${LocalDate.now()}.json") } },
        )
        GroupRow(
            stringResource(R.string.backup_restore),
            stringResource(R.string.backup_restore_sub),
            icon = Icons.Outlined.FileUpload,
            onClick = { if (shut) toast(R.string.backup_unreadable) else { AppLock.expectReturn(); open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) } },
        )
    }

    pending?.let { b ->
        CtrlAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    if (b.addresses.isEmpty()) stringResource(R.string.backup_restore_body_none, b.created?.take(10) ?: "?")
                    else stringResource(R.string.backup_restore_body, b.created?.take(10) ?: "?", b.addresses.size, c.addresses.all.value.list.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    val app = context.applicationContext
                    // In the app's scope, so leaving Settings straight away doesn't stop the restore halfway.
                    c.appScope.launch {
                        val removed = c.addresses.all.value.list.map { it.id }
                        val next = c.addresses.update { SettingsBackups.applyAddresses(it, b) }
                        if (next == null) {
                            withContext(Dispatchers.Main) { Toast.makeText(app, R.string.backup_unreadable, Toast.LENGTH_LONG).show() }
                            return@launch
                        }
                        removed.filter { id -> next.find(id) == null }.forEach { c.calendar.forget(it) }
                        val kept = c.settings.update(quiet = true) { SettingsBackups.apply(b.settings, it) }
                        withContext(Dispatchers.Main) {
                            b.settings.wallpaperColour?.let { PulseAccent.set(it) }
                            b.settings.reduceTransparency?.let { PulseAccent.changeReduceTransparency(it) }
                            Toast.makeText(app, if (kept) R.string.backup_restored else R.string.not_saved_settings, Toast.LENGTH_LONG).show()
                        }
                        next.current?.let { c.calendar.refresh(it, force = false) }
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
            guard = true,
        )
    }
}

private fun readSmall(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > SettingsBackups.MAX_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }
