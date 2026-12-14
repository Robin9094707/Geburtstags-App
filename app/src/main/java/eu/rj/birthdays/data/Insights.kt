package eu.rj.birthdays.data

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

val GERMAN: Locale = Locale.GERMANY
val dateLong: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM yyyy", GERMAN)
val dateNoYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM", GERMAN)
val dateShort: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", GERMAN)
val dateWeekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d. MMMM", GERMAN)
val dateWeekdayShort: DateTimeFormatter = DateTimeFormatter.ofPattern("EE, d. MMM", GERMAN)

fun formatNumber(n: Long): String = NumberFormat.getIntegerInstance(GERMAN).format(n)
fun formatDecimal(d: Double, digits: Int = 1): String =
    NumberFormat.getNumberInstance(GERMAN).apply { maximumFractionDigits = digits; minimumFractionDigits = 0 }.format(d)

fun Month.german(): String = getDisplayName(TextStyle.FULL_STANDALONE, GERMAN)
fun DayOfWeek.german(): String = getDisplayName(TextStyle.FULL, GERMAN)

/** Nächster Geburtstag (heute zählt als „nächster“). 29. Februar → 28. Februar in Nicht-Schaltjahren. */
fun nextOccurrence(date: LocalDate, today: LocalDate = LocalDate.now()): LocalDate {
    var next = date.withYear(today.year)
    if (next.isBefore(today)) next = date.withYear(today.year + 1)
    return next
}

fun Entry.nextBirthday(today: LocalDate = LocalDate.now()) = nextOccurrence(birthDate, today)
fun Entry.daysUntil(today: LocalDate = LocalDate.now()): Int = ChronoUnit.DAYS.between(today, nextBirthday(today)).toInt()
fun Entry.isBirthdayToday(today: LocalDate = LocalDate.now()) = daysUntil(today) == 0

/** Alter, das am nächsten Geburtstag erreicht wird (null, wenn Geburtsjahr unbekannt). */
fun Entry.turning(today: LocalDate = LocalDate.now()): Int? =
    if (!yearKnown) null else nextBirthday(today).year - birthDate.year

fun Entry.age(today: LocalDate = LocalDate.now()): Period = Period.between(birthDate, today)
fun Entry.ageYearsExact(today: LocalDate = LocalDate.now()): Double =
    ChronoUnit.DAYS.between(birthDate, today) / 365.2425

fun Entry.ageText(today: LocalDate = LocalDate.now()): String {
    if (!yearKnown) return "Alter unbekannt"
    val p = age(today)
    return when {
        p.isNegative -> "Noch nicht geboren"
        p.years == 0 && p.months == 0 -> "${p.days} ${if (p.days == 1) "Tag" else "Tage"}"
        p.years == 0 -> "${p.months} ${if (p.months == 1) "Monat" else "Monate"}"
        p.years < 3 && p.months > 0 -> "${p.years} ${if (p.years == 1) "Jahr" else "Jahre"}, ${p.months} Mon."
        else -> "${p.years} Jahre"
    }
}

fun countdownText(days: Int): String = when (days) {
    0 -> "Heute! 🎉"
    1 -> "Morgen"
    2 -> "Übermorgen"
    else -> "in $days Tagen"
}

// ---------------------------------------------------------------- Menschenjahre

/** Menschenjahre nach gängigen tierärztlichen Faustformeln (AAHA / AVMA). */
fun Entry.humanYears(today: LocalDate = LocalDate.now()): Double? {
    if (!yearKnown || kind == Kind.HUMAN) return null
    val a = ageYearsExact(today).coerceAtLeast(0.0)
    return when (kind) {
        Kind.CAT -> when {
            a < 1 -> a * 15
            a < 2 -> 15 + (a - 1) * 9
            else -> 24 + (a - 2) * 4
        }
        Kind.DOG -> {
            val perYear = when (dogSize) { DogSize.SMALL -> 4.3; DogSize.MEDIUM -> 5.0; DogSize.LARGE -> 6.0; DogSize.GIANT -> 7.5 }
            when {
                a < 1 -> a * 15
                a < 2 -> 15 + (a - 1) * 9
                else -> 24 + (a - 2) * perYear
            }
        }
        Kind.PET -> a * (80.0 / petType.lifespanYears)
        Kind.HUMAN -> null
    }
}

data class LifeStage(val emoji: String, val title: String, val description: String)

fun Entry.lifeStage(today: LocalDate = LocalDate.now()): LifeStage? {
    if (!yearKnown) return null
    val a = ageYearsExact(today)
    return when (kind) {
        Kind.CAT -> when {
            a < 0.5 -> LifeStage("🍼", "Kitten", "Verspielt, neugierig und voller Energie")
            a < 2 -> LifeStage("🧶", "Junior", "Wird erwachsen – Teenager-Phase mit viel Unsinn im Kopf")
            a < 7 -> LifeStage("✨", "In den besten Jahren", "Fit, selbstbewusst und topfit")
            a < 11 -> LifeStage("🌿", "Reife Katze", "Ruhiger, genießt Routinen – Gewicht im Blick behalten")
            a < 15 -> LifeStage("🛋️", "Seniorin", "Weise Samtpfote – regelmäßige Check-ups beim Tierarzt")
            else -> LifeStage("👑", "Super-Seniorin", "Eine echte Legende – jeder Tag ist ein Geschenk")
        }
        Kind.DOG -> {
            val senior = when (dogSize) { DogSize.SMALL -> 10.0; DogSize.MEDIUM -> 8.0; DogSize.LARGE -> 7.0; DogSize.GIANT -> 6.0 }
            when {
                a < 1 -> LifeStage("🍼", "Welpe", "Alles ist neu und aufregend")
                a < 2 -> LifeStage("🎾", "Junghund", "Pubertät auf vier Pfoten")
                a < senior -> LifeStage("💪", "Erwachsen", "In der Blüte des Hundelebens")
                else -> LifeStage("🦴", "Senior", "Gemütlicher unterwegs, voller Liebe")
            }
        }
        Kind.PET -> {
            val ratio = a / petType.lifespanYears
            when {
                ratio < 0.12 -> LifeStage("🍼", "Jungtier", "Klein und neugierig")
                ratio < 0.6 -> LifeStage("✨", "Erwachsen", "Mitten im Leben")
                else -> LifeStage("🌙", "Senior", "Ein erfahrenes Tier mit viel Charakter")
            }
        }
        Kind.HUMAN -> when {
            a < 1 -> LifeStage("👶", "Baby", "Das allererste Lebensjahr")
            a < 3 -> LifeStage("🧸", "Kleinkind", "Entdeckt die Welt")
            a < 13 -> LifeStage("🎒", "Kind", "Schulzeit & Abenteuer")
            a < 18 -> LifeStage("🎧", "Teenager", "Wilde Jahre")
            a < 30 -> LifeStage("🚀", "Junge Erwachsene", "Die Welt steht offen")
            a < 50 -> LifeStage("🌟", "Mitten im Leben", "Erfahren und voller Pläne")
            a < 67 -> LifeStage("🍷", "Best Ager", "Gelassen und lebensklug")
            else -> LifeStage("🌅", "Goldene Jahre", "Ein reiches Leben voller Geschichten")
        }
    }
}

// ---------------------------------------------------------------- Sternzeichen

data class Zodiac(
    val symbol: String, val name: String, val element: String, val planet: String,
    val from: String, val to: String, val traits: String,
)

private val ZODIACS = listOf(
    Zodiac("♑", "Steinbock", "Erde", "Saturn", "22.12.", "19.01.", "ehrgeizig, zuverlässig, geduldig"),
    Zodiac("♒", "Wassermann", "Luft", "Uranus", "20.01.", "18.02.", "originell, freiheitsliebend, humorvoll"),
    Zodiac("♓", "Fische", "Wasser", "Neptun", "19.02.", "20.03.", "einfühlsam, verträumt, kreativ"),
    Zodiac("♈", "Widder", "Feuer", "Mars", "21.03.", "19.04.", "mutig, energiegeladen, spontan"),
    Zodiac("♉", "Stier", "Erde", "Venus", "20.04.", "20.05.", "genussvoll, treu, beständig"),
    Zodiac("♊", "Zwillinge", "Luft", "Merkur", "21.05.", "20.06.", "neugierig, gesprächig, vielseitig"),
    Zodiac("♋", "Krebs", "Wasser", "Mond", "21.06.", "22.07.", "fürsorglich, gefühlvoll, häuslich"),
    Zodiac("♌", "Löwe", "Feuer", "Sonne", "23.07.", "22.08.", "selbstbewusst, großzügig, strahlend"),
    Zodiac("♍", "Jungfrau", "Erde", "Merkur", "23.08.", "22.09.", "ordentlich, hilfsbereit, analytisch"),
    Zodiac("♎", "Waage", "Luft", "Venus", "23.09.", "22.10.", "harmonisch, charmant, gerecht"),
    Zodiac("♏", "Skorpion", "Wasser", "Pluto", "23.10.", "21.11.", "leidenschaftlich, loyal, intensiv"),
    Zodiac("♐", "Schütze", "Feuer", "Jupiter", "22.11.", "21.12.", "optimistisch, abenteuerlustig, ehrlich"),
)

fun zodiacOf(date: LocalDate): Zodiac {
    val md = date.monthValue * 100 + date.dayOfMonth
    return when {
        md >= 1222 || md <= 119 -> ZODIACS[0]
        md <= 218 -> ZODIACS[1]
        md <= 320 -> ZODIACS[2]
        md <= 419 -> ZODIACS[3]
        md <= 520 -> ZODIACS[4]
        md <= 620 -> ZODIACS[5]
        md <= 722 -> ZODIACS[6]
        md <= 822 -> ZODIACS[7]
        md <= 922 -> ZODIACS[8]
        md <= 1022 -> ZODIACS[9]
        md <= 1121 -> ZODIACS[10]
        else -> ZODIACS[11]
    }
}

val elementEmoji = mapOf("Feuer" to "🔥", "Erde" to "🌍", "Luft" to "💨", "Wasser" to "💧")

data class ChineseZodiac(val emoji: String, val animal: String, val element: String, val traits: String)

private val CHINESE = listOf(
    ChineseZodiac("🐀", "Ratte", "", "clever, charmant, anpassungsfähig"),
    ChineseZodiac("🐂", "Büffel", "", "fleißig, stark, verlässlich"),
    ChineseZodiac("🐅", "Tiger", "", "mutig, leidenschaftlich, wild"),
    ChineseZodiac("🐇", "Hase", "", "sanft, elegant, diplomatisch"),
    ChineseZodiac("🐉", "Drache", "", "kraftvoll, glücksbringend, charismatisch"),
    ChineseZodiac("🐍", "Schlange", "", "weise, geheimnisvoll, intuitiv"),
    ChineseZodiac("🐎", "Pferd", "", "frei, lebhaft, abenteuerlustig"),
    ChineseZodiac("🐐", "Ziege", "", "kreativ, sanftmütig, künstlerisch"),
    ChineseZodiac("🐒", "Affe", "", "witzig, schlau, verspielt"),
    ChineseZodiac("🐓", "Hahn", "", "fleißig, ehrlich, selbstbewusst"),
    ChineseZodiac("🐕", "Hund", "", "treu, ehrlich, beschützend"),
    ChineseZodiac("🐖", "Schwein", "", "großherzig, genießerisch, gutmütig"),
)

/** Chinesisches Tierkreiszeichen (Jahreswechsel vereinfacht zum Frühlingsanfang am 4. Februar). */
fun chineseZodiacOf(date: LocalDate): ChineseZodiac {
    val year = if (date.monthValue == 1 || (date.monthValue == 2 && date.dayOfMonth < 4)) date.year - 1 else date.year
    val idx = Math.floorMod(year - 1900, 12)
    val element = when (Math.floorMod(year, 10)) { 0, 1 -> "Metall"; 2, 3 -> "Wasser"; 4, 5 -> "Holz"; 6, 7 -> "Feuer"; else -> "Erde" }
    return CHINESE[idx].copy(element = element)
}

data class Birthstone(val stone: String, val meaning: String)

fun birthstoneOf(month: Month): Birthstone = when (month) {
    Month.JANUARY -> Birthstone("Granat", "Treue & Freundschaft")
    Month.FEBRUARY -> Birthstone("Amethyst", "Ruhe & Klarheit")
    Month.MARCH -> Birthstone("Aquamarin", "Mut & Gelassenheit")
    Month.APRIL -> Birthstone("Diamant", "Stärke & ewige Liebe")
    Month.MAY -> Birthstone("Smaragd", "Hoffnung & Neubeginn")
    Month.JUNE -> Birthstone("Perle", "Reinheit & Weisheit")
    Month.JULY -> Birthstone("Rubin", "Leidenschaft & Lebensfreude")
    Month.AUGUST -> Birthstone("Peridot", "Glück & Zuversicht")
    Month.SEPTEMBER -> Birthstone("Saphir", "Wahrheit & Treue")
    Month.OCTOBER -> Birthstone("Opal", "Kreativität & Fantasie")
    Month.NOVEMBER -> Birthstone("Topas", "Freundschaft & Wärme")
    Month.DECEMBER -> Birthstone("Türkis", "Schutz & Glück")
}

fun birthFlowerOf(month: Month): String = when (month) {
    Month.JANUARY -> "Nelke 🌸"
    Month.FEBRUARY -> "Veilchen 💜"
    Month.MARCH -> "Narzisse 🌼"
    Month.APRIL -> "Gänseblümchen 🌼"
    Month.MAY -> "Maiglöckchen 🤍"
    Month.JUNE -> "Rose 🌹"
    Month.JULY -> "Rittersporn 💙"
    Month.AUGUST -> "Gladiole 🌺"
    Month.SEPTEMBER -> "Aster 🪻"
    Month.OCTOBER -> "Ringelblume 🧡"
    Month.NOVEMBER -> "Chrysantheme 🏵️"
    Month.DECEMBER -> "Christrose ❄️"
}

fun seasonOf(date: LocalDate): String = when (date.monthValue) {
    3, 4, 5 -> "Frühlingskind 🌷"
    6, 7, 8 -> "Sommerkind ☀️"
    9, 10, 11 -> "Herbstkind 🍂"
    else -> "Winterkind ❄️"
}

fun generationOf(year: Int): String? = when (year) {
    in 0..1927 -> "Greatest Generation"
    in 1928..1945 -> "Stille Generation"
    in 1946..1964 -> "Babyboomer"
    in 1965..1980 -> "Generation X"
    in 1981..1996 -> "Millennials (Gen Y)"
    in 1997..2012 -> "Generation Z"
    in 2013..2024 -> "Generation Alpha"
    else -> "Generation Beta"
}

/** Mondphase am Geburtstag – astronomische Näherung über den synodischen Monat. */
fun moonPhaseOf(date: LocalDate): Pair<String, String> {
    val reference = LocalDate.of(2000, 1, 6) // Neumond
    val days = ChronoUnit.DAYS.between(reference, date) + 0.5
    val synodic = 29.530588853
    val phase = ((days % synodic) + synodic) % synodic / synodic
    val idx = floor(phase * 8 + 0.5).toInt() % 8
    return listOf(
        "🌑" to "Neumond", "🌒" to "Zunehmende Sichel", "🌓" to "Erstes Viertel", "🌔" to "Zunehmender Mond",
        "🌕" to "Vollmond", "🌖" to "Abnehmender Mond", "🌗" to "Letztes Viertel", "🌘" to "Abnehmende Sichel",
    )[idx]
}

// ---------------------------------------------------------------- Fakten-Sammlung

data class Fact(val emoji: String, val label: String, val value: String, val detail: String? = null)

fun Entry.facts(today: LocalDate = LocalDate.now()): List<Fact> {
    val list = mutableListOf<Fact>()
    val z = zodiacOf(birthDate)
    list += Fact(z.symbol, "Sternzeichen", z.name, "${elementEmoji[z.element]} ${z.element} · ${z.planet} · ${z.traits}")
    if (yearKnown) {
        val c = chineseZodiacOf(birthDate)
        list += Fact(c.emoji, "Chinesisches Zeichen", c.animal, "${c.element} · ${c.traits}")
    }
    humanYears(today)?.let {
        list += Fact("🧓", "In Menschenjahren", "ca. ${it.roundToInt()} Jahre",
            when (kind) {
                Kind.CAT -> "Nach AAHA-Formel: 1. Jahr ≙ 15, 2. Jahr ≙ 24, danach +4 pro Jahr"
                Kind.DOG -> "Abhängig von der Größe: ${dogSize.label}"
                else -> "Grobe Schätzung über die Lebenserwartung (~${formatDecimal(petType.lifespanYears)} Jahre)"
            })
    }
    lifeStage(today)?.let { list += Fact(it.emoji, "Lebensphase", it.title, it.description) }
    val stone = birthstoneOf(birthDate.month)
    list += Fact("💎", "Geburtsstein", stone.stone, stone.meaning)
    list += Fact("💐", "Geburtsblume", birthFlowerOf(birthDate.month))
    if (yearKnown) {
        list += Fact("📅", "Geboren an einem", birthDate.dayOfWeek.german())
        val moon = moonPhaseOf(birthDate)
        list += Fact(moon.first, "Mond bei Geburt", moon.second)
    }
    list += Fact("🌦️", "Jahreszeit", seasonOf(birthDate))
    if (kind == Kind.HUMAN && yearKnown) generationOf(birthDate.year)?.let { list += Fact("🧬", "Generation", it) }
    if (yearKnown) {
        val days = ChronoUnit.DAYS.between(birthDate, today)
        if (days > 0) {
            list += Fact("⏳", "Tage auf der Welt", formatNumber(days), "${formatNumber(days / 7)} Wochen · ${formatNumber(days * 24)} Stunden")
            val bpm = when (kind) { Kind.HUMAN -> 70; Kind.CAT -> 140; Kind.DOG -> 100; Kind.PET -> null }
            bpm?.let { list += Fact("💓", "Herzschläge (geschätzt)", "≈ " + compactNumber(days * 24 * 60 * it)) }
            val nextK = ((days / 1000) + 1) * 1000
            val milestone = birthDate.plusDays(nextK)
            list += Fact("🎯", "Nächster Meilenstein", "${formatNumber(nextK)}. Tag", "am ${milestone.format(dateLong)} (${countdownText(ChronoUnit.DAYS.between(today, milestone).toInt())})")
        }
    }
    val half = nextOccurrence(birthDate.plusMonths(6), today)
    list += Fact("🌗", "Halber Geburtstag", half.format(dateNoYear))
    if (kind.isAnimal) gotchaDate?.let { g ->
        val since = Period.between(g, today)
        list += Fact("🏠", "Bei dir seit", g.format(dateLong),
            if (since.years > 0) "${since.years} Jahre und ${since.months} Monate voller Liebe" else "${since.months} Monate und ${since.days} Tage")
    }
    return list
}

fun compactNumber(n: Long): String = when {
    n >= 1_000_000_000L -> formatDecimal(n / 1_000_000_000.0, 2) + " Mrd."
    n >= 1_000_000L -> formatDecimal(n / 1_000_000.0, 1) + " Mio."
    else -> formatNumber(n)
}

fun Entry.greeting(today: LocalDate = LocalDate.now()): String {
    val who = nickname.ifBlank { name }
    val t = turning(today)
    return when (kind) {
        Kind.HUMAN -> buildString {
            append("Alles Liebe zum Geburtstag, $who! 🎂🎉\n\n")
            if (t != null) append("Happy ${t}. – ")
            append("Ich wünsche dir ein wundervolles neues Lebensjahr voller Glück, Gesundheit und ganz viel Grund zum Lachen. ❤️")
        }
        else -> buildString {
            append("Happy Birthday, $who! ${displayEmoji}🎂\n\n")
            if (t != null) append("Heute wird $who schon $t ${if (t == 1) "Jahr" else "Jahre"} alt")
            humanYears(today)?.let { append(" – das sind ungefähr ${it.roundToLong()} Menschenjahre") }
            if (t != null) append("! ")
            append("Auf viele weitere Jahre voller Leckerlis, Kuscheleinheiten und Sonnenplätze. 🐾💕")
        }
    }
}
