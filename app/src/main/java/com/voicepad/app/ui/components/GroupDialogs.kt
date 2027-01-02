package com.voicepad.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicepad.app.data.db.GroupColorKey
import com.voicepad.app.data.db.GroupIconKey
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.ui.theme.expressiveGroupedShape

fun groupColorFor(colorKey: String?, isDark: Boolean): Color {
    val parsed = GroupColorKey.fromKey(colorKey)
    return Color(if (isDark) parsed.darkArgb else parsed.lightArgb)
}

fun groupIconFor(iconKey: String?): ImageVector = when (GroupIconKey.fromKey(iconKey)) {
    GroupIconKey.FOLDER -> Icons.Rounded.Folder
    GroupIconKey.WORK -> Icons.Rounded.Work
    GroupIconKey.SCHOOL -> Icons.Rounded.School
    GroupIconKey.LIGHTBULB -> Icons.Rounded.Lightbulb
    GroupIconKey.PERSON -> Icons.Rounded.Person
    GroupIconKey.GROUPS -> Icons.Rounded.Groups
    GroupIconKey.MUSIC -> Icons.Rounded.MusicNote
    GroupIconKey.BOOKMARK -> Icons.Rounded.Bookmark
}

@Composable
fun GroupBadgePill(
    group: RecordingGroupEntity,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val accent = groupColorFor(group.colorKey, isDark)
    val content = @Composable {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = group.name,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = CircleShape,
            color = accent.copy(alpha = if (isDark) 0.24f else 0.16f),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            content = content,
        )
    }
}

@Composable
fun GroupPickerBottomSheet(
    groups: List<RecordingGroupEntity>,
    currentGroupId: String?,
    title: String = "Move to group",
    onSelectGroup: (String?) -> Unit,
    onRequestCreateGroup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = LocalIsDarkTheme.current
    val haptics = rememberVoicePadHaptics()
    val totalRows = groups.size + 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = {
                        haptics.tap()
                        onRequestCreateGroup()
                    },
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New group")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .then(
                        if (isDark) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                        else Modifier,
                    ),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                GroupPickerRow(
                    position = 0,
                    total = totalRows,
                    label = "Ungrouped",
                    icon = Icons.Rounded.FolderOff,
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = currentGroupId == null,
                    onClick = {
                        haptics.tap()
                        onSelectGroup(null)
                    },
                )

                groups.forEachIndexed { idx, group ->
                    GroupPickerRow(
                        position = idx + 1,
                        total = totalRows,
                        label = group.name,
                        icon = groupIconFor(group.iconKey),
                        accentColor = groupColorFor(group.colorKey, isDark),
                        selected = currentGroupId == group.id,
                        onClick = {
                            haptics.tap()
                            onSelectGroup(group.id)
                        },
                    )
                }
            }

            if (groups.isEmpty()) {
                Text(
                    text = "Create groups like Work, Lectures, or Ideas to organize your recordings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun GroupPickerRow(
    position: Int,
    total: Int,
    label: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = expressiveGroupedShape(position = position, total = total),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            expressiveCardContainerColor()
        },
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (position < total - 1) {
                LiquidGlassHairline(startInset = 66.dp)
            }
        }
    }
}

@Composable
fun CreateOrEditGroupDialog(
    initialGroup: RecordingGroupEntity? = null,
    onConfirm: (name: String, colorKey: String, iconKey: String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = rememberVoicePadHaptics()
    var name by remember(initialGroup?.id) { mutableStateOf(initialGroup?.name.orEmpty()) }
    var colorKey by remember(initialGroup?.id) {
        mutableStateOf(initialGroup?.colorKey ?: GroupColorKey.TERRACOTTA.key)
    }
    var iconKey by remember(initialGroup?.id) {
        mutableStateOf(initialGroup?.iconKey ?: GroupIconKey.FOLDER.key)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = if (initialGroup == null) "New group" else "Edit group",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 28) name = it },
                    label = { Text("Group name") },
                    placeholder = { Text("e.g. Work, Lectures, Ideas") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Color",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        GroupColorKey.entries.forEach { entry ->
                            val swatch = Color(if (isDark) entry.darkArgb else entry.lightArgb)
                            val isSelected = colorKey == entry.key
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.tap()
                                        colorKey = entry.key
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = entry.label,
                                            tint = if (isDark) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Icon",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GroupIconKey.entries.forEach { entry ->
                            val isSelected = iconKey == entry.key
                            val activeAccent = groupColorFor(colorKey, isDark)
                            Surface(
                                onClick = {
                                    haptics.tap()
                                    iconKey = entry.key
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    activeAccent.copy(alpha = 0.24f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = groupIconFor(entry.key),
                                        contentDescription = entry.label,
                                        tint = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = {
                            haptics.reject()
                            onDelete()
                        },
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        haptics.primaryAction()
                        onConfirm(trimmed, colorKey, iconKey)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            ) {
                Text(if (initialGroup == null) "Create" else "Save")
            }
        },
    )
}

@Composable
fun ManageGroupsSheet(
    groups: List<RecordingGroupEntity>,
    onCreateGroup: (name: String, colorKey: String, iconKey: String) -> Unit,
    onUpdateGroup: (RecordingGroupEntity) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = LocalIsDarkTheme.current
    val haptics = rememberVoicePadHaptics()
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<RecordingGroupEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Manage groups",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = {
                        haptics.tap()
                        showCreateDialog = true
                    },
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }

            if (groups.isEmpty()) {
                Text(
                    text = "No groups yet. Deleting a group later keeps all recordings safely inside Ungrouped.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .then(
                            if (isDark) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                            else Modifier,
                        ),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    groups.forEachIndexed { idx, group ->
                        val accent = groupColorFor(group.colorKey, isDark)
                        Surface(
                            shape = expressiveGroupedShape(position = idx, total = groups.size),
                            color = expressiveCardContainerColor(),
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 60.dp)
                                        .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = if (isDark) 0.22f else 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = groupIconFor(group.iconKey),
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            haptics.tap()
                                            editingGroup = group
                                        },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${group.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            haptics.reject()
                                            onDeleteGroup(group.id)
                                        },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete ${group.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (idx < groups.lastIndex) {
                                    LiquidGlassHairline(startInset = 64.dp)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Deleting a group only unassigns recordings — audio files are never removed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateOrEditGroupDialog(
            onConfirm = { name, colorKey, iconKey ->
                showCreateDialog = false
                onCreateGroup(name, colorKey, iconKey)
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    editingGroup?.let { target ->
        CreateOrEditGroupDialog(
            initialGroup = target,
            onConfirm = { name, colorKey, iconKey ->
                editingGroup = null
                onUpdateGroup(target.copy(name = name, colorKey = colorKey, iconKey = iconKey))
            },
            onDelete = {
                editingGroup = null
                onDeleteGroup(target.id)
            },
            onDismiss = { editingGroup = null },
        )
    }
}
