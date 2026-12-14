package com.krono.app.ui.feature.categories

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.ui.components.CategoryIconMapper
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoEmptyView
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoColors
import com.krono.app.ui.theme.kronoLayout

@Composable
fun CategoriesRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is CategoriesUiEffect.ShowSnackbar -> {
                        snackbarHostState.showSnackbar(effect.message)
                    }
                }
            }
        }
    }

    CategoriesScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (CategoriesUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    Text(
                        text = "Categorías",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onEvent(CategoriesUiEvent.OpenCreateDialog) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.navigationBarsPadding(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Nueva categoría",
                )
            }
        },
    ) { innerPadding ->
        KronoAdaptiveContainer(
            maxWidth = layout.formMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            AnimatedContent(
                targetState = uiState,
                contentKey = { state ->
                    when {
                        state.isLoading -> "loading"
                        state.errorMessage != null -> "error"
                        state.isEmpty -> "empty"
                        else -> "content"
                    }
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith
                        fadeOut(animationSpec = tween(150))
                },
                label = "categoriesContent",
            ) { state ->
                when {
                    state.isLoading -> {
                        KronoLoadingView(message = "Cargando categorías...")
                    }

                    state.errorMessage != null -> {
                        KronoErrorView(
                            title = "No se pudieron cargar las categorías",
                            message = state.errorMessage,
                            onRetry = { onEvent(CategoriesUiEvent.Retry) },
                        )
                    }

                    state.isEmpty -> {
                        KronoEmptyView(
                            icon = Icons.Rounded.Category,
                            title = "Sin categorías",
                            subtitle = "Crea categorías personalizadas con colores e iconos para organizar tus tareas.",
                            actionLabel = "Crear categoría",
                            onAction = { onEvent(CategoriesUiEvent.OpenCreateDialog) },
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = layout.horizontalMargin,
                                end = layout.horizontalMargin,
                                top = KronoSpacing.sm,
                                bottom = navBarBottom + 92.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                        ) {
                            item(key = "section_custom") {
                                Text(
                                    text = "Personalizadas",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(vertical = KronoSpacing.xs)
                                        .semantics { heading() },
                                )
                            }

                            if (state.customCategories.isEmpty()) {
                                item(key = "empty_custom_hint") {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Todavía no creaste categorías personalizadas. Pulsa el botón + para agregar una.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(KronoSpacing.lg),
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = state.customCategories,
                                    key = { "custom_${it.category.id}" },
                                ) { item ->
                                    CategoryRowCard(
                                        item = item,
                                        onEdit = { onEvent(CategoriesUiEvent.OpenEditDialog(item)) },
                                        onDelete = { onEvent(CategoriesUiEvent.RequestDelete(item)) },
                                    )
                                }
                            }

                            item(key = "section_default") {
                                Spacer(modifier = Modifier.height(KronoSpacing.md))
                                Text(
                                    text = "Predeterminadas",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(vertical = KronoSpacing.xs)
                                        .semantics { heading() },
                                )
                            }

                            items(
                                items = state.defaultCategories,
                                key = { "default_${it.category.id}" },
                            ) { item ->
                                CategoryRowCard(
                                    item = item,
                                    onEdit = null,
                                    onDelete = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val dialogState = uiState.dialogState
    if (dialogState != null) {
        CategoryFormDialog(
            state = dialogState,
            onNameChange = { onEvent(CategoriesUiEvent.DialogNameChanged(it)) },
            onColorSelect = { onEvent(CategoriesUiEvent.DialogColorSelected(it)) },
            onIconSelect = { onEvent(CategoriesUiEvent.DialogIconSelected(it)) },
            onSave = { onEvent(CategoriesUiEvent.SaveCategory) },
            onDismiss = { onEvent(CategoriesUiEvent.DismissDialog) },
        )
    }

    val pendingDelete = uiState.categoryPendingDelete
    if (pendingDelete != null) {
        val count = pendingDelete.totalTaskCount
        val message = if (count > 0) {
            val taskWord = if (count == 1) "1 tarea asociada se reasignará" else "$count tareas asociadas se reasignarán"
            "Se eliminará la categoría \"${pendingDelete.category.name}\". $taskWord automáticamente a la categoría Otros."
        } else {
            "Se eliminará la categoría \"${pendingDelete.category.name}\". Esta acción no se puede deshacer."
        }
        KronoConfirmDialog(
            title = "Eliminar categoría",
            message = message,
            confirmLabel = "Eliminar",
            onConfirm = { onEvent(CategoriesUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(CategoriesUiEvent.DismissDelete) },
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
        )
    }
}

@Composable
private fun CategoryRowCard(
    item: CategoryWithTaskCount,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val category = item.category
    val isDark = MaterialTheme.kronoColors.isDark
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val iconContainer = KronoCategoryPalette.chipContainerColor(category.colorHex, isDark)
    val iconTint = Color(category.colorHex)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = KronoSpacing.md,
                    end = KronoSpacing.xs,
                    top = KronoSpacing.sm,
                    bottom = KronoSpacing.sm,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CategoryIconMapper.mapIcon(category.iconName),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = iconTint,
                )
            }

            Spacer(modifier = Modifier.width(KronoSpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = when {
                    item.totalTaskCount == 0 -> "Sin tareas"
                    item.pendingTaskCount == 1 -> "1 pendiente · ${item.totalTaskCount} en total"
                    else -> "${item.pendingTaskCount} pendientes · ${item.totalTaskCount} en total"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (category.isDefault) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.padding(end = KronoSpacing.md),
                ) {
                    Text(
                        text = "Base",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            } else {
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar categoría ${category.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar categoría ${category.name}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
