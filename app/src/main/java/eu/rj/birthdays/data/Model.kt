package eu.rj.birthdays.data

import java.time.LocalDate
import java.util.UUID

enum class Kind(val label: String, val plural: String, val emoji: String) {
    HUMAN("Mensch", "Menschen", "🧑"),
    CAT("Katze", "Katzen", "🐱"),
    DOG("Hund", "Hunde", "🐶"),
    PET("Anderes Tier", "Andere Tiere", "🐾");

    val isAnimal get() = this != HUMAN
}

/** Für Menschen: wie nah steht die Person Jessy? */
enum class Circle(val label: String, val emoji: String) {
    LOVED("Liebster Mensch", "💖"),
    FAMILY("Familie", "🏡"),
    PARTNER("Partner:in", "💞"),
    FRIEND("Freund:in", "🫶"),
    WORK("Arbeit & Schule", "💼"),
    OTHER("Sonstige", "✨"),
}

enum class Sex(val label: String, val animalLabel: String) {
    UNKNOWN("Keine Angabe", "Unbekannt"),
    FEMALE("Weiblich", "Weibchen"),
    MALE("Männlich", "Männchen"),
    DIVERSE("Divers", "Divers"),
}

enum class DogSize(val label: String) {
    SMALL("Klein (< 10 kg)"), MEDIUM("Mittel (10–25 kg)"), LARGE("Groß (25–45 kg)"), GIANT("Riesig (> 45 kg)")
}

/** Weitere Tierarten mit grober Lebenserwartung für die Menschenjahre-Umrechnung. */
enum class PetType(val label: String, val emoji: String, val lifespanYears: Double) {
    RABBIT("Kaninchen", "🐰", 10.0),
    GUINEA_PIG("Meerschweinchen", "🐹", 6.5),
    HAMSTER("Hamster", "🐹", 2.5),
    RAT("Ratte / Maus", "🐭", 2.5),
    BIRD("Wellensittich / Vogel", "🐦", 10.0),
    PARROT("Papagei", "🦜", 40.0),
    HORSE("Pferd", "🐴", 28.0),
    FERRET("Frettchen", "🦦", 8.0),
    TURTLE("Schildkröte", "🐢", 60.0),
    FISH("Fisch", "🐠", 5.0),
    REPTILE("Reptil", "🦎", 15.0),
    OTHER("Sonstiges Tier", "🐾", 12.0),
}

data class Measurement(
    val id: String = UUID.randomUUID().toString(),
    val date: LocalDate = LocalDate.now(),
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val note: String = "",
)

data class GiftIdea(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val done: Boolean = false,
)

data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val kind: Kind = Kind.HUMAN,
    val name: String = "",
    val nickname: String = "",
    val birthDate: LocalDate = LocalDate.now().minusYears(1),
    val yearKnown: Boolean = true,
    val photoFile: String? = null,
    val favorite: Boolean = false,
    val accent: Int = 0,
    // Mensch
    val circle: Circle = Circle.FRIEND,
    val relationship: String = "",
    val phone: String = "",
    // Tier
    val petType: PetType = PetType.RABBIT,
    val species: String = "",
    val dogSize: DogSize = DogSize.MEDIUM,
    val breed: String = "",
    val color: String = "",
    val sex: Sex = Sex.UNKNOWN,
    val neutered: Boolean = false,
    val gotchaDate: LocalDate? = null,
    val microchip: String = "",
    val vet: String = "",
    val favoriteFood: String = "",
    val allergies: String = "",
    val indoor: Boolean = true,
    // Allgemein
    val favoriteThings: String = "",
    val notes: String = "",
    val gifts: List<GiftIdea> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val reminderDays: Set<Int> = setOf(0, 1, 7),
    val createdAt: Long = System.currentTimeMillis(),
) {
    val displayEmoji: String
        get() = when (kind) {
            Kind.HUMAN -> circle.emoji
            Kind.PET -> petType.emoji
            else -> kind.emoji
        }

    val subtitle: String
        get() = when (kind) {
            Kind.HUMAN -> relationship.ifBlank { circle.label }
            Kind.CAT -> breed.ifBlank { "Katze" }
            Kind.DOG -> breed.ifBlank { "Hund" }
            Kind.PET -> listOf(species.ifBlank { petType.label }, breed).filter { it.isNotBlank() }.joinToString(" · ")
        }

    val sortedMeasurements: List<Measurement> get() = measurements.sortedBy { it.date }
    val latestWeight: Measurement? get() = sortedMeasurements.lastOrNull { it.weightKg != null }
    val latestHeight: Measurement? get() = sortedMeasurements.lastOrNull { it.heightCm != null }
}

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

data class Settings(
    val dynamicColor: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reminderHour: Int = 9,
    val autoBackupUri: String? = null,
    val autoBackupName: String? = null,
    val lastBackupAt: Long = 0L,
    val lastBackupError: String? = null,
    val confetti: Boolean = true,
)
