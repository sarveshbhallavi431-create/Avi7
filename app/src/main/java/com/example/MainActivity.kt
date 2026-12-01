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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cloud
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.CloudSyncRepository
import com.example.ui.ApkModViewModel
import com.example.ui.CloudSyncViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.CloudSyncScreen
import com.example.ui.screens.DiffScreen
import com.example.ui.screens.GradleScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.ModifierScreen
import com.example.ui.theme.ApkModTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_INSPECT = "inspect"
const val ROUTE_MODIFY = "modify"
const val ROUTE_GRADLE = "gradle"
const val ROUTE_DIFF = "diff"
const val ROUTE_CLOUD = "cloud"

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
      var useDarkTheme by rememberSaveable { mutableStateOf(true) }
      ApkModTheme(darkTheme = useDarkTheme) {
        AppNavigation(
          isDarkTheme = useDarkTheme,
          onToggleTheme = { useDarkTheme = !useDarkTheme },
        )
      }
    }
  }
}

@Composable
fun AppNavigation(
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  auth: FirebaseAuth = Firebase.auth,
) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(
      onAuthSuccess = {
        // authStateFlow() automatically transitions to authenticated UI
      },
    )
  } else {
    val uid = user.uid
    key(uid) {
      ApkModWorkbenchApp(
        currentUserId = uid,
        userEmail = user.email,
        userDisplayName = user.displayName,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkModWorkbenchApp(
  currentUserId: String,
  userEmail: String?,
  userDisplayName: String?,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
) {
  val viewModel: ApkModViewModel = viewModel(
    key = "apk_mod_$currentUserId",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        ApkModViewModel(app)
      }
    },
  )

  val cloudViewModel: CloudSyncViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        CloudSyncViewModel(CloudSyncRepository(db), currentUserId)
      }
    },
  )

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val profilesState by cloudViewModel.profilesState.collectAsStateWithLifecycle()
  val buildRecordsState by cloudViewModel.buildRecordsState.collectAsStateWithLifecycle()
  val isSavingCloud by cloudViewModel.isSaving.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var lastLoggedBuildAt by rememberSaveable(currentUserId) { mutableLongStateOf(0L) }

  LaunchedEffect(uiState.buildResult?.generatedAtMillis) {
    val result = uiState.buildResult ?: return@LaunchedEffect
    val report = uiState.currentReport ?: return@LaunchedEffect
    if (result.generatedAtMillis > lastLoggedBuildAt) {
      lastLoggedBuildAt = result.generatedAtMillis
      cloudViewModel.recordBuild(report, uiState.modConfig, result)
    }
  }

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

  val exportSourceApkLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportSourceApk(uri)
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
      WorkbenchNavDestination(
        route = ROUTE_CLOUD,
        labelRes = R.string.nav_cloud,
        selectedIcon = Icons.Filled.Cloud,
        unselectedIcon = Icons.Outlined.Cloud,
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
              onExportSourceApk = { suggestedName ->
                exportSourceApkLauncher.launch(suggestedName)
              },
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

          composable(ROUTE_CLOUD) {
            CloudSyncScreen(
              userEmail = userEmail,
              userDisplayName = userDisplayName,
              profilesState = profilesState,
              buildRecordsState = buildRecordsState,
              isSaving = isSavingCloud,
              canSyncCurrentBuild = uiState.buildResult != null && uiState.currentReport != null,
              onSavePreset = { name ->
                cloudViewModel.savePreset(name, uiState.modConfig) { res ->
                  res.onSuccess { viewModel.postStatus("Saved preset \"$name\" to cloud") }
                    .onFailure { err -> viewModel.postStatus(err.message ?: "Failed to save preset") }
                }
              },
              onApplyPreset = { profile ->
                val applied = profile.toApkModConfig()
                viewModel.updateConfig { applied }
                viewModel.postStatus("Applied preset \"${profile.name}\"")
                navigateToTab(ROUTE_MODIFY)
              },
              onRenamePreset = { id, newName ->
                cloudViewModel.renamePreset(id, newName) { res ->
                  res.onSuccess { viewModel.postStatus("Renamed preset to \"$newName\"") }
                    .onFailure { err -> viewModel.postStatus(err.message ?: "Failed to rename preset") }
                }
              },
              onDeletePreset = { id ->
                cloudViewModel.deletePreset(id) { res ->
                  res.onSuccess { viewModel.postStatus("Deleted cloud preset") }
                    .onFailure { err -> viewModel.postStatus(err.message ?: "Failed to delete preset") }
                }
              },
              onSyncLatestBuild = {
                val report = uiState.currentReport
                val result = uiState.buildResult
                if (report != null && result != null) {
                  cloudViewModel.recordBuild(report, uiState.modConfig, result) { res ->
                    res.onSuccess { viewModel.postStatus("Logged build to cloud history") }
                      .onFailure { err -> viewModel.postStatus(err.message ?: "Failed to log build") }
                  }
                }
              },
              onDeleteBuildRecord = { id ->
                cloudViewModel.deleteBuildRecord(id) { res ->
                  res.onSuccess { viewModel.postStatus("Removed build record") }
                    .onFailure { err -> viewModel.postStatus(err.message ?: "Failed to remove record") }
                }
              },
              onSignOut = {
                signOut(credentialManager, scope)
              },
            )
          }
        }
      }
    }
  }
}
