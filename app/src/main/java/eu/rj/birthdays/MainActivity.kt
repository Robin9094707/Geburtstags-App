package eu.rj.birthdays

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import coil.compose.AsyncImage
import eu.rj.birthdays.ui.theme.BirthdayTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BirthdayWorker.schedule(this)
        if (Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
        setContent { BirthdayTheme { BirthdayApp() } }
    }
}

private enum class Filter(val title: String) { ALL("Alle"), HUMAN("Menschen"), CAT("Katzen") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdayApp() {
    val context = LocalContext.current
    val store = remember { BirthdayStore(context) }
    var entries by remember { mutableStateOf(store.load()) }
    var filter by remember { mutableStateOf(Filter.ALL) }
    var editor by remember { mutableStateOf<BirthdayEntry?>(null) }
    var editorIsNew by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<BirthdayEntry?>(null) }

    fun persist(newEntries: List<BirthdayEntry>) {
        entries = newEntries
        store.save(newEntries)
        BirthdayWorker.schedule(context)
    }

    val visible = remember(entries, filter) {
        entries.filter {
            filter == Filter.ALL || (filter == Filter.HUMAN && it.kind == BirthdayKind.HUMAN) || (filter == Filter.CAT && it.kind == BirthdayKind.CAT)
        }.sortedBy { daysUntil(it) }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("Geburtstage", fontWeight = FontWeight.Bold)
                        Text("Menschen & Katzen im Blick", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { filter = Filter.ALL }) { Icon(Icons.Default.Celebration, "Übersicht") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editorIsNew = true; editor = BirthdayEntry() },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Geburtstag") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Overview(entries) }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    Filter.entries.forEachIndexed { index, item ->
                        SegmentedButton(
                            selected = filter == item,
                            onClick = { filter = item },
                            shape = SegmentedButtonDefaults.itemShape(index, Filter.entries.size)
                        ) { Text(item.title) }
                    }
                }
            }
            if (visible.isEmpty()) {
                item { EmptyState(filter) }
            } else {
                items(visible, key = { it.id }) { entry ->
                    BirthdayCard(entry) { selected = entry }
                }
            }
        }
    }

    editor?.let { initial ->
        BirthdayEditor(
            initial = initial,
            onDismiss = { editor = null },
            onSave = { saved ->
                val updated = if (editorIsNew) entries + saved else entries.map { if (it.id == saved.id) saved else it }
                persist(updated)
                editor = null
                selected = saved
                editorIsNew = false
            }
        )
    }

    selected?.let { entry ->
        EntryDetails(
            entry = entry,
            onDismiss = { selected = null },
            onEdit = { editorIsNew = false; editor = entry; selected = null },
            onDelete = { persist(entries.filterNot { it.id == entry.id }); selected = null },
            onCalendar = { addToCalendar(context, entry) }
        )
    }
}

@Composable
private fun Overview(entries: List<BirthdayEntry>) {
    val next = entries.minByOrNull { daysUntil(it) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (next != null) {
            ElevatedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Text(if (next.kind == BirthdayKind.CAT) "🐱" else "🎉", style = MaterialTheme.typography.headlineMedium)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Als Nächstes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(next.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(dayLabel(daysUntil(next)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Menschen", entries.count { it.kind == BirthdayKind.HUMAN }.toString(), "🎂", Modifier.weight(1f))
            StatCard("Katzen", entries.count { it.kind == BirthdayKind.CAT }.toString(), "🐾", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, emoji: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(filter: Filter) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (filter == Filter.CAT) "🐈" else "🎈", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        Text("Noch keine Einträge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Tippe auf „Geburtstag“, um loszulegen.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BirthdayCard(entry: BirthdayEntry, onClick: () -> Unit) {
    ElevatedCard(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(26.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (entry.photoUri.isNotBlank()) {
                AsyncImage(
                    model = entry.photoUri,
                    contentDescription = entry.name,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Text(if (entry.kind == BirthdayKind.CAT) "🐱" else "🎂", style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(dayBadge(daysUntil(entry)), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
                Text("${birthDate(entry).dayOfMonth}.${birthDate(entry).monthValue}.${birthDate(entry).year} · ${zodiac(birthDate(entry))}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val age = ageOnNextBirthday(entry)
                Text(if (entry.kind == BirthdayKind.CAT) "$age Katzenjahre ≈ ${catHumanYears(age)} Menschenjahre" else "Wird $age Jahre alt", style = MaterialTheme.typography.bodyMedium)
                if (entry.kind == BirthdayKind.CAT && entry.breed.isNotBlank()) Text(entry.breed, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthdayEditor(initial: BirthdayEntry, onDismiss: () -> Unit, onSave: (BirthdayEntry) -> Unit) {
    val context = LocalContext.current
    var item by remember(initial.id) { mutableStateOf(initial) }
    var showDatePicker by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            item = item.copy(photoUri = it.toString())
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.fillMaxHeight(0.94f)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (initial.name.isBlank()) "Geburtstag hinzufügen" else "Geburtstag bearbeiten", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                BirthdayKind.entries.forEachIndexed { index, kind ->
                    SegmentedButton(selected = item.kind == kind, onClick = { item = item.copy(kind = kind) }, shape = SegmentedButtonDefaults.itemShape(index, 2)) {
                        Text(if (kind == BirthdayKind.CAT) "🐱 Katze" else "👤 Mensch")
                    }
                }
            }
            OutlinedTextField(item.name, { item = item.copy(name = it) }, label = { Text("Name") }, leadingIcon = { Icon(Icons.Default.Person, null) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(item.birthDate, {}, readOnly = true, label = { Text("Geburtsdatum") }, leadingIcon = { Icon(Icons.Default.Cake, null) }, trailingIcon = { IconButton(onClick = { showDatePicker = true }) { Icon(Icons.Default.CalendarMonth, "Datum wählen") } }, modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true })
            OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text(if (item.photoUri.isBlank()) "Foto auswählen" else "Foto ändern")
            }

            if (item.kind == BirthdayKind.HUMAN) {
                SectionTitle("Über die Person")
                Field(item.relationship, "Beziehung / Rolle") { item = item.copy(relationship = it) }
                Field(item.phoneOrContact, "Kontakt / Telefonnummer") { item = item.copy(phoneOrContact = it) }
                Field(item.favoriteThings, "Lieblingsdinge, Hobbys, Wünsche") { item = item.copy(favoriteThings = it) }
                Field(item.giftIdeas, "Geschenkideen") { item = item.copy(giftIdeas = it) }
            } else {
                SectionTitle("Katzenprofil")
                Field(item.breed, "Rasse") { item = item.copy(breed = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { Field(item.weightKg, "Gewicht (kg)") { item = item.copy(weightKg = it) } }
                    Box(Modifier.weight(1f)) { Field(item.sex, "Geschlecht") { item = item.copy(sex = it) } }
                }
                Field(item.color, "Fellfarbe / Zeichnung") { item = item.copy(color = it) }
                Field(item.favoriteFood, "Lieblingsfutter / Snacks") { item = item.copy(favoriteFood = it) }
                Field(item.allergies, "Allergien / Besonderheiten") { item = item.copy(allergies = it) }
                Field(item.vet, "Tierarzt") { item = item.copy(vet = it) }
                Field(item.microchip, "Mikrochip / Kennzeichnung") { item = item.copy(microchip = it) }
                Field(item.adoptionDate, "Adoptionstag (optional, YYYY-MM-DD)") { item = item.copy(adoptionDate = it) }
                Field(item.giftIdeas, "Geschenk- & Spielzeugideen") { item = item.copy(giftIdeas = it) }
            }
            SectionTitle("Erinnerungen")
            Text("Benachrichtige mich …", color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(30, 14, 7, 1, 0).forEach { day ->
                val checked = day in item.reminderDays
                Row(Modifier.fillMaxWidth().clickable {
                    item = item.copy(reminderDays = if (checked) item.reminderDays - day else (item.reminderDays + day).distinct().sorted())
                }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(when (day) { 0 -> "am Geburtstag"; 1 -> "1 Tag vorher"; else -> "$day Tage vorher" })
                }
            }
            Field(item.notes, "Notizen") { item = item.copy(notes = it) }
            Button(onClick = { if (item.name.isNotBlank()) onSave(item) }, enabled = item.name.isNotBlank(), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Speichern")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = runCatching { birthDate(item).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli() }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { millis ->
                    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                    item = item.copy(birthDate = date.toString())
                }
                showDatePicker = false
            }) { Text("Übernehmen") }
        }, dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") } }) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun Field(value: String, label: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun EntryDetails(entry: BirthdayEntry, onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onCalendar: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onEdit) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(6.dp)); Text("Bearbeiten") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Schließen") } },
        title = { Text(entry.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (entry.photoUri.isNotBlank()) AsyncImage(entry.photoUri, entry.name, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop)
                Fact("Geburtstag", "${birthDate(entry).dayOfMonth}.${birthDate(entry).monthValue}.${birthDate(entry).year}")
                Fact("Sternzeichen", zodiac(birthDate(entry)))
                Fact("Nächster Geburtstag", dayLabel(daysUntil(entry)))
                val age = ageOnNextBirthday(entry)
                Fact("Alter", if (entry.kind == BirthdayKind.CAT) "$age Katzenjahre · ca. ${catHumanYears(age)} Menschenjahre" else "$age Jahre")
                if (entry.kind == BirthdayKind.HUMAN) {
                    showIf("Beziehung", entry.relationship)
                    showIf("Lieblingsdinge", entry.favoriteThings)
                    showIf("Geschenkideen", entry.giftIdeas)
                    showIf("Kontakt", entry.phoneOrContact)
                } else {
                    showIf("Rasse", entry.breed); showIf("Gewicht", entry.weightKg.takeIf { it.isBlank() } ?: "${entry.weightKg} kg")
                    showIf("Fell", entry.color); showIf("Geschlecht", entry.sex); showIf("Lieblingsfutter", entry.favoriteFood)
                    showIf("Allergien / Besonderheiten", entry.allergies); showIf("Tierarzt", entry.vet); showIf("Mikrochip", entry.microchip)
                    showIf("Adoptionstag", entry.adoptionDate); showIf("Geschenkideen", entry.giftIdeas)
                }
                showIf("Notizen", entry.notes)
                HorizontalDivider()
                FilledTonalButton(onClick = onCalendar, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.EventAvailable, null); Spacer(Modifier.width(8.dp)); Text("In Kalender eintragen") }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text("Eintrag löschen") }
            }
        }
    )
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Eintrag löschen?") }, text = { Text("${entry.name} wird nur aus dieser App entfernt.") }, confirmButton = { TextButton(onClick = onDelete) { Text("Löschen") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } })
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun showIf(label: String, value: String) { if (value.isNotBlank()) Fact(label, value) }

private fun dayLabel(days: Long) = when (days) { 0L -> "Heute 🎉"; 1L -> "Morgen"; else -> "In $days Tagen" }
private fun dayBadge(days: Long) = when (days) { 0L -> "HEUTE"; 1L -> "MORGEN"; else -> "$days TAGE" }

private fun addToCalendar(context: android.content.Context, entry: BirthdayEntry) {
    val date = nextBirthday(birthDate(entry))
    val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).apply {
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        putExtra(CalendarContract.Events.TITLE, "🎂 ${entry.name} – Geburtstag")
        putExtra(CalendarContract.Events.DESCRIPTION, if (entry.kind == BirthdayKind.CAT) "Katzengeburtstag 🐾" else "Geburtstag")
        putExtra(CalendarContract.Events.RRULE, "FREQ=YEARLY")
    }
    context.startActivity(intent)
}
