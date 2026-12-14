package eu.rj.birthdays.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.rj.birthdays.backup.BackupManager
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.ThemeMode
import eu.rj.birthdays.data.daysUntil
import eu.rj.birthdays.notify.Reminders
import eu.rj.birthdays.ui.components.SectionCard
import eu.rj.birthdays.ui.components.rememberBreathingShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val settings by repo.settings.collectAsStateWithLifecycle()
    val entries by repo.entries.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupManager.Parsed?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    fun runBusy(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            runCatching { block() }.onFailure { toast("Fehler: ${it.message ?: it.javaClass.simpleName}") }
            busy = false
        }
    }

    val chooseAutoTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBusy {
            BackupManager.persistPermission(context, uri)
            val name = BackupManager.displayName(context, uri) ?: BackupManager.FILE_NAME
            repo.updateSettings { it.copy(autoBackupUri = uri.toString(), autoBackupName = "${BackupManager.providerLabel(uri)} · $name") }
            if (BackupManager.runAutoBackup(context)) toast("Auto-Backup eingerichtet ✅") else toast(repo.settings.value.lastBackupError ?: "Fehler")
        }
    }
    val exportOnce = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBusy { BackupManager.writeTo(context, uri); toast("Backup gespeichert ✅") }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBusy { pendingRestore = BackupManager.readParsed(context, uri) }
    }

    fun shareBackup() = runBusy {
        val file = withContext(Dispatchers.IO) {
            File(context.cacheDir, "share").apply { mkdirs() }.let { dir ->
                File(dir, BackupManager.FILE_NAME).apply { writeText(BackupManager.buildJson(context)) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Backup senden / in Drive speichern"))
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LargeFlexibleTopAppBar(title = { Text("Einstellungen") }, subtitle = { Text("Design, Erinnerungen & Backup") }, scrollBehavior = scrollBehavior) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { AppHeader(entries.size, entries.count { it.kind == Kind.HUMAN }, entries.count { it.kind.isAnimal }) }

            item {
                SectionCard("Backup & Sicherung", "☁️", action = { if (busy) LoadingIndicator(Modifier.size(36.dp)) }) {
                    val cs = MaterialTheme.colorScheme
                    Surface(shape = MaterialTheme.shapes.large, color = if (settings.autoBackupUri != null && settings.lastBackupError == null) cs.primaryContainer else cs.surfaceContainerHighest) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Automatisches Backup", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            if (settings.autoBackupUri == null) {
                                Text(
                                    "Wähle einmalig einen Speicherort – z. B. Google Drive. Danach wird jede Änderung automatisch dorthin gesichert. Keine Anmeldung oder API nötig.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            } else {
                                Text("📁 ${settings.autoBackupName ?: "Gewählter Speicherort"}", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (settings.lastBackupAt > 0) "Zuletzt gesichert: " + DateUtils.getRelativeTimeSpanString(settings.lastBackupAt) else "Noch nicht gesichert",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                settings.lastBackupError?.let { Text("⚠️ $it", style = MaterialTheme.typography.bodySmall, color = cs.error) }
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { chooseAutoTarget.launch(BackupManager.FILE_NAME) }) {
                                    Icon(Icons.Filled.CloudUpload, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                    Text(if (settings.autoBackupUri == null) "Speicherort wählen" else "Ändern")
                                }
                                if (settings.autoBackupUri != null) {
                                    FilledTonalButton(onClick = { runBusy { if (BackupManager.runAutoBackup(context)) toast("Gesichert ✅") } }) { Text("Jetzt sichern") }
                                    TextButton(onClick = { repo.updateSettings { it.copy(autoBackupUri = null, autoBackupName = null, lastBackupError = null) } }) { Text("Beenden") }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "💡 So geht's mit Google Drive: „Speicherort wählen“ → oben links ☰ → „Drive“ → Ordner wählen → Speichern.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    InfoLine("📥", "Kopie im Download-Ordner", if (Build.VERSION.SDK_INT >= 29) "Zusätzlich liegt immer eine aktuelle Sicherung unter Download/Jessys Geburtstage – auch nach einer Neuinstallation." else "Ab Android 10 verfügbar.")
                    InfoLine("🔐", "Android-Systembackup", "Die App ist für das automatische Google-Backup deines Handys freigegeben (Einstellungen → Google → Sicherung).")
                    Spacer(Modifier.height(12.dp))
                    Text("Manuell", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportOnce.launch("Geburtstage-${LocalDate.now()}.json") }) {
                            Icon(Icons.Filled.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Exportieren")
                        }
                        OutlinedButton(onClick = { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }) {
                            Icon(Icons.Filled.Upload, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Wiederherstellen")
                        }
                        OutlinedButton(onClick = ::shareBackup) {
                            Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Teilen")
                        }
                    }
                }
            }

            item {
                SectionCard("Design", "🎨") {
                    Text("Farbschema", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                        ThemeMode.entries.forEachIndexed { i, m ->
                            ToggleButton(
                                checked = settings.themeMode == m,
                                onCheckedChange = { repo.updateSettings { s -> s.copy(themeMode = m) } },
                                modifier = Modifier.weight(1f),
                                shapes = when (i) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    ThemeMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                            ) { Text(m.label) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (Build.VERSION.SDK_INT >= 31) {
                        SwitchRow("Material You", "Farben aus dem Hintergrundbild statt Jessy-Rosé", settings.dynamicColor) { v -> repo.updateSettings { it.copy(dynamicColor = v) } }
                    }
                    SwitchRow("Konfetti 🎉", "Feuerwerk an Geburtstagen", settings.confetti) { v -> repo.updateSettings { it.copy(confetti = v) } }
                }
            }

            item {
                SectionCard("Erinnerungen", "🔔") {
                    var hour by remember(settings.reminderHour) { mutableFloatStateOf(settings.reminderHour.toFloat()) }
                    Text("Benachrichtigen ab ${hour.toInt()}:00 Uhr", style = MaterialTheme.typography.bodyLarge)
                    Slider(
                        value = hour, onValueChange = { hour = it }, valueRange = 6f..22f, steps = 15,
                        onValueChangeFinished = { repo.updateSettings { it.copy(reminderHour = hour.toInt()) } },
                    )
                    val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        Text("⚠️ Benachrichtigungen sind nicht erlaubt.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val next = entries.minByOrNull { it.daysUntil() }
                            if (next == null) toast("Trag zuerst einen Geburtstag ein")
                            else Reminders.show(context, next, next.daysUntil(), force = true)
                        }) { Text("Test-Benachrichtigung") }
                        TextButton(onClick = {
                            context.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName))
                        }) { Text("System-Einstellungen") }
                    }
                }
            }

            item {
                Text(
                    "Mit 💖 gemacht für Jessy · Version ${runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    pendingRestore?.let { parsed ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            icon = { Text("📦", fontSize = 28.sp) },
            title = { Text("Backup wiederherstellen?") },
            text = {
                Text("Das Backup enthält ${parsed.entries.size} Einträge${parsed.exportedAt?.let { " (vom ${it.take(10)})" } ?: ""}.\n\n„Zusammenführen“ behält deine aktuellen Einträge und ergänzt sie. „Ersetzen“ überschreibt alles.")
            },
            confirmButton = {
                TextButton(onClick = { pendingRestore = null; runBusy { BackupManager.restore(context, parsed, merge = true); toast("Zusammengeführt ✅") } }) { Text("Zusammenführen") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null; runBusy { BackupManager.restore(context, parsed, merge = false); toast("Wiederhergestellt ✅") } }) {
                    Text("Ersetzen", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@Composable
private fun AppHeader(total: Int, humans: Int, animals: Int) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            val shape = rememberBreathingShape(MaterialShapes.Cookie9Sided, MaterialShapes.Heart, 3000)
            Box(Modifier.size(76.dp).clip(shape).background(cs.primary), contentAlignment = Alignment.Center) { Text("🎂", fontSize = 34.sp) }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Jessys Geburtstage", style = MaterialTheme.typography.titleLarge, color = cs.onPrimaryContainer)
                Text("$total Einträge · $humans Menschen · $animals Tiere", style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun InfoLine(emoji: String, title: String, text: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Box(Modifier.size(36.dp).clip(MaterialShapes.Cookie4Sided.toShape()).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 17.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
