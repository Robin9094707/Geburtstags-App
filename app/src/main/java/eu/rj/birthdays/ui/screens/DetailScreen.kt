package eu.rj.birthdays.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.GiftIdea
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Measurement
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.ageText
import eu.rj.birthdays.data.dateLong
import eu.rj.birthdays.data.dateShort
import eu.rj.birthdays.data.dateWeekday
import eu.rj.birthdays.data.daysUntil
import eu.rj.birthdays.data.facts
import eu.rj.birthdays.data.formatDecimal
import eu.rj.birthdays.data.greeting
import eu.rj.birthdays.data.humanYears
import eu.rj.birthdays.data.nextBirthday
import eu.rj.birthdays.data.turning
import eu.rj.birthdays.data.zodiacOf
import eu.rj.birthdays.ui.components.Avatar
import eu.rj.birthdays.ui.components.ChartPoint
import eu.rj.birthdays.ui.components.ConfettiOverlay
import eu.rj.birthdays.ui.components.KeyValueRow
import eu.rj.birthdays.ui.components.Pill
import eu.rj.birthdays.ui.components.SectionCard
import eu.rj.birthdays.ui.components.TrendChart
import eu.rj.birthdays.ui.components.kindPolygon
import eu.rj.birthdays.ui.components.rememberBreathingShape
import eu.rj.birthdays.ui.components.sharedBounds
import eu.rj.birthdays.ui.theme.kindColors
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

val REMINDER_OPTIONS = listOf(0 to "Am Tag", 1 to "1 Tag", 3 to "3 Tage", 7 to "1 Woche", 14 to "2 Wochen", 30 to "1 Monat")

@Composable
fun DetailScreen(id: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val entries by repo.entries.collectAsStateWithLifecycle()
    val settings by repo.settings.collectAsStateWithLifecycle()
    val entry = entries.firstOrNull { it.id == id }
    val haptics = LocalHapticFeedback.current
    var confetti by remember { mutableIntStateOf(0) }
    var showMeasure by remember { mutableStateOf<Measurement?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (entry == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val isToday = entry.daysUntil() == 0
    LaunchedEffect(id) { if (isToday && settings.confetti) { delay(450); confetti++ } }

    fun update(transform: (Entry) -> Entry) = repo.upsert(transform(entry))

    fun shareGreeting() {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, entry.greeting()) }
        context.startActivity(Intent.createChooser(send, "Glückwunsch senden"))
    }

    fun addToCalendar() {
        val start = entry.nextBirthday().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "${entry.displayEmoji} Geburtstag: ${entry.name}")
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 86_400_000L)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.Events.RRULE, "FREQ=YEARLY")
            putExtra(CalendarContract.Events.DESCRIPTION, "Eingetragen mit Jessys Geburtstage 🎂")
        }
        runCatching { context.startActivity(intent) }
    }

    val barScroll = TopAppBarDefaults.pinnedScrollBehavior()
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(barScroll.nestedScrollConnection),
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
                    actions = {
                        val scale by animateFloatAsState(if (entry.favorite) 1.15f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "fav")
                        IconButton(onClick = {
                            update { it.copy(favorite = !it.favorite) }
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                        }) {
                            Icon(
                                if (entry.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Liebling",
                                tint = if (entry.favorite) Color(0xFFE8457C) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                            )
                        }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Löschen") }
                    },
                    scrollBehavior = barScroll,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { Header(entry) { if (isToday) confetti++ } }
                item { CountdownCard(entry) }
                item { QuickTiles(entry) }
                item { FactsCard(entry) }
                item { ProfileCard(entry) }
                item {
                    MeasurementsCard(
                        entry,
                        onAdd = { showMeasure = Measurement() },
                        onEdit = { showMeasure = it },
                    )
                }
                item { GiftsCard(entry, ::update) }
                if (entry.notes.isNotBlank() || entry.favoriteThings.isNotBlank()) item { NotesCard(entry) }
                item { RemindersCard(entry, ::update) }
            }
        }

        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        ) {
            IconButton(onClick = ::shareGreeting) { Icon(Icons.Filled.Share, "Glückwunsch teilen") }
            IconButton(onClick = ::addToCalendar) { Icon(Icons.Filled.CalendarMonth, "In Kalender") }
            IconButton(onClick = { showMeasure = Measurement() }) { Icon(Icons.Filled.MonitorWeight, "Gewicht eintragen") }
            if (entry.kind == Kind.HUMAN && entry.phone.isNotBlank()) {
                IconButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${entry.phone}"))) } }) {
                    Icon(Icons.Filled.Phone, "Anrufen")
                }
            }
            Spacer(Modifier.width(4.dp))
            Button(onClick = onEdit) {
                Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bearbeiten")
            }
        }

        ConfettiOverlay(confetti)
    }

    showMeasure?.let { m ->
        MeasurementDialog(
            entry = entry, initial = m,
            onDismiss = { showMeasure = null },
            onSave = { saved ->
                update { e -> e.copy(measurements = e.measurements.filterNot { it.id == saved.id } + saved) }
                showMeasure = null
            },
            onDelete = if (entry.measurements.any { it.id == m.id }) ({
                update { e -> e.copy(measurements = e.measurements.filterNot { it.id == m.id }) }
                showMeasure = null
            }) else null,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Text("🗑️", fontSize = 28.sp) },
            title = { Text("${entry.name} löschen?") },
            text = { Text("Der Eintrag inklusive Foto, Gewichtsverlauf und Geschenkideen wird entfernt.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; repo.delete(entry.id); onBack() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun Header(e: Entry, onAvatarClick: () -> Unit) {
    val (container, onContainer) = kindColors(e.kind)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            val shape = rememberBreathingShape(MaterialShapes.Cookie12Sided, MaterialShapes.Burst, 3400)
            Box(Modifier.size(230.dp).clip(shape).background(container))
            Avatar(e, 184.dp, Modifier.sharedBounds("avatar_${e.id}").clickable(onClick = onAvatarClick), shape = kindPolygon(e.kind).toShape())
        }
        Spacer(Modifier.height(14.dp))
        Text(e.name, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        if (e.nickname.isNotBlank()) Text("„${e.nickname}“", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("${e.displayEmoji} ${e.subtitle}", container, onContainer)
            Pill("🎂 ${e.ageText()}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
            if (e.kind.isAnimal && e.sex != eu.rj.birthdays.data.Sex.UNKNOWN) {
                Pill((if (e.sex == eu.rj.birthdays.data.Sex.FEMALE) "♀ " else "♂ ") + e.sex.animalLabel + if (e.neutered) " · kastriert" else "",
                    MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun CountdownCard(e: Entry) {
    val days = e.daysUntil()
    val next = e.nextBirthday()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (days in 1..3) LaunchedEffect(Unit) {
        // respektiert die Animations-Policy des Systems (z. B. Energiesparmodus / Tests)
        while (true) {
            androidx.compose.animation.core.withInfiniteAnimationFrameMillis { }
            val t = System.currentTimeMillis()
            if (t / 1000 != now / 1000) now = t
        }
    }
    val target = next.atStartOfDay(ZoneId.systemDefault()).toInstant()
    val remaining = Duration.between(Instant.ofEpochMilli(now), target).coerceAtLeast(Duration.ZERO)
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = if (days == 0) cs.primary else cs.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        val on = if (days == 0) cs.onPrimary else cs.onPrimaryContainer
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { if (days == 0) 1f else (1f - days / 365f).coerceIn(0.02f, 1f) },
                    modifier = Modifier.size(104.dp),
                    color = if (days == 0) cs.onPrimary else cs.primary,
                    trackColor = on.copy(alpha = 0.15f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (days == 0) Text("🥳", fontSize = 36.sp)
                    else {
                        Text("$days", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = on)
                        Text(if (days == 1) "Tag" else "Tage", style = MaterialTheme.typography.labelMedium, color = on)
                    }
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(if (days == 0) "Heute ist Geburtstag!" else "Nächster Geburtstag", style = MaterialTheme.typography.labelLarge, color = on.copy(alpha = 0.8f))
                Text(next.format(dateWeekday), style = MaterialTheme.typography.titleLarge, color = on)
                e.turning()?.let { Text("wird $it ${if (it == 1) "Jahr" else "Jahre"} alt", style = MaterialTheme.typography.bodyLarge, color = on) }
                if (days in 1..3) {
                    val h = remaining.toHours(); val m = remaining.toMinutesPart(); val s = remaining.toSecondsPart()
                    Text("⏱ %d Std. %02d Min. %02d Sek.".format(h, m, s), style = MaterialTheme.typography.labelLarge, color = on, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickTiles(e: Entry) {
    val z = zodiacOf(e.birthDate)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val hy = e.humanYears()
        if (hy != null) Tile("🧓", "≈ ${hy.roundToInt()}", "Menschenjahre", MaterialShapes.Cookie9Sided, Modifier.weight(1f))
        else Tile("🎂", e.ageText(), "Alter", MaterialShapes.Cookie9Sided, Modifier.weight(1f))
        Tile(z.symbol, z.name, "Sternzeichen", MaterialShapes.Sunny, Modifier.weight(1f))
        val w = e.latestWeight?.weightKg
        if (w != null) Tile("⚖️", formatDecimal(w, 2) + " kg", "Gewicht", MaterialShapes.Pill, Modifier.weight(1f))
        else Tile("📅", e.birthDate.format(if (e.yearKnown) dateShort else eu.rj.birthdays.data.dateNoYear), "Geboren", MaterialShapes.Pill, Modifier.weight(1f))
    }
}

@Composable
private fun Tile(emoji: String, value: String, label: String, polygon: androidx.graphics.shapes.RoundedPolygon, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(polygon.toShape()).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 22.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FactsCard(e: Entry) {
    val facts = remember(e) { e.facts() }
    var expanded by remember { mutableStateOf(false) }
    SectionCard("Steckbrief & Fun Facts", "✨", action = {
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Weniger" else "Alle") }
    }) {
        Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
            (if (expanded) facts else facts.take(5)).forEachIndexed { i, f ->
                if (i > 0) Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(42.dp).clip(MaterialShapes.Cookie6Sided.toShape()).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Text(f.emoji, fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(f.value, style = MaterialTheme.typography.titleMedium)
                        f.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(e: Entry) {
    val rows = buildList {
        add(Triple("📅", "Geburtstag", if (e.yearKnown) e.birthDate.format(dateLong) else e.birthDate.format(eu.rj.birthdays.data.dateNoYear) + " (Jahr unbekannt)"))
        when (e.kind) {
            Kind.HUMAN -> {
                add(Triple(e.circle.emoji, "Kreis", e.circle.label))
                if (e.relationship.isNotBlank()) add(Triple("🤝", "Beziehung", e.relationship))
                if (e.phone.isNotBlank()) add(Triple("📞", "Kontakt", e.phone))
            }
            else -> {
                if (e.kind == Kind.PET) add(Triple(e.petType.emoji, "Tierart", e.species.ifBlank { e.petType.label }))
                if (e.kind == Kind.DOG) add(Triple("📏", "Größe", e.dogSize.label))
                if (e.breed.isNotBlank()) add(Triple("🧬", "Rasse", e.breed))
                if (e.color.isNotBlank()) add(Triple("🎨", "Fell / Farbe", e.color))
                if (e.sex != eu.rj.birthdays.data.Sex.UNKNOWN) add(Triple("⚧", "Geschlecht", e.sex.animalLabel + if (e.neutered) " (kastriert)" else ""))
                if (e.kind == Kind.CAT) add(Triple(if (e.indoor) "🏠" else "🌳", "Lebensweise", if (e.indoor) "Wohnungskatze" else "Freigängerin"))
                e.gotchaDate?.let { add(Triple("🏡", "Eingezogen am", it.format(dateLong))) }
                if (e.favoriteFood.isNotBlank()) add(Triple("🍗", "Lieblingsfutter", e.favoriteFood))
                if (e.allergies.isNotBlank()) add(Triple("⚠️", "Allergien / Unverträglichkeiten", e.allergies))
                if (e.vet.isNotBlank()) add(Triple("🩺", "Tierarzt", e.vet))
                if (e.microchip.isNotBlank()) add(Triple("🔖", "Chipnummer", e.microchip))
            }
        }
    }
    SectionCard(if (e.kind == Kind.HUMAN) "Über ${e.nickname.ifBlank { e.name }}" else "Tierprofil", if (e.kind == Kind.HUMAN) "💌" else "🐾") {
        rows.forEach { (emoji, label, value) -> KeyValueRow(label, value, emoji) }
    }
}

@Composable
private fun MeasurementsCard(e: Entry, onAdd: () -> Unit, onEdit: (Measurement) -> Unit) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Gewicht, 1 = Größe
    val list = e.sortedMeasurements
    val hasHeight = list.any { it.heightCm != null }
    SectionCard(if (e.kind == Kind.HUMAN) "Gewicht & Größe" else "Gewichtstagebuch", "⚖️", action = {
        IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, "Eintrag hinzufügen") }
    }) {
        if (list.isEmpty()) {
            Text(
                if (e.kind.isAnimal) "Trag regelmäßig das Gewicht ein – so siehst du sofort, ob ${e.name} zu- oder abnimmt. 📈"
                else "Hier kannst du Gewicht und Größe festhalten und den Verlauf verfolgen. 📈",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onAdd) { Text("Ersten Eintrag hinzufügen") }
            return@SectionCard
        }
        if (hasHeight) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Gewicht", "Größe").forEachIndexed { i, label ->
                    SegmentedButton(selected = mode == i, onClick = { mode = i }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        val points = if (mode == 0) list.mapNotNull { m -> m.weightKg?.let { ChartPoint(m.date, it) } }
        else list.mapNotNull { m -> m.heightCm?.let { ChartPoint(m.date, it) } }
        val unit = if (mode == 0) "kg" else "cm"
        if (points.isNotEmpty()) {
            TrendChart(points, unit, MaterialTheme.colorScheme.primary)
            if (points.size >= 2) {
                val diff = points.last().value - points[points.lastIndex - 1].value
                val total = points.last().value - points.first().value
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    val sign = { d: Double -> if (d > 0) "+" else "" }
                    Pill("Seit letztem Mal: ${sign(diff)}${formatDecimal(diff, 2)} $unit", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    Pill("Gesamt: ${sign(total)}${formatDecimal(total, 2)} $unit", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        list.reversed().take(8).forEach { m ->
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onEdit(m) }.padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(m.date.format(dateShort), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(96.dp))
                Text(
                    listOfNotNull(m.weightKg?.let { formatDecimal(it, 2) + " kg" }, m.heightCm?.let { formatDecimal(it, 1) + " cm" }).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                )
                if (m.note.isNotBlank()) Text(m.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.Edit, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (list.size > 8) Text("+ ${list.size - 8} ältere Einträge", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MeasurementDialog(entry: Entry, initial: Measurement, onDismiss: () -> Unit, onSave: (Measurement) -> Unit, onDelete: (() -> Unit)?) {
    var date by remember { mutableStateOf(initial.date) }
    var weight by remember { mutableStateOf(initial.weightKg?.let { formatDecimal(it, 3) } ?: "") }
    var height by remember { mutableStateOf(initial.heightCm?.let { formatDecimal(it, 1) } ?: "") }
    var note by remember { mutableStateOf(initial.note) }
    var pickDate by remember { mutableStateOf(false) }
    val parse = { s: String -> s.replace(',', '.').trim().toDoubleOrNull() }
    val valid = parse(weight) != null || parse(height) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("⚖️", fontSize = 28.sp) },
        title = { Text(if (onDelete != null) "Eintrag bearbeiten" else "Neuer Eintrag") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = date.format(dateShort), onValueChange = {}, readOnly = true, label = { Text("Datum") },
                    trailingIcon = { IconButton(onClick = { pickDate = true }) { Icon(Icons.Filled.CalendarMonth, "Datum wählen") } },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = weight, onValueChange = { weight = it }, label = { Text("Gewicht") }, suffix = { Text("kg") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = height, onValueChange = { height = it },
                    label = { Text(if (entry.kind == Kind.HUMAN) "Größe (optional)" else "Größe / Länge (optional)") }, suffix = { Text("cm") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notiz (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Eintrag löschen", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onSave(initial.copy(date = date, weightKg = parse(weight), heightCm = parse(height), note = note.trim())) }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
    if (pickDate) DatePick(date, { date = it; pickDate = false }, { pickDate = false })
}

@Composable
fun DatePick(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    ) { DatePicker(state) }
}

@Composable
private fun GiftsCard(e: Entry, update: ((Entry) -> Entry) -> Unit) {
    var text by remember { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current
    fun add() {
        if (text.isBlank()) return
        val t = text.trim(); text = ""
        update { it.copy(gifts = it.gifts + GiftIdea(text = t)) }
    }
    SectionCard("Geschenkideen", "🎁") {
        e.gifts.forEach { g ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = g.done, onCheckedChange = { checked ->
                    haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    update { en -> en.copy(gifts = en.gifts.map { if (it.id == g.id) it.copy(done = checked) else it }) }
                })
                Text(
                    g.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (g.done) TextDecoration.LineThrough else null,
                    color = if (g.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = { update { en -> en.copy(gifts = en.gifts.filterNot { it.id == g.id }) } }) {
                    Icon(Icons.Filled.Delete, "Entfernen", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            placeholder = { Text(if (e.kind.isAnimal) "z. B. Kratzbaum, Leckerlis, Spielmaus …" else "z. B. Konzertkarten, Buch …") },
            singleLine = true, shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = { IconButton(onClick = ::add) { Icon(Icons.Filled.Add, "Hinzufügen") } },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}

@Composable
private fun NotesCard(e: Entry) {
    SectionCard("Notizen & Lieblingsdinge", "📝") {
        if (e.favoriteThings.isNotBlank()) {
            Text("Mag besonders", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(e.favoriteThings, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))
        }
        if (e.notes.isNotBlank()) Text(e.notes, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun RemindersCard(e: Entry, update: ((Entry) -> Entry) -> Unit) {
    SectionCard("Erinnerungen", "🔔") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            REMINDER_OPTIONS.forEach { (d, label) ->
                FilterChip(
                    selected = d in e.reminderDays,
                    onClick = { update { it.copy(reminderDays = if (d in it.reminderDays) it.reminderDays - d else it.reminderDays + d) } },
                    label = { Text(label) },
                )
            }
        }
    }
}
