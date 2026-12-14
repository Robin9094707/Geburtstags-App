package eu.rj.birthdays

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.notify.Reminders
import eu.rj.birthdays.ui.components.LocalNavScope
import eu.rj.birthdays.ui.components.LocalSharedScope
import eu.rj.birthdays.ui.screens.CalendarScreen
import eu.rj.birthdays.ui.screens.DetailScreen
import eu.rj.birthdays.ui.screens.EditorScreen
import eu.rj.birthdays.ui.screens.HomeScreen
import eu.rj.birthdays.ui.screens.SettingsScreen
import eu.rj.birthdays.ui.theme.BirthdayTheme

class MainActivity : ComponentActivity() {
    private val openEntry = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
        openEntry.value = intent?.getStringExtra(Reminders.EXTRA_ENTRY)
        setContent {
            val repo = Repository.get(LocalContext.current)
            val settings by repo.settings.collectAsStateWithLifecycle()
            BirthdayTheme(settings) { AppRoot(openEntry) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_ENTRY)?.let { openEntry.value = it }
    }
}

object Routes {
    const val MAIN = "main"
    const val DETAIL = "detail/{id}"
    const val EDIT = "edit/{id}/{kind}"
    fun detail(id: String) = "detail/$id"
    fun edit(id: String) = "edit/$id/HUMAN"
    fun create(kind: Kind) = "edit/new/${kind.name}"
}

@Composable
private fun AppRoot(openEntry: MutableState<String?>) {
    val nav = rememberNavController()
    LaunchedEffect(openEntry.value) {
        openEntry.value?.let { nav.navigate(Routes.detail(it)) { launchSingleTop = true }; openEntry.value = null }
    }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this) {
            NavHost(
                navController = nav,
                startDestination = Routes.MAIN,
                enterTransition = { slideInHorizontally(spatial) { it / 4 } + fadeIn(tween(220, 60)) },
                exitTransition = { slideOutHorizontally(spatial) { -it / 8 } + fadeOut(tween(160)) },
                popEnterTransition = { slideInHorizontally(spatial) { -it / 8 } + fadeIn(tween(220, 60)) },
                popExitTransition = { slideOutHorizontally(spatial) { it / 4 } + fadeOut(tween(160)) },
            ) {
                composable(Routes.MAIN) {
                    CompositionLocalProvider(LocalNavScope provides this) { MainTabs(nav) }
                }
                composable(Routes.DETAIL) { backStack ->
                    val id = backStack.arguments?.getString("id").orEmpty()
                    CompositionLocalProvider(LocalNavScope provides this) {
                        DetailScreen(
                            id = id,
                            onBack = { nav.popBackStack() },
                            onEdit = { nav.navigate(Routes.edit(id)) },
                        )
                    }
                }
                composable(Routes.EDIT) { backStack ->
                    val id = backStack.arguments?.getString("id").orEmpty()
                    val kind = runCatching { Kind.valueOf(backStack.arguments?.getString("kind").orEmpty()) }.getOrDefault(Kind.HUMAN)
                    CompositionLocalProvider(LocalNavScope provides this) {
                        EditorScreen(
                            id = id.takeIf { it != "new" },
                            initialKind = kind,
                            onClose = { nav.popBackStack() },
                            onSaved = { savedId, isNew ->
                                nav.popBackStack()
                                if (isNew) nav.navigate(Routes.detail(savedId))
                            },
                            onDeleted = { nav.popBackStack(Routes.MAIN, inclusive = false) },
                        )
                    }
                }
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("Übersicht", Icons.Outlined.Cake, Icons.Filled.Cake),
    CALENDAR("Kalender", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    SETTINGS("Einstellungen", Icons.Outlined.Settings, Icons.Filled.Settings),
}

@Composable
private fun MainTabs(nav: NavHostController) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    Scaffold(
        bottomBar = {
            ShortNavigationBar {
                Tab.entries.forEach { t ->
                    ShortNavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(if (tab == t) t.selectedIcon else t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(tween(220, 90)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220, 90)))
                    .togetherWith(fadeOut(tween(90)) + scaleOut(targetScale = 1.02f, animationSpec = tween(90)))
            },
            label = "tabs",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            Box(
                Modifier.fillMaxSize()
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())),
            ) {
                when (current) {
                    Tab.HOME -> HomeScreen(
                        onOpen = { nav.navigate(Routes.detail(it)) },
                        onCreate = { nav.navigate(Routes.create(it)) },
                    )
                    Tab.CALENDAR -> CalendarScreen(onOpen = { nav.navigate(Routes.detail(it)) })
                    Tab.SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}
