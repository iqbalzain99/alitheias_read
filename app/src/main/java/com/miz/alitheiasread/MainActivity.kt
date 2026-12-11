package com.miz.alitheiasread

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.miz.alitheiasread.data.AppDatabase
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.network.OpenLibraryClient
import com.miz.alitheiasread.ui.detail.BookDetailScreen
import com.miz.alitheiasread.ui.library.AddBookScreen
import com.miz.alitheiasread.ui.library.LibraryScreen
import com.miz.alitheiasread.ui.reader.ReaderPrefs
import com.miz.alitheiasread.ui.reader.ReaderScreen
import com.miz.alitheiasread.ui.search.SearchScreen
import com.miz.alitheiasread.data.CoverLookupStore
import com.miz.alitheiasread.ui.settings.ReadingGoalStore
import com.miz.alitheiasread.ui.settings.SettingsScreen
import com.miz.alitheiasread.ui.stats.StatsScreen
import com.miz.alitheiasread.ui.theme.AlitheiasReadTheme
import com.miz.alitheiasread.ui.theme.ThemeMode
import com.miz.alitheiasread.ui.theme.ThemeStore
import com.miz.alitheiasread.ui.timer.TimerScreen
import com.miz.alitheiasread.ui.timeline.TimelineScreen
import com.miz.alitheiasread.ui.wrap.YearlyWrapScreen
class AppContainer(context: Context) {
    private val db = AppDatabase.get(context)

    val repository: BookRepository = BookRepository(
        db,
        db.bookDao(),
        OpenLibraryClient.service,
        db.readingSessionDao(),
        db.memoDao()
    )
}

class MainActivity : ComponentActivity() {
    private val container by lazy { AppContainer(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeStore.init(this)
        ReadingGoalStore.init(this)
        ReaderPrefs.init(this)
        CoverLookupStore.init(this)
        enableEdgeToEdge()
        setContent {
            val mode by ThemeStore.mode.collectAsStateWithLifecycle()
            val darkTheme = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AlitheiasReadTheme(darkTheme = darkTheme) {
                AlitheiasReadApp(container.repository)
            }
        }
    }
}

@Composable
fun AlitheiasReadApp(repository: BookRepository) {
    val navController = rememberNavController()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.LIBRARY) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    // Reader and timer draw their own chrome edge-to-edge; the tab bar would just
    // cover the page and steal the bottom strip.
    val immersive = route?.startsWith("reader/") == true || route?.startsWith("timer/") == true

    LaunchedEffect(route) {
        AppTab.fromRoute(route)?.let { currentTab = it }
    }

    Box(Modifier.fillMaxSize()) {
        // ponytail: fixed Material3 nav-bar height; NavigationBar exposes no
        // padding callback. Revisit if it ever does or if rail layout must differ.
        NavHost(
            navController = navController,
            startDestination = AppTab.LIBRARY.route,
            modifier = if (immersive) Modifier else Modifier.padding(bottom = 80.dp)
        ) {
            composable(AppTab.LIBRARY.route) {
                LibraryScreen(
                    repository = repository,
                    onOpenBook = { navController.navigate("detail/$it") },
                    onSettings = { navController.navigate("settings") },
                    onAdd = { navController.navigate("add") }
                )
            }
            composable(AppTab.TIMELINE.route) {
                TimelineScreen(repository)
            }
            composable(AppTab.SEARCH.route) {
                SearchScreen(repository)
            }
            composable(AppTab.STATS.route) {
                StatsScreen(
                    repository = repository,
                    onOpenWrap = { navController.navigate("wrap") }
                )
            }
            composable("wrap") {
                YearlyWrapScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("detail/{bookId}") { entry ->
                val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: return@composable
                BookDetailScreen(
                    repository = repository,
                    bookId = bookId,
                    onBack = { navController.popBackStack() },
                    onRead = { navController.navigate("reader/$bookId") },
                    onTimer = { navController.navigate("timer/$bookId") }
                )
            }
            composable("timer/{bookId}") { entry ->
                val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: return@composable
                TimerScreen(
                    repository = repository,
                    bookId = bookId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SettingsScreen(repository = repository, onBack = { navController.popBackStack() })
            }
            composable("add") {
                AddBookScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onAdded = { navController.popBackStack() }
                )
            }
            composable("reader/{bookId}") { entry ->
                val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: return@composable
                ReaderScreen(
                    repository = repository,
                    bookId = bookId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        if (!immersive) {
            NavigationBar(Modifier.align(Alignment.BottomCenter)) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == currentTab,
                        onClick = {
                            // No saveState/restoreState: a saved Library stack resurrected the
                            // Settings screen when the Library tab was tapped again.
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id)
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    }
}

enum class AppTab(val label: String, val icon: ImageVector, val route: String) {
    LIBRARY("Library", Icons.Filled.Home, "library"),
    TIMELINE("Timeline", Icons.AutoMirrored.Filled.List, "timeline"),
    SEARCH("Search", Icons.Filled.Search, "search"),
    STATS("Stats", Icons.Filled.DateRange, "stats");

    companion object {
        fun fromRoute(route: String?): AppTab? = entries.firstOrNull { it.route == route }
    }
}
