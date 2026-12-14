package com.krono.app.ui.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.krono.app.ui.components.CategoryIconMapper
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryFormDialog(
    state: CategoryDialogState,
    onNameChange: (String) -> Unit,
    onColorSelect: (Long) -> Unit,
    onIconSelect: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.kronoColors.isDark
    val selectedColor = Color(state.selectedColorHex)
    val nameFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (!state.isEditMode && state.name.isEmpty()) {
            runCatching { nameFocusRequester.requestFocus() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = if (state.isEditMode) "Editar categoría" else "Nueva categoría",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(KronoSpacing.lg),
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text("Nombre *") },
                    placeholder = { Text("Ej. Idiomas, Finanzas...") },
                    singleLine = true,
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { error -> { Text(error) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!state.isSaving) onSave()
                        },
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(nameFocusRequester),
                )

                Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                    Text(
                        text = "Color identificativo",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                    ) {
                        KronoCategoryPalette.options.forEach { option ->
                            val isSelected = option.argb == state.selectedColorHex
                            val checkTint = if (option.color.luminance() > 0.45f) {
                                Color(0xFF0F172A)
                            } else {
                                Color.White
                            }
                            Box(
                                modifier = Modifier
                                    .size(KronoSpacing.minTouchTarget)
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.RadioButton,
                                        onClick = { onColorSelect(option.argb) },
                                    )
                                    .semantics {
                                        contentDescription = "Color ${option.name}"
                                        selected = isSelected
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(option.color)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 2.5.dp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    shape = CircleShape,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = checkTint,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                    Text(
                        text = "Icono",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                    ) {
                        CategoryIconMapper.selectableIcons.forEach { iconOption ->
                            val isSelected = iconOption.key == state.selectedIconName
                            Box(
                                modifier = Modifier
                                    .size(KronoSpacing.minTouchTarget)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            KronoCategoryPalette.chipContainerColor(
                                                state.selectedColorHex,
                                                isDark,
                                            )
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = selectedColor,
                                                shape = CircleShape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable(
                                        role = Role.RadioButton,
                                        onClick = { onIconSelect(iconOption.key) },
                                    )
                                    .semantics {
                                        contentDescription = "Icono ${iconOption.label}"
                                        selected = isSelected
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = iconOption.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = if (isSelected) {
                                        selectedColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(KronoSpacing.xs))
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(KronoSpacing.sm))
                }
                Text(if (state.isEditMode) "Guardar" else "Crear")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isSaving,
                modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
            ) {
                Text("Cancelar")
            }
        },
    )
}
