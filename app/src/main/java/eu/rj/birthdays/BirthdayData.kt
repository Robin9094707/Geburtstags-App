package eu.rj.birthdays

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class BirthdayKind { HUMAN, CAT }

data class BirthdayEntry(
    val id: String = UUID.randomUUID().toString(),
    val kind: BirthdayKind = BirthdayKind.HUMAN,
    val name: String = "",
    val birthDate: String = LocalDate.now().toString(),
    val photoUri: String = "",
    val relationship: String = "",
    val notes: String = "",
    val giftIdeas: String = "",
    val favoriteThings: String = "",
    val phoneOrContact: String = "",
    val reminderDays: List<Int> = listOf(0, 1, 7),
    val breed: String = "",
    val weightKg: String = "",
    val color: String = "",
    val sex: String = "",
    val favoriteFood: String = "",
    val allergies: String = "",
    val vet: String = "",
    val microchip: String = "",
    val adoptionDate: String = ""
)

class BirthdayStore(context: Context) {
    private val prefs = context.getSharedPreferences("birthdays", Context.MODE_PRIVATE)

    fun load(): List<BirthdayEntry> = runCatching {
        val array = JSONArray(prefs.getString("entries", "[]"))
        List(array.length()) { i -> array.getJSONObject(i).toEntry() }
    }.getOrElse { emptyList() }

    fun save(entries: List<BirthdayEntry>) {
        val array = JSONArray()
        entries.forEach { array.put(it.toJson()) }
        prefs.edit().putString("entries", array.toString()).apply()
    }

    private fun BirthdayEntry.toJson() = JSONObject().apply {
        put("id", id); put("kind", kind.name); put("name", name); put("birthDate", birthDate)
        put("photoUri", photoUri); put("relationship", relationship); put("notes", notes)
        put("giftIdeas", giftIdeas); put("favoriteThings", favoriteThings); put("phoneOrContact", phoneOrContact)
        put("reminderDays", JSONArray(reminderDays)); put("breed", breed); put("weightKg", weightKg)
        put("color", color); put("sex", sex); put("favoriteFood", favoriteFood); put("allergies", allergies)
        put("vet", vet); put("microchip", microchip); put("adoptionDate", adoptionDate)
    }

    private fun JSONObject.toEntry(): BirthdayEntry {
        val reminders = optJSONArray("reminderDays") ?: JSONArray("[0,1,7]")
        return BirthdayEntry(
            id = optString("id", UUID.randomUUID().toString()),
            kind = runCatching { BirthdayKind.valueOf(optString("kind", "HUMAN")) }.getOrDefault(BirthdayKind.HUMAN),
            name = optString("name"), birthDate = optString("birthDate", LocalDate.now().toString()),
            photoUri = optString("photoUri"), relationship = optString("relationship"), notes = optString("notes"),
            giftIdeas = optString("giftIdeas"), favoriteThings = optString("favoriteThings"), phoneOrContact = optString("phoneOrContact"),
            reminderDays = List(reminders.length()) { reminders.optInt(it) }.distinct().sorted(),
            breed = optString("breed"), weightKg = optString("weightKg"), color = optString("color"), sex = optString("sex"),
            favoriteFood = optString("favoriteFood"), allergies = optString("allergies"), vet = optString("vet"),
            microchip = optString("microchip"), adoptionDate = optString("adoptionDate")
        )
    }
}

fun birthDate(entry: BirthdayEntry): LocalDate = runCatching { LocalDate.parse(entry.birthDate) }.getOrElse { LocalDate.now() }

fun nextBirthday(date: LocalDate, today: LocalDate = LocalDate.now()): LocalDate {
    var next = date.withYear(today.year)
    if (next.isBefore(today)) next = next.plusYears(1)
    return next
}

fun daysUntil(entry: BirthdayEntry): Long = ChronoUnit.DAYS.between(LocalDate.now(), nextBirthday(birthDate(entry)))
fun ageOnNextBirthday(entry: BirthdayEntry): Int = nextBirthday(birthDate(entry)).year - birthDate(entry).year

fun catHumanYears(catYears: Int): Int = when {
    catYears <= 0 -> 0
    catYears == 1 -> 15
    catYears == 2 -> 24
    else -> 24 + (catYears - 2) * 4
}

fun zodiac(date: LocalDate): String {
    val md = date.monthValue * 100 + date.dayOfMonth
    return when (md) {
        in 321..419 -> "♈ Widder"
        in 420..520 -> "♉ Stier"
        in 521..620 -> "♊ Zwillinge"
        in 621..722 -> "♋ Krebs"
        in 723..822 -> "♌ Löwe"
        in 823..922 -> "♍ Jungfrau"
        in 923..1022 -> "♎ Waage"
        in 1023..1121 -> "♏ Skorpion"
        in 1122..1221 -> "♐ Schütze"
        else -> if (md >= 1222 || md <= 119) "♑ Steinbock" else if (md <= 218) "♒ Wassermann" else "♓ Fische"
    }
}
