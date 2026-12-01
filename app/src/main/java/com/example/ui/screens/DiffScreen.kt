package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkDiffItem
import com.example.data.ApkDiffStatus
import com.example.data.formatBytes
import com.example.ui.ApkModUiState
import com.example.ui.DiffFilter
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiffScreen(
  uiState: ApkModUiState,
  filteredDiffs: List<ApkDiffItem>,
  onUpdateSearch: (String) -> Unit,
  onSelectFilter: (DiffFilter) -> Unit,
  onGoToModify: () -> Unit,
  onExportApk: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val result = uiState.buildResult

  if (result == null) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier = Modifier.widthIn(max = 460.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CompareArrows,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(44.dp),
          )
          Text(
            text = stringResource(R.string.diff_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Text(
            text = stringResource(R.string.diff_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Button(
            onClick = onGoToModify,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("diff_empty_go_modify_button"),
          ) {
            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text("Open Build Modifier")
          }
        }
      }
    }
    return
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
      verticalArrangement = Arrangement.spacedBy(14.dp),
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
            SectionHeader(
              title = "Before vs. After APK Delta",
              icon = Icons.Filled.CompareArrows,
              trailing = {
                StatusTag(
                  text = if (result.savedBytes >= 0L) {
                    "-${"%.1f".format(result.savedPercent)}%"
                  } else {
                    "+${formatBytes(-result.savedBytes)}"
                  },
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              },
            )

            val maxBytes = maxOf(result.originalBytes, result.modifiedBytes).coerceAtLeast(1L)
            val origRatio = result.originalBytes.toFloat() / maxBytes.toFloat()
            val modRatio = result.modifiedBytes.toFloat() / maxBytes.toFloat()
            val origBarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            val modBarColor = MaterialTheme.colorScheme.primary

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Original", style = MaterialTheme.typography.labelSmall)
                Text(formatBytes(result.originalBytes), style = MonoCodeStyle)
              }
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                drawRoundRect(
                  color = origBarColor,
                  size = Size(size.width * origRatio, size.height),
                  cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Modified", style = MaterialTheme.typography.labelSmall)
                Text(
                  formatBytes(result.modifiedBytes),
                  style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                drawRoundRect(
                  color = modBarColor,
                  size = Size(size.width * modRatio, size.height),
                  cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              MetricPill(
                label = "REMOVED",
                value = "${result.removedCount}",
                accent = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
              )
              MetricPill(
                label = "ADDED",
                value = "${result.addedCount}",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              MetricPill(
                label = "MODIFIED",
                value = "${result.modifiedCount}",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
              )
              MetricPill(
                label = "KEPT",
                value = "${result.keptCount}",
                accent = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
              )
            }

            Button(
              onClick = { onExportApk(result.outputFileName) },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("diff_export_apk_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(8.dp))
              Text("Export ${result.outputFileName}")
            }
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = uiState.diffSearchQuery,
            onValueChange = onUpdateSearch,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("diff_search_input"),
            placeholder = { Text("Filter changed entries (lib/, META-INF/, assets/)...") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = stringResource(R.string.cd_search_entries),
              )
            },
            trailingIcon = {
              if (uiState.diffSearchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { onUpdateSearch("") },
                  modifier = Modifier.testTag("clear_diff_search_button"),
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            DiffFilter.entries.forEach { filter ->
              FilterChip(
                selected = uiState.diffFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = { Text(filter.label) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("diff_filter_chip_${filter.name.lowercase()}"),
              )
            }
          }
        }
      }

      items(filteredDiffs.take(150), key = { "${it.status}_${it.path}" }) { item ->
        val (tagContainer, tagContent) = when (item.status) {
          ApkDiffStatus.REMOVED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
          ApkDiffStatus.ADDED ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
          ApkDiffStatus.RECOMPRESSED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
          ApkDiffStatus.UNCHANGED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        }
        val deltaText = when {
          item.deltaBytes < 0L -> formatBytes(item.deltaBytes)
          item.deltaBytes > 0L -> "+${formatBytes(item.deltaBytes)}"
          else -> formatBytes(item.modifiedBytes)
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = item.path,
                style = MonoCodeStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              StatusTag(
                text = item.status.label.uppercase(),
                containerColor = tagContainer,
                contentColor = tagContent,
              )
            }
            Text(
              text = deltaText,
              style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
              color = if (item.deltaBytes < 0L) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurface
              },
            )
          }
        }
      }
    }
  }
}
