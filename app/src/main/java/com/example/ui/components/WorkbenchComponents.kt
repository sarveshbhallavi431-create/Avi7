package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ApkEntryCategory
import com.example.data.formatBytes
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SegmentAssets
import com.example.ui.theme.SegmentDex
import com.example.ui.theme.SegmentMeta
import com.example.ui.theme.SegmentNative
import com.example.ui.theme.SegmentOther
import com.example.ui.theme.SegmentResources

fun categoryColor(category: ApkEntryCategory): Color {
  return when (category) {
    ApkEntryCategory.DEX -> SegmentDex
    ApkEntryCategory.NATIVE_LIB -> SegmentNative
    ApkEntryCategory.RESOURCES -> SegmentResources
    ApkEntryCategory.ASSETS -> SegmentAssets
    ApkEntryCategory.MANIFEST_META, ApkEntryCategory.SIGNATURE -> SegmentMeta
    ApkEntryCategory.OTHER -> SegmentOther
  }
}

@Composable
fun SectionHeader(
  title: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  trailing: @Composable (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    if (trailing != null) {
      trailing()
    }
  }
}

@Composable
fun MetricPill(
  label: String,
  value: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BinaryBreakdownCard(
  categoryBytes: Map<ApkEntryCategory, Long>,
  totalBytes: Long,
  modifier: Modifier = Modifier,
) {
  val sortedSegments = categoryBytes.entries
    .filter { it.value > 0L }
    .sortedByDescending { it.value }
  val denominator = sortedSegments.sumOf { it.value }.coerceAtLeast(1L)

  Card(
    modifier = modifier.fillMaxWidth(),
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
        Text(
          text = "Archive Composition",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = formatBytes(totalBytes),
          style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(14.dp)
          .clip(RoundedCornerShape(7.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        var currentX = 0f
        val gap = 2.dp.toPx()
        val usableWidth = (size.width - gap * (sortedSegments.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        sortedSegments.forEachIndexed { index, (cat, bytes) ->
          val fraction = bytes.toFloat() / denominator.toFloat()
          val segWidth = (usableWidth * fraction).coerceAtLeast(4.dp.toPx())
          drawRoundRect(
            color = categoryColor(cat),
            topLeft = Offset(currentX, 0f),
            size = Size(segWidth.coerceAtMost(size.width - currentX), size.height),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          )
          currentX += segWidth + if (index < sortedSegments.lastIndex) gap else 0f
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        sortedSegments.forEach { (cat, bytes) ->
          val pct = ((bytes.toFloat() / denominator.toFloat()) * 100f).toInt()
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(categoryColor(cat)),
            )
            Text(
              text = "${cat.label} $pct% (${formatBytes(bytes)})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CodeBlockCard(
  title: String,
  code: String,
  actions: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceContainer)
          .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          actions()
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
          .padding(14.dp),
      ) {
        Text(
          text = code,
          style = MonoCodeStyle,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
fun StatusTag(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = containerColor,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = contentColor,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun KeyValueRow(
  label: String,
  value: String,
  monospaceValue: Boolean = true,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.36f),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = value,
      style = if (monospaceValue) MonoCodeStyle else MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.64f),
    )
  }
}
