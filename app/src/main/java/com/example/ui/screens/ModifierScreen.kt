package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkBuildResult
import com.example.data.formatBytes
import com.example.ui.ApkModUiState
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModifierScreen(
  uiState: ApkModUiState,
  onUpdateSuffix: (String) -> Unit,
  onUpdateVersionName: (String) -> Unit,
  onIncrementVersionCode: () -> Unit,
  onSelectBuildType: (String) -> Unit,
  onToggleAbi: (String) -> Unit,
  onToggleStripDebug: (Boolean) -> Unit,
  onToggleStripSignatures: (Boolean) -> Unit,
  onToggleInjectStamp: (Boolean) -> Unit,
  onSelectCompressionLevel: (Int) -> Unit,
  onResetDefaults: () -> Unit,
  onBuildModifiedApk: () -> Unit,
  onExportModifiedApk: (String) -> Unit,
  onViewDiff: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val report = uiState.currentReport
  val config = uiState.modConfig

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
                  text = report?.displayName ?: "No APK Loaded",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = report?.packageName ?: "Select an APK in Inspect first",
                  style = MonoCodeStyle,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("reset_mod_defaults_button"),
              ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.action_reset_defaults))
              }
            }

            if (report != null) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                MetricPill(
                  label = "SOURCE SIZE",
                  value = formatBytes(report.totalApkBytes),
                  accent = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                MetricPill(
                  label = "EST. STRIPPED",
                  value = if (uiState.estimatedSavingsBytes > 0L) {
                    "-${formatBytes(uiState.estimatedSavingsBytes)}"
                  } else {
                    "0 B"
                  },
                  accent = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      item {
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
            SectionHeader(
              title = stringResource(R.string.modifier_identity_title),
              icon = Icons.Filled.Tune,
            )

            OutlinedTextField(
              value = config.applicationIdSuffix,
              onValueChange = onUpdateSuffix,
              label = { Text("applicationIdSuffix") },
              placeholder = { Text(".mod") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("app_id_suffix_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = config.versionNameOverride,
                onValueChange = onUpdateVersionName,
                label = { Text("versionName override") },
                placeholder = { Text(report?.let { "${it.versionName}-mod" } ?: "1.0-mod") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("version_name_override_input"),
              )
              FilledTonalButton(
                onClick = onIncrementVersionCode,
                modifier = Modifier
                  .heightIn(min = 56.dp)
                  .testTag("bump_version_code_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("vCode +${config.versionCodeDelta}")
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf("release", "debug", "benchmark").forEach { type ->
                FilterChip(
                  selected = config.buildType == type,
                  onClick = { onSelectBuildType(type) },
                  label = { Text(type) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("build_type_chip_$type"),
                )
              }
            }
          }
        }
      }

      item {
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
            SectionHeader(
              title = stringResource(R.string.modifier_binary_title),
              icon = Icons.Filled.Build,
            )

            if (report != null && report.abiBytes.isNotEmpty()) {
              Text(
                text = "Keep Native ABIs (prune unselected lib/<abi>/ binaries):",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                val activeAbis = config.selectedAbis.ifEmpty { report.abiBytes.keys }
                report.abiBytes.entries.sortedByDescending { it.value }.forEach { (abi, bytes) ->
                  FilterChip(
                    selected = abi in activeAbis,
                    onClick = { onToggleAbi(abi) },
                    label = { Text("$abi (${formatBytes(bytes)})", style = MonoCodeStyle) },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("toggle_abi_chip_$abi"),
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            ModSwitchRow(
              title = "Strip Kotlin & Debug Metadata",
              subtitle = "Removes DebugProbesKt.bin, kotlin-tooling-metadata.json, .version files",
              checked = config.stripDebugMetadata,
              onCheckedChange = onToggleStripDebug,
              tag = "strip_debug_switch",
            )
            ModSwitchRow(
              title = "Strip V1 Signatures (META-INF)",
              subtitle = "Clears old MANIFEST.MF, .SF, .RSA blocks for clean re-signing",
              checked = config.stripSignatures,
              onCheckedChange = onToggleStripSignatures,
              tag = "strip_signatures_switch",
            )
            ModSwitchRow(
              title = "Inject assets/apk_build_mod.json",
              subtitle = "Embeds build override manifest & timestamp inside repackaged APK",
              checked = config.injectBuildStamp,
              onCheckedChange = onToggleInjectStamp,
              tag = "inject_stamp_switch",
            )
          }
        }
      }

      item {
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
            SectionHeader(
              title = stringResource(R.string.modifier_compression_title),
              icon = Icons.Filled.Compress,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf(
                1 to "Fast (1)",
                6 to "Balanced (6)",
                9 to "Max (9)",
              ).forEach { (level, label) ->
                FilterChip(
                  selected = config.compressionLevel == level,
                  onClick = { onSelectCompressionLevel(level) },
                  label = { Text(label) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("compression_level_chip_$level"),
                )
              }
            }

            Button(
              onClick = onBuildModifiedApk,
              enabled = report != null && !uiState.isBuildingApk,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("build_modified_apk_button"),
            ) {
              if (uiState.isBuildingApk) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text("Repackaging Modified APK...")
              } else {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.action_build_modified))
              }
            }
          }
        }
      }

      item {
        AnimatedVisibility(visible = uiState.buildResult != null) {
          uiState.buildResult?.let { result ->
            BuildResultCard(
              result = result,
              onExportApk = { onExportModifiedApk(result.outputFileName) },
              onViewDiff = onViewDiff,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ModSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(text = title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}

@Composable
private fun BuildResultCard(
  result: ApkBuildResult,
  onExportApk: () -> Unit,
  onViewDiff: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Modified APK Ready",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        StatusTag(
          text = if (result.savedBytes >= 0L) {
            "-${"%.1f".format(result.savedPercent)}%"
          } else {
            "+${formatBytes(-result.savedBytes)}"
          },
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }

      Text(
        text = result.outputFileName,
        style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricPill(
          label = "MODIFIED SIZE",
          value = formatBytes(result.modifiedBytes),
          accent = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "SAVED",
          value = formatBytes(result.savedBytes),
          accent = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "REMOVED",
          value = "${result.removedCount}",
          accent = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.weight(0.75f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onExportApk,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("export_modified_apk_button"),
        ) {
          Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_export_apk))
        }
        FilledTonalButton(
          onClick = onViewDiff,
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("view_diff_button"),
        ) {
          Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_view_diff))
        }
      }
    }
  }
}
