package eu.rj.birthdays.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.rj.birthdays.data.Circle
import eu.rj.birthdays.data.DogSize
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Measurement
import eu.rj.birthdays.data.PetType
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.Sex
import eu.rj.birthdays.data.dateLong
import eu.rj.birthdays.data.dateNoYear
import eu.rj.birthdays.data.zodiacOf
import eu.rj.birthdays.ui.components.Avatar
import eu.rj.birthdays.ui.components.kindPolygon
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

private val CAT_BREEDS = listOf(
    "Europäisch Kurzhaar", "Hauskatze / Mischling", "Britisch Kurzhaar", "Maine Coon", "Ragdoll", "Norwegische Waldkatze",
    "Sibirische Katze", "Bengal", "Siam", "Perser", "Heilige Birma", "Russisch Blau", "Kartäuser", "Scottish Fold",
    "Sphynx", "Abessinier", "Orientalisch Kurzhaar", "Savannah", "Devon Rex", "Türkisch Angora",
)

private val DOG_BREEDS = listOf(
    "Mischling", "Labrador Retriever", "Golden Retriever", "Französische Bulldogge", "Deutscher Schäferhund", "Dackel",
    "Chihuahua", "Jack Russell Terrier", "Australian Shepherd", "Border Collie", "Malteser", "Pudel", "Yorkshire Terrier",
    "Beagle", "Mops", "Havaneser", "Shih Tzu", "Berner Sennenhund", "Husky",
)

@Composable
fun EditorScreen(
    id: String?,
    initialKind: Kind,
    onClose: () -> Unit,
    onSaved: (String, Boolean) -> Unit,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val original = remember(id) { id?.let { repo.entry(it) } }
    val isNew = original == null
    var e by remember { mutableStateOf(original ?: Entry(kind = initialKind, accent = Random.nextInt(0, 64), circle = if (initialKind == Kind.HUMAN) Circle.LOVED else Circle.FRIEND)) }
    var initialWeight by remember { mutableStateOf("") }
    var pickBirth by remember { mutableStateOf(false) }
    var pickGotcha by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    val newPhotos = remember { mutableListOf<String>() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            repo.importPhoto(uri)?.let { name -> newPhotos += name; e = e.copy(photoFile = name) }
        }
    }

    fun close() {
        // nicht gespeicherte, neu hinzugefügte Fotos aufräumen
        newPhotos.forEach { repo.deletePhotoFile(it) }
        onClose()
    }

    fun save() {
        if (e.name.isBlank()) { nameError = true; haptics.performHapticFeedback(HapticFeedbackType.Reject); return }
        var result = e.copy(name = e.name.trim(), nickname = e.nickname.trim())
        initialWeight.replace(',', '.').toDoubleOrNull()?.let { w -> result = result.copy(measurements = result.measurements + Measurement(weightKg = w)) }
        // alte/verworfene Fotos löschen
        newPhotos.filter { it != result.photoFile }.forEach { repo.deletePhotoFile(it) }
        if (original?.photoFile != null && original.photoFile != result.photoFile) repo.deletePhotoFile(original.photoFile)
        repo.upsert(result)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onSaved(result.id, isNew)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Neuer Geburtstag" else "Bearbeiten") },
                navigationIcon = { IconButton(onClick = ::close) { Icon(Icons.Filled.Close, "Schließen") } },
                actions = {
                    Button(onClick = ::save, modifier = Modifier.padding(end = 8.dp)) { Text("Speichern") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Art wählen
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                Kind.entries.forEachIndexed { i, k ->
                    ToggleButton(
                        checked = e.kind == k,
                        onCheckedChange = { e = e.copy(kind = k); haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
                        modifier = Modifier.weight(1f),
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            Kind.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                    ) { Text("${k.emoji} ${if (k == Kind.PET) "Tier" else k.label}", maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                }
            }

            // Foto
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    AnimatedContent(e.kind, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "avatar") { k ->
                        Avatar(e.copy(kind = k), 148.dp, Modifier.clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, shape = kindPolygon(k).toShape())
                    }
                    Box(
                        Modifier.size(46.dp).clip(MaterialShapes.Cookie4Sided.toShape()).background(MaterialTheme.colorScheme.primary)
                            .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, "Foto wählen", tint = MaterialTheme.colorScheme.onPrimary) }
                }
                if (e.photoFile != null) TextButton(onClick = { e = e.copy(photoFile = null) }) { Text("Foto entfernen") }
            }

            FormCard {
                OutlinedTextField(
                    value = e.name, onValueChange = { e = e.copy(name = it); nameError = false },
                    label = { Text("Name *") }, isError = nameError, singleLine = true,
                    supportingText = if (nameError) ({ Text("Bitte einen Namen eingeben") }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = e.nickname, onValueChange = { e = e.copy(nickname = it) },
                    label = { Text("Spitzname (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = if (e.yearKnown) e.birthDate.format(dateLong) else e.birthDate.format(dateNoYear),
                    onValueChange = {}, readOnly = true, label = { Text("Geburtstag") },
                    supportingText = { Text("${zodiacOf(e.birthDate).symbol} ${zodiacOf(e.birthDate).name}") },
                    trailingIcon = { IconButton(onClick = { pickBirth = true }) { Icon(Icons.Filled.CalendarMonth, "Datum wählen") } },
                    modifier = Modifier.fillMaxWidth().clickable { pickBirth = true },
                )
                SwitchRow("Geburtsjahr bekannt", "Sonst wird nur Tag und Monat verwendet", e.yearKnown) { e = e.copy(yearKnown = it) }
            }

            AnimatedContent(e.kind, label = "kindFields", transitionSpec = { (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically()) }) { kind ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (kind) {
                        Kind.HUMAN -> FormCard("Wer ist das für dich?") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Circle.entries.forEach { c ->
                                    FilterChip(selected = e.circle == c, onClick = { e = e.copy(circle = c) }, label = { Text("${c.emoji} ${c.label}") })
                                }
                            }
                            OutlinedTextField(e.relationship, { e = e.copy(relationship = it) }, label = { Text("Beziehung, z. B. Mama, beste Freundin") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(e.phone, { e = e.copy(phone = it) }, label = { Text("Telefon (optional)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                        }
                        else -> AnimalFields(e, { e = it }, onPickGotcha = { pickGotcha = true })
                    }
                }
            }

            if (isNew) FormCard("Aktuelles Gewicht") {
                OutlinedTextField(
                    initialWeight, { initialWeight = it }, label = { Text("Gewicht (optional)") }, suffix = { Text("kg") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Weitere Einträge kannst du später im Gewichtstagebuch ergänzen") },
                )
            }

            FormCard("Persönliches") {
                OutlinedTextField(e.favoriteThings, { e = e.copy(favoriteThings = it) }, label = { Text(if (e.kind.isAnimal) "Lieblingsspielzeug & -plätze" else "Lieblingsdinge, Hobbys") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(e.notes, { e = e.copy(notes = it) }, label = { Text("Notizen") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            }

            FormCard("Erinnern") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    REMINDER_OPTIONS.forEach { (d, label) ->
                        FilterChip(selected = d in e.reminderDays, onClick = {
                            e = e.copy(reminderDays = if (d in e.reminderDays) e.reminderDays - d else e.reminderDays + d)
                        }, label = { Text(label) })
                    }
                }
                SwitchRow("Liebling 💖", "Erscheint im Favoriten-Filter", e.favorite) { e = e.copy(favorite = it) }
            }

            if (!isNew) {
                OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Eintrag löschen", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (pickBirth) DatePick(e.birthDate, { e = e.copy(birthDate = it); pickBirth = false }, { pickBirth = false })
    if (pickGotcha) DatePick(e.gotchaDate ?: LocalDate.now(), { e = e.copy(gotchaDate = it); pickGotcha = false }, { pickGotcha = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("${e.name} löschen?") },
            text = { Text("Das kann nicht rückgängig gemacht werden (außer über ein Backup).") },
            confirmButton = { TextButton(onClick = { repo.delete(e.id); onDeleted() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun AnimalFields(e: Entry, onChange: (Entry) -> Unit, onPickGotcha: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (e.kind == Kind.PET) FormCard("Welches Tier?") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetType.entries.forEach { p ->
                    FilterChip(selected = e.petType == p, onClick = { onChange(e.copy(petType = p)) }, label = { Text("${p.emoji} ${p.label}") })
                }
            }
            OutlinedTextField(e.species, { onChange(e.copy(species = it)) }, label = { Text("Genaue Art (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (e.kind == Kind.DOG) FormCard("Größe") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DogSize.entries.forEach { s -> FilterChip(selected = e.dogSize == s, onClick = { onChange(e.copy(dogSize = s)) }, label = { Text(s.label) }) }
            }
            Text("Wichtig für die Menschenjahre – große Hunde altern schneller.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FormCard(if (e.kind == Kind.CAT) "Über die Samtpfote" else "Über das Tier") {
            val suggestions = when (e.kind) { Kind.CAT -> CAT_BREEDS; Kind.DOG -> DOG_BREEDS; else -> emptyList() }
            SuggestField(e.breed, { onChange(e.copy(breed = it)) }, "Rasse", suggestions)
            OutlinedTextField(e.color, { onChange(e.copy(color = it)) }, label = { Text(if (e.kind == Kind.CAT) "Fellfarbe / Muster, z. B. Tabby, Glückskatze" else "Fell / Farbe") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sex.entries.filter { it != Sex.DIVERSE }.forEach { s ->
                    FilterChip(selected = e.sex == s, onClick = { onChange(e.copy(sex = s)) }, label = { Text(s.animalLabel) })
                }
            }
            SwitchRow("Kastriert", null, e.neutered) { onChange(e.copy(neutered = it)) }
            if (e.kind == Kind.CAT) SwitchRow("Wohnungskatze", "Aus = Freigängerin", e.indoor) { onChange(e.copy(indoor = it)) }
            ListItem(
                headlineContent = { Text("Einzugstag („Gotcha Day“)") },
                supportingContent = { Text(e.gotchaDate?.format(dateLong) ?: "Seit wann lebt das Tier bei dir?") },
                leadingContent = { Text("🏡", fontSize = 22.sp) },
                trailingContent = {
                    if (e.gotchaDate != null) IconButton(onClick = { onChange(e.copy(gotchaDate = null)) }) { Icon(Icons.Filled.Close, "Entfernen") }
                },
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onPickGotcha),
            )
        }
        FormCard("Gesundheit & Versorgung") {
            OutlinedTextField(e.favoriteFood, { onChange(e.copy(favoriteFood = it)) }, label = { Text("Lieblingsfutter") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(e.allergies, { onChange(e.copy(allergies = it)) }, label = { Text("Allergien / Unverträglichkeiten") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(e.vet, { onChange(e.copy(vet = it)) }, label = { Text("Tierarzt / Tierärztin") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(e.microchip, { onChange(e.copy(microchip = it)) }, label = { Text("Chipnummer") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SuggestField(value: String, onChange: (String) -> Unit, label: String, suggestions: List<String>) {
    if (suggestions.isEmpty()) {
        OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val filtered = suggestions.filter { value.isBlank() || it.contains(value, ignoreCase = true) }.take(8)
    ExposedDropdownMenuBox(expanded = expanded && filtered.isNotEmpty(), onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value, { onChange(it); expanded = true }, label = { Text(label) }, singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded && filtered.isNotEmpty(), onDismissRequest = { expanded = false }) {
            filtered.forEach { s -> DropdownMenuItem(text = { Text(s) }, onClick = { onChange(s); expanded = false }) }
        }
    }
}

@Composable
private fun FormCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onChange(!checked) }.padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
