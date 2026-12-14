package eu.rj.birthdays.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import eu.rj.birthdays.backup.BackupScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Zentrale Datenquelle: Einträge als JSON-Datei, Einstellungen in SharedPreferences, Fotos im App-Speicher. */
class Repository private constructor(private val context: Context) {

    private val file = File(context.filesDir, "birthdays.json")
    private val photoDir = File(context.filesDir, "photos").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    init {
        if (!file.exists() && _entries.value.isNotEmpty()) persist()
    }

    fun entry(id: String): Entry? = _entries.value.firstOrNull { it.id == id }

    fun upsert(entry: Entry) {
        _entries.update { list ->
            if (list.any { it.id == entry.id }) list.map { if (it.id == entry.id) entry else it } else list + entry
        }
        persist()
    }

    fun delete(id: String) {
        val removed = entry(id)
        _entries.update { list -> list.filterNot { it.id == id } }
        removed?.photoFile?.let { File(photoDir, it).delete() }
        persist()
    }

    fun replaceAll(entries: List<Entry>) {
        _entries.value = entries
        persist()
    }

    fun updateSettings(block: (Settings) -> Settings) {
        _settings.update(block)
        saveSettings(_settings.value)
    }

    private fun persist() {
        val json = Codec.entriesToJson(_entries.value).toString()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json)
        tmp.renameTo(file)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putLong("dataChangedAt", System.currentTimeMillis()).apply()
        BackupScheduler.onDataChanged(context)
    }

    private fun loadEntries(): List<Entry> {
        if (file.exists()) {
            return runCatching { Codec.entriesFromJson(JSONArray(file.readText())) }.getOrElse { emptyList() }
        }
        return migrateLegacy()
    }

    /** Übernimmt Daten der alten App-Version (SharedPreferences "birthdays"). */
    private fun migrateLegacy(): List<Entry> {
        val legacy = context.getSharedPreferences("birthdays", Context.MODE_PRIVATE).getString("entries", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(legacy)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Entry(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    kind = if (o.optString("kind") == "CAT") Kind.CAT else Kind.HUMAN,
                    name = o.optString("name"),
                    birthDate = runCatching { LocalDate.parse(o.optString("birthDate")) }.getOrElse { LocalDate.now() },
                    relationship = o.optString("relationship"),
                    notes = o.optString("notes"),
                    favoriteThings = o.optString("favoriteThings"),
                    phone = o.optString("phoneOrContact"),
                    gifts = o.optString("giftIdeas").split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }.map { GiftIdea(text = it) },
                    breed = o.optString("breed"), color = o.optString("color"),
                    favoriteFood = o.optString("favoriteFood"), allergies = o.optString("allergies"),
                    vet = o.optString("vet"), microchip = o.optString("microchip"),
                    gotchaDate = runCatching { LocalDate.parse(o.optString("adoptionDate")) }.getOrNull(),
                    measurements = o.optString("weightKg").replace(',', '.').toDoubleOrNull()?.let { listOf(Measurement(weightKg = it)) } ?: emptyList(),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun loadSettings() = Settings(
        dynamicColor = prefs.getBoolean("dynamicColor", false),
        themeMode = runCatching { ThemeMode.valueOf(prefs.getString("themeMode", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
        reminderHour = prefs.getInt("reminderHour", 9),
        autoBackupUri = prefs.getString("autoBackupUri", null),
        autoBackupName = prefs.getString("autoBackupName", null),
        lastBackupAt = prefs.getLong("lastBackupAt", 0L),
        lastBackupError = prefs.getString("lastBackupError", null),
        confetti = prefs.getBoolean("confetti", true),
    )

    private fun saveSettings(s: Settings) {
        prefs.edit()
            .putBoolean("dynamicColor", s.dynamicColor)
            .putString("themeMode", s.themeMode.name)
            .putInt("reminderHour", s.reminderHour)
            .putString("autoBackupUri", s.autoBackupUri)
            .putString("autoBackupName", s.autoBackupName)
            .putLong("lastBackupAt", s.lastBackupAt)
            .putString("lastBackupError", s.lastBackupError)
            .putBoolean("confetti", s.confetti)
            .apply()
    }

    /** Liest Einstellungen neu (z. B. nachdem der Backup-Worker etwas geschrieben hat). */
    fun reloadSettings() { _settings.value = loadSettings() }

    // ------------------------------------------------------------------ Fotos

    fun photo(name: String?): File? = name?.let { File(photoDir, it) }?.takeIf { it.exists() }

    /** Kopiert ein ausgewähltes Bild verkleinert und richtig gedreht in den App-Speicher. */
    suspend fun importPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 900 && bounds.outHeight / (sample * 2) >= 900) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null
            val rotation = resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
            val rotated = if (rotation != 0) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
            } else decoded
            val name = "p_${UUID.randomUUID()}.jpg"
            File(photoDir, name).outputStream().use { rotated.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            name
        }.getOrNull()
    }

    fun deletePhotoFile(name: String?) { name?.let { File(photoDir, it).delete() } }

    fun writePhoto(name: String, bytes: ByteArray) { File(photoDir, name).writeBytes(bytes) }

    fun cleanupOrphanPhotos() {
        val used = _entries.value.mapNotNull { it.photoFile }.toSet()
        photoDir.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository =
            instance ?: synchronized(this) { instance ?: Repository(context.applicationContext).also { instance = it } }
    }
}

/** JSON-Kodierung der Einträge – wird für Speicherung und Backup verwendet. */
object Codec {
    fun entriesToJson(entries: List<Entry>) = JSONArray().apply { entries.forEach { put(entryToJson(it)) } }

    fun entriesFromJson(arr: JSONArray): List<Entry> = List(arr.length()) { entryFromJson(arr.getJSONObject(it)) }

    fun entryToJson(e: Entry) = JSONObject().apply {
        put("id", e.id); put("kind", e.kind.name); put("name", e.name); put("nickname", e.nickname)
        put("birthDate", e.birthDate.toString()); put("yearKnown", e.yearKnown)
        put("photoFile", e.photoFile ?: ""); put("favorite", e.favorite); put("accent", e.accent)
        put("circle", e.circle.name); put("relationship", e.relationship); put("phone", e.phone)
        put("petType", e.petType.name); put("species", e.species); put("dogSize", e.dogSize.name)
        put("breed", e.breed); put("color", e.color); put("sex", e.sex.name); put("neutered", e.neutered)
        put("gotchaDate", e.gotchaDate?.toString() ?: ""); put("microchip", e.microchip); put("vet", e.vet)
        put("favoriteFood", e.favoriteFood); put("allergies", e.allergies); put("indoor", e.indoor)
        put("favoriteThings", e.favoriteThings); put("notes", e.notes)
        put("gifts", JSONArray().apply { e.gifts.forEach { g -> put(JSONObject().put("id", g.id).put("text", g.text).put("done", g.done)) } })
        put("measurements", JSONArray().apply {
            e.measurements.forEach { m ->
                put(JSONObject().put("id", m.id).put("date", m.date.toString())
                    .put("weightKg", m.weightKg ?: JSONObject.NULL).put("heightCm", m.heightCm ?: JSONObject.NULL).put("note", m.note))
            }
        })
        put("reminderDays", JSONArray(e.reminderDays.sorted()))
        put("createdAt", e.createdAt)
    }

    private inline fun <reified T : Enum<T>> JSONObject.enum(key: String, default: T): T =
        runCatching { enumValueOf<T>(optString(key)) }.getOrDefault(default)

    private fun JSONObject.date(key: String): LocalDate? = optString(key).takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key) || !has(key)) null else optDouble(key).takeIf { !it.isNaN() }

    fun entryFromJson(o: JSONObject): Entry {
        val gifts = o.optJSONArray("gifts") ?: JSONArray()
        val ms = o.optJSONArray("measurements") ?: JSONArray()
        val rd = o.optJSONArray("reminderDays")
        return Entry(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            kind = o.enum("kind", Kind.HUMAN),
            name = o.optString("name"), nickname = o.optString("nickname"),
            birthDate = o.date("birthDate") ?: LocalDate.now(),
            yearKnown = o.optBoolean("yearKnown", true),
            photoFile = o.optString("photoFile").ifBlank { null },
            favorite = o.optBoolean("favorite"), accent = o.optInt("accent"),
            circle = o.enum("circle", Circle.FRIEND), relationship = o.optString("relationship"), phone = o.optString("phone"),
            petType = o.enum("petType", PetType.OTHER), species = o.optString("species"), dogSize = o.enum("dogSize", DogSize.MEDIUM),
            breed = o.optString("breed"), color = o.optString("color"), sex = o.enum("sex", Sex.UNKNOWN), neutered = o.optBoolean("neutered"),
            gotchaDate = o.date("gotchaDate"), microchip = o.optString("microchip"), vet = o.optString("vet"),
            favoriteFood = o.optString("favoriteFood"), allergies = o.optString("allergies"), indoor = o.optBoolean("indoor", true),
            favoriteThings = o.optString("favoriteThings"), notes = o.optString("notes"),
            gifts = List(gifts.length()) { i -> gifts.getJSONObject(i).let { GiftIdea(it.optString("id").ifBlank { UUID.randomUUID().toString() }, it.optString("text"), it.optBoolean("done")) } },
            measurements = List(ms.length()) { i ->
                ms.getJSONObject(i).let {
                    Measurement(it.optString("id").ifBlank { UUID.randomUUID().toString() }, it.date("date") ?: LocalDate.now(),
                        it.doubleOrNull("weightKg"), it.doubleOrNull("heightCm"), it.optString("note"))
                }
            },
            reminderDays = if (rd == null) setOf(0, 1, 7) else List(rd.length()) { rd.optInt(it) }.toSet(),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }
}
