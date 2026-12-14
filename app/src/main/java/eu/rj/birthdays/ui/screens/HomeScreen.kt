package eu.rj.birthdays.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.dateWeekday
import eu.rj.birthdays.data.dateWeekdayShort
import eu.rj.birthdays.data.daysUntil
import eu.rj.birthdays.data.humanYears
import eu.rj.birthdays.data.nextBirthday
import eu.rj.birthdays.data.turning
import eu.rj.birthdays.ui.components.Avatar
import eu.rj.birthdays.ui.components.ConfettiOverlay
import eu.rj.birthdays.ui.components.PressableCard
import eu.rj.birthdays.ui.components.kindPolygon
import eu.rj.birthdays.ui.components.rememberBreathingShape
import eu.rj.birthdays.ui.components.sharedBounds
import eu.rj.birthdays.ui.theme.kindColors
import java.time.LocalDate
import kotlin.math.roundToInt

enum class HomeFilter(val label: String, val emoji: String) {
    ALL("Alle", "✨"), HUMAN("Menschen", "🧑"), CAT("Katzen", "🐱"), PETS("Tiere", "🐾");

    fun matches(e: Entry) = when (this) {
        ALL -> true
        HUMAN -> e.kind == Kind.HUMAN
        CAT -> e.kind == Kind.CAT
        PETS -> e.kind == Kind.DOG || e.kind == Kind.PET
    }
}

private data class Section(val title: String, val items: List<Entry>)

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onCreate: (Kind) -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val entries by repo.entries.collectAsStateWithLifecycle()
    val settings by repo.settings.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    var confetti by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    val today = LocalDate.now()

    BackHandler(fabOpen) { fabOpen = false }

    val sorted = remember(entries) { entries.sortedWith(compareBy<Entry> { it.daysUntil() }.thenBy { it.name.lowercase() }) }
    val visible = remember(sorted, filter, favoritesOnly, query) {
        sorted.filter { filter.matches(it) && (!favoritesOnly || it.favorite) }
            .filter { query.isBlank() || it.name.contains(query, true) || it.nickname.contains(query, true) || it.subtitle.contains(query, true) }
    }
    val todays = remember(sorted) { sorted.filter { it.daysUntil() == 0 } }
    val hero = todays.firstOrNull() ?: sorted.firstOrNull()

    val sections = remember(visible) {
        val groups = linkedMapOf<String, MutableList<Entry>>()
        visible.forEach { e ->
            val d = e.daysUntil()
            val key = when {
                d == 0 -> "🎉  Heute"
                d <= 7 -> "Diese Woche"
                d <= 31 -> "In den nächsten Wochen"
                d <= 92 -> "Demnächst"
                else -> "Später im Jahr"
            }
            groups.getOrPut(key) { mutableListOf() } += e
        }
        groups.map { Section(it.key, it.value) }
    }

    LaunchedEffect(todays.size) { if (todays.isNotEmpty() && settings.confetti) confetti++ }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                LargeFlexibleTopAppBar(
                    title = { Text("Jessys Geburtstage") },
                    subtitle = { Text(today.format(dateWeekday)) },
                    actions = {
                        IconToggleButton(checked = favoritesOnly, onCheckedChange = {
                            favoritesOnly = it; haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                        }) {
                            Icon(if (favoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Nur Liebste")
                        }
                        IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                            Icon(if (searching) Icons.Filled.Close else Icons.Filled.Search, "Suchen")
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "search") {
                    AnimatedVisibility(searching, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text("Name, Spitzname oder Rasse suchen …") },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            singleLine = true, shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        )
                    }
                }
                if (hero != null && !searching) {
                    item(key = "hero") {
                        HeroCard(hero, todays.size, onClick = {
                            if (hero.daysUntil() == 0) confetti++
                            onOpen(hero.id)
                        })
                    }
                    item(key = "stats") { StatsRow(entries) }
                }
                if (entries.isNotEmpty()) {
                    item(key = "filter") {
                        FilterGroup(filter) { filter = it; haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                    }
                }
                if (entries.isEmpty()) {
                    item(key = "empty") { EmptyState { fabOpen = true } }
                } else if (visible.isEmpty()) {
                    item(key = "none") {
                        Text(
                            "Keine Treffer 🔍", style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                }
                sections.forEach { section ->
                    item(key = "h_${section.title}") {
                        Text(
                            section.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.animateItem().padding(start = 8.dp, top = 14.dp, bottom = 2.dp),
                        )
                    }
                    items(section.items, key = { it.id }) { e ->
                        BirthdayRow(e, Modifier.animateItem()) { onOpen(e.id) }
                    }
                }
            }
        }

        // Expressive FAB-Menü
        val fabVisible by remember { derivedStateOf { true } }
        FloatingActionButtonMenu(
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 8.dp),
            expanded = fabOpen,
            button = {
                ToggleFloatingActionButton(
                    modifier = Modifier.animateFloatingActionButton(visible = fabVisible, alignment = Alignment.BottomEnd),
                    checked = fabOpen,
                    onCheckedChange = { fabOpen = it; haptics.performHapticFeedback(HapticFeedbackType.ContextClick) },
                ) {
                    val icon = if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Rounded.Add
                    Icon(icon, "Neuer Geburtstag", Modifier.animateIcon({ checkedProgress }))
                }
            },
        ) {
            listOf(Kind.PET, Kind.DOG, Kind.CAT, Kind.HUMAN).forEach { k ->
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; onCreate(k) },
                    icon = { Text(k.emoji, fontSize = 20.sp) },
                    text = { Text(if (k == Kind.HUMAN) "Lieblingsmensch" else k.label) },
                )
            }
        }

        ConfettiOverlay(confetti)
    }
}

@Composable
private fun HeroCard(e: Entry, todayCount: Int, onClick: () -> Unit) {
    val days = e.daysUntil()
    val isToday = days == 0
    val cs = MaterialTheme.colorScheme
    val gradient = if (isToday) listOf(cs.primary, cs.tertiary) else listOf(cs.primaryContainer, cs.secondaryContainer)
    val onColor = if (isToday) cs.onPrimary else cs.onPrimaryContainer
    PressableCard(onClick = onClick, color = cs.surface, shape = MaterialTheme.shapes.extraLarge) {
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(gradient)).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val breathing = rememberBreathingShape(kindPolygon(e.kind), if (isToday) MaterialShapes.SoftBurst else MaterialShapes.Cookie12Sided)
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(128.dp).clip(breathing).background(onColor.copy(alpha = 0.14f)))
                    Avatar(e, 104.dp, shape = CircleShape)
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            isToday && todayCount > 1 -> "Heute feiern $todayCount!"
                            isToday -> "Heute ist der große Tag!"
                            else -> "Nächster Geburtstag"
                        },
                        style = MaterialTheme.typography.labelLarge, color = onColor.copy(alpha = 0.8f),
                    )
                    Text(
                        e.nickname.ifBlank { e.name }, style = MaterialTheme.typography.headlineMedium, color = onColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    val t = e.turning()
                    Text(
                        buildString {
                            if (t != null) append("wird $t") else append("hat Geburtstag")
                            if (!isToday) append(" · ${e.nextBirthday().format(dateWeekdayShort)}")
                        },
                        style = MaterialTheme.typography.bodyMedium, color = onColor.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (isToday) {
                        val pulse = rememberInfiniteTransition(label = "pulse")
                        val s by pulse.animateFloat(1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s")
                        Text("🎂🎉🥳", fontSize = 30.sp, modifier = Modifier.graphicsLayer { scaleX = s; scaleY = s })
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularWavyProgressIndicator(
                                    progress = { (1f - days / 365f).coerceIn(0.02f, 1f) },
                                    modifier = Modifier.size(64.dp),
                                    color = cs.primary, trackColor = onColor.copy(alpha = 0.15f),
                                )
                                val animated by animateIntAsState(days, label = "days")
                                Text("$animated", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onColor)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(if (days == 1) "Tag\nnoch" else "Tage\nnoch", style = MaterialTheme.typography.labelLarge, color = onColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsRow(entries: List<Entry>) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val month = LocalDate.now().monthValue
        StatChip("🎈", entries.count { it.nextBirthday().monthValue == month && it.nextBirthday().year == LocalDate.now().year }, "diesen Monat")
        StatChip("🧑", entries.count { it.kind == Kind.HUMAN }, "Menschen")
        StatChip("🐱", entries.count { it.kind == Kind.CAT }, "Katzen")
        val pets = entries.count { it.kind == Kind.DOG || it.kind == Kind.PET }
        if (pets > 0) StatChip("🐾", pets, "Tiere")
    }
}

@Composable
private fun StatChip(emoji: String, count: Int, label: String) {
    val animated by animateIntAsState(count, label = "count")
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji)
            Spacer(Modifier.width(6.dp))
            Text("$animated", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilterGroup(selected: HomeFilter, onSelect: (HomeFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val options = HomeFilter.entries
        options.forEachIndexed { i, f ->
            ToggleButton(
                checked = selected == f,
                onCheckedChange = { onSelect(f) },
                modifier = Modifier.weight(if (selected == f) 1.35f else 1f).animateContentSize(),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                Text(if (selected == f) "${f.emoji} ${f.label}" else f.label, maxLines = 1, overflow = TextOverflow.Clip, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun BirthdayRow(e: Entry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val days = e.daysUntil()
    val (container, onContainer) = kindColors(e.kind)
    PressableCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(e, 60.dp, Modifier.sharedBounds("avatar_${e.id}"))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.name.ifBlank { "Ohne Namen" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (e.favorite) Text(" 💖", fontSize = 14.sp)
                }
                Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val t = e.turning()
                Text(
                    buildString {
                        append(e.nextBirthday().format(dateWeekdayShort))
                        if (t != null) append(" · wird $t")
                        e.humanYears()?.let { append(" (≈ ${it.roundToInt()} MJ)") }
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(58.dp).clip(if (days == 0) MaterialShapes.SoftBurst.toShape() else MaterialShapes.Cookie4Sided.toShape())
                    .background(if (days == 0) MaterialTheme.colorScheme.primary else container),
                contentAlignment = Alignment.Center,
            ) {
                if (days == 0) Text("🎉", fontSize = 24.sp)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$days", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onContainer, lineHeight = 22.sp)
                    Text(if (days == 1) "Tag" else "Tage", style = MaterialTheme.typography.labelSmall, color = onContainer)
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = rememberBreathingShape(MaterialShapes.Cookie9Sided, MaterialShapes.Flower, 3200)
        Box(Modifier.size(180.dp).clip(shape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Text("🎂", fontSize = 72.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text("Noch keine Geburtstage", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Trag deine Lieblingsmenschen, Katzen und alle anderen Fellnasen ein – die App erinnert dich rechtzeitig. 💕",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(20.dp))
        FilledTonalButton(onClick = onAdd) { Text("Ersten Geburtstag eintragen") }
    }
}
