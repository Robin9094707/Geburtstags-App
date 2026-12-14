package eu.rj.birthdays.backup

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import eu.rj.birthdays.data.Codec
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Backups ganz ohne Cloud-API:
 *  1. Auto-Backup in eine selbst gewählte Datei über das Android-Dateisystem (z. B. Google Drive, OneDrive, Nextcloud, lokal).
 *  2. Automatische Kopie im öffentlichen Download-Ordner (überlebt eine Deinstallation).
 *  3. Android-Systembackup in das Google-Konto (allowBackup + Regeln im Manifest).
 *  4. Manueller Export / Import / Teilen.
 */
object BackupManager {
    const val FILE_NAME = "Jessys-Geburtstage-Backup.json"
    private const val DOWNLOAD_DIR = "Jessys Geburtstage"
    private const val FORMAT = "jessys-geburtstage"

    fun buildJson(context: Context): String {
        val repo = Repository.get(context)
        val entries = repo.entries.value
        val photos = JSONObject()
        entries.forEach { e ->
            repo.photo(e.photoFile)?.let { f -> photos.put(f.name, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)) }
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", 2)
            .put("exportedAt", Instant.now().toString())
            .put("count", entries.size)
            .put("entries", Codec.entriesToJson(entries))
            .put("photos", photos)
            .toString()
    }

    data class Parsed(val entries: List<Entry>, val photos: Map<String, ByteArray>, val exportedAt: String?)

    fun parse(text: String): Parsed {
        val o = JSONObject(text)
        require(o.optString("format") == FORMAT || o.has("entries")) { "Keine gültige Backup-Datei" }
        val entries = Codec.entriesFromJson(o.getJSONArray("entries"))
        val photosObj = o.optJSONObject("photos") ?: JSONObject()
        val photos = buildMap {
            photosObj.keys().forEach { k -> runCatching { put(k, Base64.decode(photosObj.getString(k), Base64.DEFAULT)) } }
        }
        return Parsed(entries, photos, o.optString("exportedAt").ifBlank { null })
    }

    suspend fun readParsed(context: Context, uri: Uri): Parsed = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
            ?: error("Datei konnte nicht gelesen werden")
        parse(text)
    }

    /** Spielt ein Backup ein. [merge] = vorhandene Einträge behalten und nur ergänzen/aktualisieren. */
    suspend fun restore(context: Context, parsed: Parsed, merge: Boolean) = withContext(Dispatchers.IO) {
        val repo = Repository.get(context)
        parsed.photos.forEach { (name, bytes) -> repo.writePhoto(name, bytes) }
        val result = if (merge) {
            val incoming = parsed.entries.associateBy { it.id }
            repo.entries.value.filterNot { it.id in incoming } + parsed.entries
        } else parsed.entries
        repo.replaceAll(result)
        if (!merge) repo.cleanupOrphanPhotos()
    }

    suspend fun writeTo(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val bytes = buildJson(context).toByteArray()
        val resolver = context.contentResolver
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "w")
            ?: error("Speicherort nicht erreichbar")
        stream.use { it.write(bytes) }
    }

    /** Legt eine Kopie unter Download/Jessys Geburtstage/ ab (Android 10+ ohne Berechtigung). */
    suspend fun writeDownloadsCopy(context: Context) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relPath = Environment.DIRECTORY_DOWNLOADS + "/" + DOWNLOAD_DIR + "/"
        val existing = resolver.query(
            collection, arrayOf(MediaStore.Downloads._ID),
            "${MediaStore.Downloads.DISPLAY_NAME}=? AND ${MediaStore.Downloads.RELATIVE_PATH}=?",
            arrayOf(FILE_NAME, relPath), null,
        )?.use { c -> if (c.moveToFirst()) android.content.ContentUris.withAppendedId(collection, c.getLong(0)) else null }
        val target = existing ?: resolver.insert(collection, ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
        }) ?: return@withContext
        writeTo(context, target)
    }

    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun providerLabel(uri: Uri): String = when {
        uri.authority?.contains("google.android.apps.docs") == true -> "Google Drive"
        uri.authority?.contains("onedrive") == true -> "OneDrive"
        uri.authority?.contains("dropbox") == true -> "Dropbox"
        uri.authority?.contains("nextcloud") == true -> "Nextcloud"
        uri.authority?.contains("externalstorage") == true -> "Gerätespeicher"
        uri.authority?.contains("downloads") == true -> "Downloads"
        else -> uri.authority ?: "Speicherort"
    }

    fun persistPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    /** Führt alle automatischen Sicherungen aus und merkt sich Ergebnis/Zeitpunkt. */
    suspend fun runAutoBackup(context: Context): Boolean {
        val repo = Repository.get(context)
        val settings = repo.settings.value
        var error: String? = null
        runCatching { writeDownloadsCopy(context) }
        settings.autoBackupUri?.let { uriString ->
            runCatching { writeTo(context, Uri.parse(uriString)) }.onFailure {
                error = "Auto-Backup fehlgeschlagen: ${it.message ?: it.javaClass.simpleName}"
            }
        }
        repo.updateSettings { it.copy(lastBackupAt = if (error == null) System.currentTimeMillis() else it.lastBackupAt, lastBackupError = error) }
        return error == null
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (BackupManager.runAutoBackup(applicationContext) || runAttemptCount >= 3) Result.success() else Result.retry()
}

object BackupScheduler {
    private const val ON_CHANGE = "backup_on_change"
    private const val DAILY = "backup_daily"

    fun onDataChanged(context: Context) {
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(5, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ON_CHANGE, ExistingWorkPolicy.REPLACE, request)
    }

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
