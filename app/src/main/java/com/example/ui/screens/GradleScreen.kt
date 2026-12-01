package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GradleScriptGenerator
import com.example.ui.ApkModUiState
import com.example.ui.components.CodeBlockCard
import com.example.ui.components.SectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GradleScreen(
  uiState: ApkModUiState,
  onToggleMinify: (Boolean) -> Unit,
  onToggleShrinkResources: (Boolean) -> Unit,
  onToggleCrunchPngs: (Boolean) -> Unit,
  onToggleAbiSplits: (Boolean) -> Unit,
  onCopyText: (String, String) -> Unit,
  onShareText: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val config = uiState.modConfig
  val report = uiState.currentReport

  val gradleSnippet = remember(report, config) {
    GradleScriptGenerator.generateBuildGradleKts(report, config)
  }
  val proguardSnippet = remember(report, config, uiState.buildResult) {
    GradleScriptGenerator.generateProguardAndSigningSnippet(report, config, uiState.buildResult)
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
              title = "Gradle Build Flags",
              icon = Icons.Filled.Code,
            )
            Text(
              text = "Synced with your Modify overrides. Toggle R8 and APK split options to update the script below.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = config.minifyEnabled,
                onClick = { onToggleMinify(!config.minifyEnabled) },
                label = { Text("isMinifyEnabled") },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("gradle_minify_chip"),
              )
              FilterChip(
                selected = config.shrinkResources && config.minifyEnabled,
                enabled = config.minifyEnabled,
                onClick = { onToggleShrinkResources(!config.shrinkResources) },
                label = { Text("isShrinkResources") },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("gradle_shrink_resources_chip"),
              )
              FilterChip(
                selected = config.crunchPngs,
                onClick = { onToggleCrunchPngs(!config.crunchPngs) },
                label = { Text("isCrunchPngs") },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("gradle_crunch_pngs_chip"),
              )
              FilterChip(
                selected = config.abiSplitsEnabled,
                onClick = { onToggleAbiSplits(!config.abiSplitsEnabled) },
                label = { Text("ABI splits") },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("gradle_abi_splits_chip"),
              )
            }
          }
        }
      }

      item {
        CodeBlockCard(
          title = stringResource(R.string.gradle_preview_title),
          code = gradleSnippet,
          actions = {
            IconButton(
              onClick = { onCopyText("build.gradle.kts", gradleSnippet) },
              modifier = Modifier
                .size(48.dp)
                .testTag("copy_gradle_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = stringResource(R.string.cd_copy_snippet),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onShareText("Modified build.gradle.kts", gradleSnippet) },
              modifier = Modifier
                .size(48.dp)
                .testTag("share_gradle_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.cd_share_snippet),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
            }
          },
        )
      }

      item {
        CodeBlockCard(
          title = stringResource(R.string.gradle_proguard_title),
          code = proguardSnippet,
          actions = {
            IconButton(
              onClick = { onCopyText("ProGuard & Signing CLI", proguardSnippet) },
              modifier = Modifier
                .size(48.dp)
                .testTag("copy_proguard_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = stringResource(R.string.cd_copy_snippet),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onShareText("R8 & apksigner CLI", proguardSnippet) },
              modifier = Modifier
                .size(48.dp)
                .testTag("share_proguard_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.cd_share_snippet),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
            }
          },
        )
        Spacer(modifier = Modifier.size(16.dp))
      }
    }
  }
}
