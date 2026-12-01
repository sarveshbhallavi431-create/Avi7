package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkEntryCategory
import com.example.data.ApkInspectionReport
import com.example.data.ApkSourceType
import com.example.data.InstalledAppSummary
import com.example.data.formatBytes
import com.example.ui.ApkModUiState
import com.example.ui.InspectionState
import com.example.ui.components.BinaryBreakdownCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.components.categoryColor
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InspectorScreen(
  uiState: ApkModUiState,
  onPickApkFile: () -> Unit,
  onLoadSelfApk: () -> Unit,
  onOpenAppPicker: () -> Unit,
  onSelectInstalledApp: (InstalledAppSummary) -> Unit,
  onUpdateSearch: (String) -> Unit,
  onGoToModify: () -> Unit,
  onExportSourceApk: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAppsSheet by remember { mutableStateOf(false) }
  var selectedDetailTab by remember { mutableIntStateOf(0) }
  var selectedCategoryFilter by remember { mutableStateOf<ApkEntryCategory?>(null) }

  if (showAppsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAppsSheet = false },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Select Launcher App APK",
          style = MaterialTheme.typography.titleLarge,
        )
        if (uiState.isLoadingApps) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(160.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        } else if (uiState.launcherApps.isEmpty()) {
          Text(
            text = "No readable launcher APKs found on this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyColumn(
            modifier = Modifier.heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(uiState.launcherApps, key = { it.packageName }) { app ->
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    showAppsSheet = false
                    onSelectInstalledApp(app)
                  }
                  .testTag("launcher_app_item_${app.packageName}"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = app.label,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${app.packageName} • v${app.versionName}",
                      style = MonoCodeStyle,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  StatusTag(
                    text = formatBytes(app.apkSizeBytes),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        HeroWorkbenchCard(
          report = uiState.currentReport,
          onPickApkFile = onPickApkFile,
          onLoadSelfApk = onLoadSelfApk,
          onOpenAppsSheet = {
            onOpenAppPicker()
            showAppsSheet = true
          },
        )
      }

      when (val state = uiState.inspectionState) {
        is InspectionState.Loading -> {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                Column {
                  Text("Analyzing APK Archive...", style = MaterialTheme.typography.titleSmall)
                  Text(
                    "Reading manifest, DEX, native ABIs, and X.509 signing certificates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        is InspectionState.Error -> {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Inspection Error",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = state.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                FilledTonalButton(
                  onClick = onLoadSelfApk,
                  modifier = Modifier.testTag("retry_inspect_self_button"),
                ) {
                  Text("Load This App's APK")
                }
              }
            }
          }
        }

        is InspectionState.Ready -> {
          val report = state.report
          item {
            PackageIdentityCard(
              report = report,
              onGoToModify = onGoToModify,
              onExportSourceApk = {
                val safeName = report.packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                onExportSourceApk("${safeName}_v${report.versionCode}.apk")
              },
            )
          }

          item {
            SectionHeader(
              title = stringResource(R.string.section_binary_breakdown),
              icon = Icons.Filled.Layers,
            )
            Spacer(modifier = Modifier.height(8.dp))
            BinaryBreakdownCard(
              categoryBytes = report.categoryBytes,
              totalBytes = report.totalApkBytes,
            )
          }

          if (report.abiBytes.isNotEmpty()) {
            item {
              SectionHeader(
                title = stringResource(R.string.section_native_abis),
                icon = Icons.Filled.Memory,
              )
              Spacer(modifier = Modifier.height(8.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                report.abiBytes.entries.sortedByDescending { it.value }.forEach { (abi, bytes) ->
                  AssistChip(
                    onClick = onGoToModify,
                    label = {
                      Text("$abi • ${formatBytes(bytes)}", style = MonoCodeStyle)
                    },
                    modifier = Modifier.testTag("inspector_abi_chip_$abi"),
                  )
                }
              }
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val tabs = listOf("Signing", "Manifest", "Archive (${report.entryCount})")
              tabs.forEachIndexed { idx, label ->
                FilterChip(
                  selected = selectedDetailTab == idx,
                  onClick = { selectedDetailTab = idx },
                  label = { Text(label) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("inspector_detail_tab_$idx"),
                )
              }
            }
          }

          when (selectedDetailTab) {
            0 -> {
              item {
                SigningSection(report = report)
              }
            }

            1 -> {
              item {
                ManifestComponentsSection(report = report)
              }
            }

            2 -> {
              item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  OutlinedTextField(
                    value = uiState.entrySearchQuery,
                    onValueChange = onUpdateSearch,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("archive_search_input"),
                    placeholder = { Text("Search classes.dex, lib/, res/, assets/...") },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search_entries),
                      )
                    },
                    trailingIcon = {
                      if (uiState.entrySearchQuery.isNotEmpty()) {
                        IconButton(
                          onClick = { onUpdateSearch("") },
                          modifier = Modifier.testTag("clear_archive_search_button"),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.cd_clear_search),
                          )
                        }
                      }
                    },
                    singleLine = true,
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    FilterChip(
                      selected = selectedCategoryFilter == null,
                      onClick = { selectedCategoryFilter = null },
                      label = { Text("All") },
                      modifier = Modifier.testTag("filter_category_all"),
                    )
                    ApkEntryCategory.entries.forEach { cat ->
                      if ((report.categoryBytes[cat] ?: 0L) > 0L) {
                        FilterChip(
                          selected = selectedCategoryFilter == cat,
                          onClick = {
                            selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat
                          },
                          label = { Text(cat.label) },
                          modifier = Modifier.testTag("filter_category_${cat.name.lowercase()}"),
                        )
                      }
                    }
                  }
                }
              }

              val filtered = report.entries.filter { entry ->
                val matchesCat = selectedCategoryFilter == null || entry.category == selectedCategoryFilter
                val q = uiState.entrySearchQuery.trim()
                val matchesQuery = q.isEmpty() || entry.name.contains(q, ignoreCase = true)
                matchesCat && matchesQuery
              }.take(120)

              items(filtered, key = { it.name }) { entry ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surface,
                  tonalElevation = 1.dp,
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(10.dp),
                      )
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = entry.name,
                        style = MonoCodeStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${entry.category.label} • ${entry.method}",
                        style = MaterialTheme.typography.bodySmall,
                        color = categoryColor(entry.category),
                      )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = formatBytes(entry.compressedSize),
                        style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                      )
                      Text(
                        text = "raw ${formatBytes(entry.uncompressedSize)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroWorkbenchCard(
  report: ApkInspectionReport?,
  onPickApkFile: () -> Unit,
  onLoadSelfApk: () -> Unit,
  onOpenAppsSheet: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_apk_workbench_hero_1796138006378),
          contentDescription = stringResource(R.string.cd_hero_banner),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.Black.copy(alpha = 0.25f),
                  Color(0xFF0D1117).copy(alpha = 0.92f),
                ),
              ),
            ),
        )
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StatusTag(
            text = when (report?.sourceType) {
              ApkSourceType.DOCUMENT_URI -> "IMPORTED .APK"
              ApkSourceType.INSTALLED_APP -> "DEVICE PACKAGE"
              else -> "LIVE SELF APK"
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(
            text = stringResource(R.string.inspector_hero_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
          )
          Text(
            text = stringResource(R.string.inspector_hero_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1),
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onPickApkFile,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("pick_apk_file_button"),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.UploadFile,
            contentDescription = stringResource(R.string.cd_open_apk_file),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_pick_apk), maxLines = 1)
        }
        FilledTonalButton(
          onClick = onOpenAppsSheet,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("open_installed_apps_button"),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Apps,
            contentDescription = stringResource(R.string.cd_pick_installed_app),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_installed_apps), maxLines = 1)
        }
        OutlinedButton(
          onClick = onLoadSelfApk,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("load_self_apk_button"),
          contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Android,
            contentDescription = stringResource(R.string.cd_inspect_self_apk),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(4.dp))
          Text(stringResource(R.string.action_this_apk), maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun PackageIdentityCard(
  report: ApkInspectionReport,
  onGoToModify: () -> Unit,
  onExportSourceApk: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = report.displayName,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = report.packageName,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StatusTag(
          text = if (report.isDebuggable) "DEBUGGABLE" else "RELEASE",
          containerColor = if (report.isDebuggable) {
            MaterialTheme.colorScheme.secondaryContainer
          } else {
            MaterialTheme.colorScheme.primaryContainer
          },
          contentColor = if (report.isDebuggable) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onPrimaryContainer
          },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricPill(
          label = "APK SIZE",
          value = formatBytes(report.totalApkBytes),
          accent = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "VERSION",
          value = "${report.versionName} (${report.versionCode})",
          accent = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "SDK",
          value = "${report.minSdk} → ${report.targetSdk}",
          accent = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.weight(0.8f),
        )
      }

      Text(
        text = "${report.entryCount} entries • ${report.compressionRatioPercent}% compressed",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onExportSourceApk,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("export_source_apk_button"),
        ) {
          Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Save .apk")
        }
        FilledTonalButton(
          onClick = onGoToModify,
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("quick_modify_apk_button"),
        ) {
          Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Modify Build")
        }
      }
    }
  }
}

@Composable
private fun SigningSection(report: ApkInspectionReport) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SectionHeader(
        title = stringResource(R.string.section_signing_cert),
        icon = Icons.Filled.VerifiedUser,
      )
      if (report.signatures.isEmpty()) {
        Text(
          text = "No X.509 signing certificate detected (unsigned or v2/v3-only archive).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        report.signatures.forEachIndexed { idx, sig ->
          if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          KeyValueRow("Subject", sig.subject)
          KeyValueRow("Algorithm", "${sig.algorithm} (${sig.validFrom} .. ${sig.validTo})")
          KeyValueRow("SHA-256", sig.sha256)
          KeyValueRow("SHA-1", sig.sha1)
        }
      }
    }
  }
}

@Composable
private fun ManifestComponentsSection(report: ApkInspectionReport) {
  var showAllPermissions by remember { mutableStateOf(false) }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SectionHeader(
        title = stringResource(R.string.section_manifest_components),
        icon = Icons.Filled.Security,
      )
      KeyValueRow("Activities", "${report.activities.size} declared", monospaceValue = false)
      KeyValueRow("Services", "${report.services.size} declared", monospaceValue = false)
      KeyValueRow("Receivers", "${report.receivers.size} declared", monospaceValue = false)
      KeyValueRow("Permissions", "${report.permissions.size} requested", monospaceValue = false)

      if (report.permissions.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val displayed = if (showAllPermissions) report.permissions else report.permissions.take(6)
        displayed.forEach { perm ->
          Text(
            text = "• $perm",
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AnimatedVisibility(visible = report.permissions.size > 6) {
          OutlinedButton(
            onClick = { showAllPermissions = !showAllPermissions },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("toggle_permissions_button"),
          ) {
            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(
              if (showAllPermissions) "Show Fewer"
              else "Show All ${report.permissions.size} Permissions",
            )
          }
        }
      }
    }
  }
}
