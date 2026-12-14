package eu.rj.birthdays.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.daysUntil
import eu.rj.birthdays.data.german
import eu.rj.birthdays.data.nextBirthday
import eu.rj.birthdays.data.turning
import eu.rj.birthdays.ui.components.Avatar
import eu.rj.birthdays.ui.components.PressableCard
import eu.rj.birthdays.ui.theme.kindColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month

private fun monthEmoji(m: Month) = when (m) {
    Month.JANUARY -> "❄️"; Month.FEBRUARY -> "💝"; Month.MARCH -> "🌱"; Month.APRIL -> "🌷"
    Month.MAY -> "🌸"; Month.JUNE -> "☀️"; Month.JULY -> "🍉"; Month.AUGUST -> "🌻"
    Month.SEPTEMBER -> "🍎"; Month.OCTOBER -> "🎃"; Month.NOVEMBER -> "🍂"; Month.DECEMBER -> "🎄"
}

@Composable
fun CalendarScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val entries by repo.entries.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val months = remember(today.monthValue) { List(12) { today.month.plus(it.toLong()) } }
    val byMonth = remember(entries) { entries.groupBy { it.birthDate.month }.mapValues { (_, l) -> l.sortedBy { it.birthDate.dayOfMonth } } }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Jahreskalender") },
                subtitle = { Text("${entries.size} Geburtstage im Jahr") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "grid") {
                YearGrid(months, byMonth, today) { idx -> scope.launch { listState.animateScrollToItem(idx + 1) } }
            }
            months.forEach { m ->
                val list = byMonth[m].orEmpty()
                item(key = m.name) {
                    MonthCard(m, list, isCurrent = m == today.month, onOpen = onOpen)
                }
            }
        }
    }
}

@Composable
private fun YearGrid(months: List<Month>, byMonth: Map<Month, List<Entry>>, today: LocalDate, onPick: (Int) -> Unit) {
    val max = (byMonth.values.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        months.chunked(4).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chunk.forEachIndexed { col, m ->
                    val count = byMonth[m]?.size ?: 0
                    val intensity = count / max.toFloat()
                    val cs = MaterialTheme.colorScheme
                    val bg = when {
                        m == today.month -> cs.primary
                        count == 0 -> cs.surfaceContainerLow
                        else -> androidx.compose.ui.graphics.lerp(cs.secondaryContainer, cs.primaryContainer, intensity)
                    }
                    val fg = if (m == today.month) cs.onPrimary else cs.onSurface
                    PressableCard(
                        onClick = { onPick(row * 4 + col) },
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        color = bg,
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(monthEmoji(m), fontSize = 18.sp)
                            Text(m.german().take(3), style = MaterialTheme.typography.labelLarge, color = fg)
                            if (count > 0) Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCard(m: Month, list: List<Entry>, isCurrent: Boolean, onOpen: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = if (isCurrent) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(monthEmoji(m), fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Text(m.german(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (isCurrent) Text("Jetzt", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }
            if (list.isEmpty()) {
                Text("Keine Geburtstage", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
            list.forEach { e ->
                Spacer(Modifier.height(8.dp))
                val (container, onContainer) = kindColors(e.kind)
                PressableCard(onClick = { onOpen(e.id) }, color = cs.surface.copy(alpha = 0.7f), shape = MaterialTheme.shapes.large) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(MaterialShapes.Cookie7Sided.toShape()).background(container), contentAlignment = Alignment.Center) {
                            Text("${e.birthDate.dayOfMonth}", fontWeight = FontWeight.Bold, color = onContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Avatar(e, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val t = e.turning()
                            Text(
                                listOfNotNull(e.subtitle, t?.let { "wird $it" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val d = e.daysUntil()
                        Text(if (d == 0) "🎉" else "${d}T", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    }
                }
            }
        }
    }
}
