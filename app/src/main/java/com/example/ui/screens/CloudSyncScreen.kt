package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BuildRecord
import com.example.data.ModProfile
import com.example.data.formatBytes
import com.example.ui.CloudUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CloudSyncScreen(
  userEmail: String?,
  userDisplayName: String?,
  profilesState: CloudUiState<List<ModProfile>>,
  buildRecordsState: CloudUiState<List<BuildRecord>>,
  isSaving: Boolean,
  canSyncCurrentBuild: Boolean,
  onSavePreset: (String) -> Unit,
  onApplyPreset: (ModProfile) -> Unit,
  onRenamePreset: (String, String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onSyncLatestBuild: () -> Unit,
  onDeleteBuildRecord: (String) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var presetNameInput by remember { mutableStateOf("") }
  var renamingProfile by remember { mutableStateOf<ModProfile?>(null) }
  var renameText by remember { mutableStateOf("") }

  if (renamingProfile != null) {
    AlertDialog(
      onDismissRequest = { renamingProfile = null },
      title = { Text("Rename Cloud Preset") },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { if (it.length <= 60) renameText = it },
          label = { Text("Preset name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rename_preset_dialog_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val target = renamingProfile
            if (target != null && renameText.trim().isNotEmpty()) {
              onRenamePreset(target.id, renameText.trim())
            }
            renamingProfile = null
          },
          enabled = renameText.trim().isNotEmpty(),
          modifier = Modifier.testTag("confirm_rename_preset_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { renamingProfile = null }) {
          Text("Cancel")
        }
      },
    )
  }

  val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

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
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
              .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              StatusTag(
                text = "CLOUD SYNC ACTIVE",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Spacer(modifier = Modifier.size(6.dp))
              Text(
                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                style = MaterialTheme.typography.titleMedium,
              )
              if (!userEmail.isNullOrBlank()) {
                Text(
                  text = userEmail,
                  style = MonoCodeStyle,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            OutlinedButton(
              onClick = onSignOut,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("sign_out_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.size(6.dp))
              Text("Sign Out")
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            SectionHeader(
              title = "Save Current Mod Preset",
              icon = Icons.Filled.BookmarkAdd,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = presetNameInput,
                onValueChange = { if (it.length <= 60) presetNameInput = it },
                label = { Text("Preset name") },
                placeholder = { Text("e.g. ARM64 Release Slim") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("cloud_preset_name_input"),
              )
              Button(
                onClick = {
                  val name = presetNameInput.trim()
                  if (name.isNotEmpty()) {
                    onSavePreset(name)
                    presetNameInput = ""
                  }
                },
                enabled = !isSaving && presetNameInput.trim().isNotEmpty(),
                modifier = Modifier
                  .heightIn(min = 56.dp)
                  .testTag("save_cloud_preset_button"),
              ) {
                if (isSaving) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Text("Save")
                }
              }
            }
          }
        }
      }

      item {
        SectionHeader(
          title = "Synced Mod Presets",
          icon = Icons.Filled.CloudDone,
        )
      }

      when (profilesState) {
        is CloudUiState.Loading -> {
          item {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              Text("Syncing cloud presets...", style = MaterialTheme.typography.bodySmall)
            }
          }
        }

        is CloudUiState.Error -> {
          item {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = profilesState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        is CloudUiState.Success -> {
          if (profilesState.data.isEmpty()) {
            item {
              Text(
                text = "No cloud presets saved yet. Save your current Modify configuration above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            items(profilesState.data, key = { it.id }) { profile ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(
                      1.dp,
                      MaterialTheme.colorScheme.outlineVariant,
                      RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp),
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
                      text = profile.name,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${profile.buildType} • zip L${profile.compressionLevel} • ${profile.selectedAbis.joinToString(",").ifBlank { "All ABIs" }}",
                      style = MonoCodeStyle,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                      onClick = { onApplyPreset(profile) },
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apply_preset_${profile.id}"),
                    ) {
                      Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.size(4.dp))
                      Text("Apply")
                    }
                    IconButton(
                      onClick = {
                        renameText = profile.name
                        renamingProfile = profile
                      },
                      modifier = Modifier
                        .size(48.dp)
                        .testTag("rename_preset_${profile.id}"),
                    ) {
                      Icon(Icons.Filled.Edit, contentDescription = "Rename preset", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                      onClick = { onDeletePreset(profile.id) },
                      modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_preset_${profile.id}"),
                    ) {
                      Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete preset",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      item {
        SectionHeader(
          title = "Cloud Build Audit Log",
          icon = Icons.Filled.History,
          trailing = {
            if (canSyncCurrentBuild) {
              FilledTonalButton(
                onClick = onSyncLatestBuild,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("sync_latest_build_button"),
              ) {
                Text("Log Latest Build")
              }
            }
          },
        )
      }

      when (buildRecordsState) {
        is CloudUiState.Loading -> {
          item {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              Text("Loading build audit log...", style = MaterialTheme.typography.bodySmall)
            }
          }
        }

        is CloudUiState.Error -> {
          item {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = buildRecordsState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        is CloudUiState.Success -> {
          if (buildRecordsState.data.isEmpty()) {
            item {
              Text(
                text = "No cloud build records yet. Build a modified APK in Modify to log it here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            items(buildRecordsState.data, key = { it.id }) { rec ->
              val ts = rec.updatedAt ?: rec.createdAt ?: Timestamp.now()
              val formattedDate = dateFmt.format(ts.toDate())
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(
                      1.dp,
                      MaterialTheme.colorScheme.outlineVariant,
                      RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Text(
                      text = rec.displayName,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = rec.outputFileName,
                      style = MonoCodeStyle,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${formatBytes(rec.originalBytes)} → ${formatBytes(rec.modifiedBytes)} (saved ${formatBytes(rec.savedBytes)}) • $formattedDate",
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteBuildRecord(rec.id) },
                    modifier = Modifier
                      .size(48.dp)
                      .testTag("delete_build_record_${rec.id}"),
                  ) {
                    Icon(
                      Icons.Filled.DeleteOutline,
                      contentDescription = "Delete build record",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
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
