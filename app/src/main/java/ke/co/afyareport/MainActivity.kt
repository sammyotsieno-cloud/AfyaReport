package ke.co.afyareport

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ke.co.afyareport.data.Repo
import ke.co.afyareport.domain.DraftStore
import ke.co.afyareport.domain.RegisterPrefs
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.domain.reportCatalog
import ke.co.afyareport.ui.audit.AuditRoute
import ke.co.afyareport.ui.backup.BackupScreen
import ke.co.afyareport.ui.book.BookScreen
import ke.co.afyareport.ui.book.DailyRegisterScreen
import ke.co.afyareport.ui.collect.CollectScreen
import ke.co.afyareport.ui.home.HomeScreen
import ke.co.afyareport.ui.patients.AddPatientScreen
import ke.co.afyareport.ui.patients.EditEnrolmentScreen
import ke.co.afyareport.ui.patients.MergeScreen
import ke.co.afyareport.ui.patients.PatientDetailScreen
import ke.co.afyareport.ui.patients.PatientsScreen
import ke.co.afyareport.ui.patients.PermanentRegisterScreen
import ke.co.afyareport.ui.patients.VisitSummaryScreen
import ke.co.afyareport.ui.report.CountsScreen
import ke.co.afyareport.ui.report.ReportScreen
import ke.co.afyareport.ui.reports.ReportsScreen
import ke.co.afyareport.ui.settings.CompulsoryFieldsScreen
import ke.co.afyareport.ui.settings.SettingsScreen
import ke.co.afyareport.ui.splash.AfyaSplash
import ke.co.afyareport.ui.theme.AfyaTheme
import ke.co.afyareport.ui.theme.IndexTab
import ke.co.afyareport.ui.theme.IndexTabBar
import ke.co.afyareport.ui.visit.VisitFormScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        val app = application as AfyaReportApp
        setContent {
            AfyaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val splash = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        AppNav(app.repo, app.prefs, app.drafts)
                        androidx.compose.animation.AnimatedVisibility(visible = splash.value, exit = fadeOut(tween(350))) {
                            AfyaSplash(onDone = { splash.value = false })
                        }
                    }
                }
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Default.Home),
    Tab("collect", "Data collection", Icons.Default.Edit),
    Tab("reports", "Reporting", Icons.Default.Assessment),
    Tab("audit", "Audit", Icons.Default.CheckCircle)
)

/** Which tab each screen belongs to. Screens not listed here (forms, patient page) hide the bar. */
private val baseTabOf = mapOf(
    "home" to "home", "backup" to "home",
    "collect" to "collect", "compulsory/{registerId}" to "collect", "book" to "collect", "patients" to "collect", "settings" to "collect",
    "reports" to "reports", "report" to "reports", "counts" to "reports",
    "audit" to "audit"
)

/** Every register and report in the catalog gets its bottom-bar tab automatically. */
private val tabOf: Map<String, String> = baseTabOf +
    registerCatalog.flatMap { r -> listOfNotNull(r.openRoute, r.settingsRoute).map { it to "collect" } } +
    reportCatalog.map { it.route to "reports" }

private val roots = setOf("home", "collect", "reports", "audit")

private fun isRootSwitch(a: String?, b: String?) = a in roots && b in roots

private fun visitRoute(entryId: Long, patientNo: String = "", patientId: Long = -1L) =
    "visit/$entryId?patientNo=${Uri.encode(patientNo)}&patientId=$patientId"

@Composable
private fun AppNav(repo: Repo, prefs: RegisterPrefs, drafts: DraftStore) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val selected = tabOf[route]
    val scheme = MaterialTheme.colorScheme
    val compactHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (selected != null && !(compactHeight && route in setOf("book", "patients"))) {
                IndexTabBar(
                    tabs = tabs.map { IndexTab(it.route, it.label, it.icon) },
                    current = selected,
                    onSelect = { r ->
                        if (selected == r) {
                            if (route != r) nav.popBackStack(r, false)
                        } else {
                            nav.navigate(r) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(inner).consumeWindowInsets(inner),
            enterTransition = {
                if (isRootSwitch(initialState.destination.route, targetState.destination.route)) {
                    fadeIn(tween(160))
                } else {
                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(260)) +
                        fadeIn(tween(260))
                }
            },
            exitTransition = {
                if (isRootSwitch(initialState.destination.route, targetState.destination.route)) {
                    fadeOut(tween(100))
                } else {
                    slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Left, tween(260),
                        targetOffset = { it / 5 }
                    ) + fadeOut(tween(200))
                }
            },
            popEnterTransition = {
                if (isRootSwitch(initialState.destination.route, targetState.destination.route)) {
                    fadeIn(tween(160))
                } else {
                    slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right, tween(260),
                        initialOffset = { it / 5 }
                    ) + fadeIn(tween(260))
                }
            },
            popExitTransition = {
                if (isRootSwitch(initialState.destination.route, targetState.destination.route)) {
                    fadeOut(tween(100))
                } else {
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(260)) +
                        fadeOut(tween(200))
                }
            }
        ) {
            composable("home") {
                HomeScreen(
                    repo = repo,
                    drafts = drafts,
                    onContinueDraft = { nav.navigate(visitRoute(0L)) },
                    onAddVisit = { nav.navigate(visitRoute(0L)) },
                    onReport = { nav.navigate("report") },
                    onOpen = { r -> nav.navigate(r) },
                    onBackup = { nav.navigate("backup") }
                )
            }
            composable("collect") {
                CollectScreen(repo = repo, onOpen = { r -> nav.navigate(r) })
            }
            composable("reports") {
                ReportsScreen(onOpen = { r -> nav.navigate(r) })
            }
            composable("book") {
                DailyRegisterScreen(
                    repo = repo,
                    onEditVisit = { id -> nav.navigate(visitRoute(id)) },
                    onBack = { nav.popBackStack() },
                    onOpenPatient = { id -> nav.navigate("patient/$id") },
                    onAdd = { nav.navigate(visitRoute(0L)) }
                )
            }
            composable(
                route = "visit/{entryId}?patientNo={patientNo}&patientId={patientId}",
                arguments = listOf(
                    navArgument("entryId") { type = NavType.LongType },
                    navArgument("patientNo") { type = NavType.StringType; defaultValue = "" },
                    navArgument("patientId") { type = NavType.LongType; defaultValue = -1L }
                )
            ) { be ->
                VisitFormScreen(
                    entryId = be.arguments?.getLong("entryId") ?: 0L,
                    startPatientNo = be.arguments?.getString("patientNo") ?: "",
                    startPatientId = be.arguments?.getLong("patientId") ?: -1L,
                    repo = repo,
                    prefs = prefs,
                    drafts = drafts,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("patients") {
                PermanentRegisterScreen(
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onOpenPatient = { id -> nav.navigate("patient/$id") },
                    onAdd = { nav.navigate("addpatient") }
                )
            }
            composable(
                route = "patient/{patientId}",
                arguments = listOf(navArgument("patientId") { type = NavType.LongType })
            ) { be ->
                PatientDetailScreen(
                    patientId = be.arguments?.getLong("patientId") ?: 0L,
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onOpenVisit = { id -> nav.navigate("visitsummary/$id") },
                    onAddVisit = { no -> nav.navigate(visitRoute(0L, no, be.arguments?.getLong("patientId") ?: -1L)) },
                    onEditEnrolment = { nav.navigate("enrolment/${be.arguments?.getLong("patientId") ?: 0L}") }
                )
            }
            composable(
                route = "visitsummary/{entryId}",
                arguments = listOf(navArgument("entryId") { type = NavType.LongType })
            ) { be ->
                VisitSummaryScreen(
                    entryId = be.arguments?.getLong("entryId") ?: 0L,
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onEdit = { id -> nav.navigate(visitRoute(id)) }
                )
            }
            composable(
                route = "enrolment/{patientId}",
                arguments = listOf(navArgument("patientId") { type = NavType.LongType })
            ) { be ->
                EditEnrolmentScreen(
                    patientId = be.arguments?.getLong("patientId") ?: 0L,
                    repo = repo,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("addpatient") {
                AddPatientScreen(
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onSaved = { id ->
                        nav.popBackStack()
                        nav.navigate("patient/$id")
                    }
                )
            }
            composable("report") {
                ReportScreen(
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onCounts = { nav.navigate("counts") }
                )
            }
            composable("counts") {
                CountsScreen(repo = repo, onBack = { nav.popBackStack() })
            }
            composable("audit") {
                AuditRoute(
                    repo = repo,
                    onBack = { nav.popBackStack() },
                    onOpenRegister = { nav.navigate("book") },
                    onOpenPatient = { id -> nav.navigate("patient/$id") },
                    onMerge = { a, b, v -> nav.navigate("merge/$a?b=$b&visit=$v") }
                )
            }
            composable(
                route = "merge/{a}?b={b}&visit={visit}",
                arguments = listOf(
                    navArgument("a") { type = NavType.LongType },
                    navArgument("b") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("visit") { type = NavType.LongType; defaultValue = 0L }
                )
            ) { be ->
                MergeScreen(
                    repo = repo,
                    aId = be.arguments?.getLong("a") ?: 0L,
                    bId = be.arguments?.getLong("b") ?: 0L,
                    visitId = be.arguments?.getLong("visit") ?: 0L,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("backup") {
                BackupScreen(onBack = { nav.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(prefs = prefs, onBack = { nav.popBackStack() })
            }
            composable(
                route = "compulsory/{registerId}",
                arguments = listOf(navArgument("registerId") { type = NavType.StringType })
            ) { be ->
                CompulsoryFieldsScreen(
                    registerId = be.arguments?.getString("registerId") ?: "",
                    onBack = { nav.popBackStack() }
                )
            }
        }
    }
}
