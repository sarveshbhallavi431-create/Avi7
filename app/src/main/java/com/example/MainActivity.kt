package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ApkModViewModel
import com.example.ui.screens.DiffScreen
import com.example.ui.screens.GradleScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.ModifierScreen
import com.example.ui.theme.ApkModTheme

const val ROUTE_INSPECT = "inspect"
const val ROUTE_MODIFY = "modify"
const val ROUTE_GRADLE = "gradle"
const val ROUTE_DIFF = "diff"

private data class WorkbenchNavDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val systemDark = isSystemInDarkTheme()
      var useDarkTheme by rememberSaveable { mutableStateOf(true) }
      // Respect user toggle; default to crisp developer dark theme
      LaunchedEffect(systemDark) {
        // Keep initial dark workbench look unless user toggles
      }
      ApkModTheme(darkTheme = useDarkTheme) {
        ApkModWorkbenchApp(
          isDarkTheme = useDarkTheme,
          onToggleTheme = { useDarkTheme = !useDarkTheme },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkModWorkbenchApp(
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  viewModel: ApkModViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current

  val openApkLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      viewModel.inspectDocumentUri(uri)
    }
  }

  val exportApkLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportModifiedApk(uri)
    }
  }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  val destinations = remember {
    listOf(
      WorkbenchNavDestination(
        route = ROUTE_INSPECT,
        labelRes = R.string.nav_inspect,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
      ),
      WorkbenchNavDestination(
        route = ROUTE_MODIFY,
        labelRes = R.string.nav_modify,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
      ),
      WorkbenchNavDestination(
        route = ROUTE_GRADLE,
        labelRes = R.string.nav_gradle,
        selectedIcon = Icons.Filled.Code,
        unselectedIcon = Icons.Outlined.Code,
      ),
      WorkbenchNavDestination(
        route = ROUTE_DIFF,
        labelRes = R.string.nav_diff,
        selectedIcon = Icons.Filled.CompareArrows,
        unselectedIcon = Icons.Outlined.CompareArrows,
      ),
    )
  }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        CenterAlignedTopAppBar(
          title = {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
            )
          },
          actions = {
            IconButton(
              onClick = onToggleTheme,
              modifier = Modifier
                .size(48.dp)
                .testTag("toggle_theme_button"),
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = if (isDarkTheme) "Switch to light theme" else "Switch to dark theme",
              )
            }
          },
          colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
        )
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            destinations.forEach { dest ->
              val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag("nav_tab_${dest.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            destinations.forEach { dest ->
              val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag("rail_tab_${dest.route}"),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = ROUTE_INSPECT,
          modifier = Modifier.weight(1f),
        ) {
          composable(ROUTE_INSPECT) {
            InspectorScreen(
              uiState = uiState,
              onPickApkFile = {
                openApkLauncher.launch(
                  arrayOf(
                    "application/vnd.android.package-archive",
                    "application/octet-stream",
                    "*/*",
                  ),
                )
              },
              onLoadSelfApk = { viewModel.inspectSelfApk() },
              onOpenAppPicker = { viewModel.loadLauncherApps() },
              onSelectInstalledApp = { app -> viewModel.inspectInstalledApp(app) },
              onUpdateSearch = { query -> viewModel.updateEntrySearch(query) },
              onGoToModify = { navigateToTab(ROUTE_MODIFY) },
            )
          }

          composable(ROUTE_MODIFY) {
            ModifierScreen(
              uiState = uiState,
              onUpdateSuffix = { suffix ->
                viewModel.updateConfig { it.copy(applicationIdSuffix = suffix) }
              },
              onUpdateVersionName = { ver ->
                viewModel.updateConfig { it.copy(versionNameOverride = ver) }
              },
              onIncrementVersionCode = {
                viewModel.updateConfig { it.copy(versionCodeDelta = it.versionCodeDelta + 1) }
              },
              onSelectBuildType = { type ->
                viewModel.updateConfig { it.copy(buildType = type) }
              },
              onToggleAbi = { abi -> viewModel.toggleAbi(abi) },
              onToggleStripDebug = { checked ->
                viewModel.updateConfig { it.copy(stripDebugMetadata = checked) }
              },
              onToggleStripSignatures = { checked ->
                viewModel.updateConfig { it.copy(stripSignatures = checked) }
              },
              onToggleInjectStamp = { checked ->
                viewModel.updateConfig { it.copy(injectBuildStamp = checked) }
              },
              onSelectCompressionLevel = { level ->
                viewModel.updateConfig { it.copy(compressionLevel = level) }
              },
              onResetDefaults = { viewModel.resetConfigToDefaults() },
              onBuildModifiedApk = { viewModel.buildModifiedApk() },
              onExportModifiedApk = { suggestedName ->
                exportApkLauncher.launch(suggestedName)
              },
              onViewDiff = { navigateToTab(ROUTE_DIFF) },
            )
          }

          composable(ROUTE_GRADLE) {
            GradleScreen(
              uiState = uiState,
              onToggleMinify = { enabled ->
                viewModel.updateConfig { it.copy(minifyEnabled = enabled) }
              },
              onToggleShrinkResources = { enabled ->
                viewModel.updateConfig { it.copy(shrinkResources = enabled) }
              },
              onToggleCrunchPngs = { enabled ->
                viewModel.updateConfig { it.copy(crunchPngs = enabled) }
              },
              onToggleAbiSplits = { enabled ->
                viewModel.updateConfig { it.copy(abiSplitsEnabled = enabled) }
              },
              onCopyText = { label, content ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(label, content))
                viewModel.postStatus("Copied $label to clipboard")
              },
              onShareText = { subject, content ->
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, subject)
                  putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(sendIntent, subject))
              },
            )
          }

          composable(ROUTE_DIFF) {
            DiffScreen(
              uiState = uiState,
              filteredDiffs = viewModel.filteredDiffItems(),
              onUpdateSearch = { query -> viewModel.updateDiffSearch(query) },
              onSelectFilter = { filter -> viewModel.updateDiffFilter(filter) },
              onGoToModify = { navigateToTab(ROUTE_MODIFY) },
              onExportApk = { suggestedName ->
                exportApkLauncher.launch(suggestedName)
              },
            )
          }
        }
      }
    }
  }
}
