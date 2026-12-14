package com.krono.app.ui.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.BuildConfig
import com.krono.app.core.common.AppResult
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.BackupPayload
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.notifications.alarm.AndroidExactAlarmPermissionChecker
import com.krono.app.notifications.channel.NotificationChannelManager
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoColors
import com.krono.app.ui.theme.kronoLayout
import java.io.ByteArrayOutputStream
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(SettingsUiEvent.RefreshSystemStatus)
        onPauseOrDispose { }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup { json ->
                writeBackupToUri(context, uri, json)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromSource {
                readBackupFromUri(context, uri)
            }
        }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is SettingsUiEffect.ShowSnackbar -> {
                        snackbarHostState.showSnackbar(effect.message)
                    }

                    is SettingsUiEffect.LaunchExportDocument -> {
                        runCatching {
                            exportLauncher.launch(effect.suggestedFilename)
                        }.onFailure {
                            snackbarHostState.showSnackbar("No se pudo abrir el selector de archivos.")
                        }
                    }

                    SettingsUiEffect.LaunchImportDocument -> {
                        runCatching {
                            importLauncher.launch(IMPORT_MIME_TYPES)
                        }.onFailure {
                            snackbarHostState.showSnackbar("No se pudo abrir el selector de archivos.")
                        }
                    }
                }
            }
        }
    }

    val showSettingsLaunchError: () -> Unit = {
        coroutineScope.launch {
            snackbarHostState.showSnackbar("No se pudo abrir la pantalla de ajustes del sistema.")
        }
    }

    SettingsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        onManageCategories = onManageCategories,
        onOpenAppNotificationSettings = {
            val opened = launchSettingsIntent(
                context = context,
                primary = NotificationChannelManager.createAppNotificationSettingsIntent(context),
                fallback = createAppDetailsIntent(context),
            )
            if (!opened) showSettingsLaunchError()
        },
        onOpenExactAlarmSettings = {
            val opened = launchSettingsIntent(
                context = context,
                primary = AndroidExactAlarmPermissionChecker.createRequestExactAlarmSettingsIntent(context),
                fallback = createAppDetailsIntent(context),
            )
            if (!opened) showSettingsLaunchError()
        },
        onOpenBatteryOptimizationSettings = {
            val opened = launchSettingsIntent(
                context = context,
                primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                fallback = createAppDetailsIntent(context),
            )
            if (!opened) showSettingsLaunchError()
        },
        onOpenChannelSettings = { channelId ->
            val opened = launchSettingsIntent(
                context = context,
                primary = NotificationChannelManager.createChannelSettingsIntent(context, channelId),
                fallback = NotificationChannelManager.createAppNotificationSettingsIntent(context),
            )
            if (!opened) showSettingsLaunchError()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (SettingsUiEvent) -> Unit,
    onManageCategories: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onOpenChannelSettings: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val supportsAndroid12Features = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout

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
                        text = "Configuración",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
            )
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
                        else -> "content"
                    }
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith
                        fadeOut(animationSpec = tween(150))
                },
                label = "settingsContent",
            ) { state ->
                when {
                    state.isLoading -> {
                        KronoLoadingView(message = "Cargando configuración...")
                    }

                    state.errorMessage != null -> {
                        KronoErrorView(
                            title = "No se pudo cargar la configuración",
                            message = state.errorMessage,
                            onRetry = { onEvent(SettingsUiEvent.Retry) },
                        )
                    }

                    else -> {
                        val preferences = state.preferences
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = layout.horizontalMargin,
                                end = layout.horizontalMargin,
                                top = KronoSpacing.sm,
                                bottom = KronoSpacing.xxl,
                            ),
                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                        ) {
                            if (state.isBusy) {
                                item(key = "busy_indicator") {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            // 1. Personalización
                            item(key = "section_personalization") {
                                SettingsSectionHeader(title = "Personalización")
                                Spacer(modifier = Modifier.height(KronoSpacing.xs))
                                SettingsCardSurface {
                                    SettingsClickableRow(
                                        icon = Icons.Rounded.Person,
                                        title = "Nombre para saludo",
                                        subtitle = preferences.userDisplayName.ifBlank {
                                            "Sin configurar · Saludo general en Inicio"
                                        },
                                        onClick = { onEvent(SettingsUiEvent.OpenEditDisplayName) },
                                    )
                                }
                            }

                            // 2. Apariencia
                            item(key = "section_appearance") {
                                SettingsSectionHeader(title = "Apariencia")
                                Spacer(modifier = Modifier.height(KronoSpacing.xs))
                                SettingsCardSurface {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(KronoSpacing.lg),
                                        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = "Tema de la aplicación",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }

                                        val modes = ThemeMode.entries
                                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                            modes.forEachIndexed { index, mode ->
                                                SegmentedButton(
                                                    selected = preferences.themeMode == mode,
                                                    onClick = { onEvent(SettingsUiEvent.UpdateThemeMode(mode)) },
                                                    shape = SegmentedButtonDefaults.itemShape(
                                                        index = index,
                                                        count = modes.size,
                                                    ),
                                                    label = {
                                                        Text(
                                                            text = mode.toSpanishLabel(),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    if (supportsAndroid12Features) {
                                        SettingsDivider()
                                        SettingsSwitchRow(
                                            icon = Icons.Rounded.Palette,
                                            title = "Colores dinámicos",
                                            subtitle = "Adapta la paleta principal al fondo de pantalla (Material You)",
                                            checked = preferences.useDynamicColor,
                                            onCheckedChange = {
                                                onEvent(SettingsUiEvent.UpdateUseDynamicColor(it))
                                            },
                                        )
                                    }
                                }
                            }

                            // 3. Notificaciones y recordatorios
                            item(key = "section_notifications") {
                                SettingsSectionHeader(title = "Notificaciones y recordatorios")
                                Spacer(modifier = Modifier.height(KronoSpacing.xs))
                                Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                                    SettingsCardSurface {
                                        SettingsSwitchRow(
                                            icon = if (preferences.notificationsEnabled) {
                                                Icons.Rounded.NotificationsActive
                                            } else {
                                                Icons.Rounded.NotificationsOff
                                            },
                                            title = "Activar notificaciones",
                                            subtitle = if (preferences.notificationsEnabled) {
                                                "Los recordatorios programados se entregarán normalmente"
                                            } else {
                                                "Los avisos automáticos están pausados en Krono"
                                            },
                                            checked = preferences.notificationsEnabled,
                                            onCheckedChange = {
                                                onEvent(SettingsUiEvent.UpdateNotificationsEnabled(it))
                                            },
                                        )

                                        SettingsDivider()

                                        SettingsSubsectionLabel(text = "Estado de permisos en este dispositivo")

                                        PermissionStatusRow(
                                            icon = if (state.systemPermissions.notificationsGranted) {
                                                Icons.Rounded.Notifications
                                            } else {
                                                Icons.Rounded.NotificationsOff
                                            },
                                            title = "Permiso de notificaciones",
                                            subtitle = if (state.systemPermissions.notificationsGranted) {
                                                "Notificaciones habilitadas en el sistema"
                                            } else {
                                                "Bloqueadas en ajustes de Android · Toca para activar"
                                            },
                                            isHealthy = state.systemPermissions.notificationsGranted,
                                            badgeLabel = if (state.systemPermissions.notificationsGranted) {
                                                "Activo"
                                            } else {
                                                "Inactivo"
                                            },
                                            onClick = onOpenAppNotificationSettings,
                                        )

                                        if (supportsAndroid12Features) {
                                            SettingsDivider()
                                            PermissionStatusRow(
                                                icon = Icons.Rounded.Alarm,
                                                title = "Alarmas y recordatorios exactos",
                                                subtitle = if (state.systemPermissions.canScheduleExactAlarms) {
                                                    "Permiso concedido para disparar avisos al minuto exacto"
                                                } else {
                                                    "Modo aproximado activo · Toca para permitir alarmas exactas"
                                                },
                                                isHealthy = state.systemPermissions.canScheduleExactAlarms,
                                                badgeLabel = if (state.systemPermissions.canScheduleExactAlarms) {
                                                    "Exacto"
                                                } else {
                                                    "Aproximado"
                                                },
                                                onClick = onOpenExactAlarmSettings,
                                            )
                                        }

                                        SettingsDivider()
                                        val batteryOk = state.systemPermissions.isIgnoringBatteryOptimizations
                                        PermissionStatusRow(
                                            icon = if (batteryOk) {
                                                Icons.Rounded.BatteryChargingFull
                                            } else {
                                                Icons.Rounded.BatteryAlert
                                            },
                                            title = "Optimización de batería",
                                            subtitle = if (batteryOk) {
                                                "Krono no tiene restricciones de energía en segundo plano"
                                            } else {
                                                "El ahorro agresivo puede retrasar alarmas en segundo plano. Toca para configurar."
                                            },
                                            isHealthy = batteryOk,
                                            badgeLabel = if (batteryOk) "Óptimo" else "Revisar",
                                            onClick = onOpenBatteryOptimizationSettings,
                                        )
                                    }

                                    SettingsCardSurface {
                                        SettingsClickableRow(
                                            icon = Icons.Rounded.AccessTime,
                                            title = "Horario habitual de recordatorios",
                                            subtitle = "Hora base para tareas sin hora fija: ${
                                                DateTimeFormatters.formatTime(preferences.defaultReminderTime)
                                            }",
                                            trailingBadge = DateTimeFormatters.formatTime(preferences.defaultReminderTime),
                                            onClick = { onEvent(SettingsUiEvent.OpenDefaultReminderTimePicker) },
                                        )

                                        SettingsDivider()

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(KronoSpacing.lg),
                                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                        ) {
                                            Text(
                                                text = "Avisos predeterminados al crear tareas",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Se seleccionan automáticamente al asignar fecha a una nueva tarea",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                                            ) {
                                                FilterChip(
                                                    selected = 0 in preferences.defaultReminderOffsetsMinutes,
                                                    onClick = {
                                                        onEvent(SettingsUiEvent.ToggleDefaultReminderOffset(0))
                                                    },
                                                    label = { Text("En la hora") },
                                                )
                                                TaskReminder.PRESET_BEFORE_OFFSETS.forEach { offset ->
                                                    FilterChip(
                                                        selected = offset in preferences.defaultReminderOffsetsMinutes,
                                                        onClick = {
                                                            onEvent(
                                                                SettingsUiEvent.ToggleDefaultReminderOffset(offset),
                                                            )
                                                        },
                                                        label = { Text(formatShortOffsetLabel(offset)) },
                                                    )
                                                }
                                            }
                                        }

                                        SettingsDivider()

                                        SettingsSwitchRow(
                                            icon = Icons.Rounded.Notifications,
                                            title = "Avisos de tareas vencidas",
                                            subtitle = "Notifica cuando una tarea supera su fecha y hora límite",
                                            checked = preferences.overdueNotificationsEnabled,
                                            onCheckedChange = {
                                                onEvent(SettingsUiEvent.UpdateOverdueNotificationsEnabled(it))
                                            },
                                        )

                                        SettingsDivider()

                                        SettingsClickableRow(
                                            icon = Icons.Rounded.Timer,
                                            title = "Minutos de gracia tras vencer",
                                            subtitle = "Tiempo adicional tras la hora límite antes del aviso de vencida",
                                            trailingBadge = "${preferences.overdueGraceMinutes} min",
                                            enabled = preferences.overdueNotificationsEnabled,
                                            onClick = { onEvent(SettingsUiEvent.OpenOverdueGracePicker) },
                                        )

                                        SettingsDivider()

                                        SettingsClickableRow(
                                            icon = Icons.Rounded.Snooze,
                                            title = "Duración al posponer",
                                            subtitle = "Tiempo usado por el botón rápido en notificaciones y hojas",
                                            trailingBadge = "${preferences.defaultSnoozeMinutes} min",
                                            onClick = { onEvent(SettingsUiEvent.OpenSnoozePicker) },
                                        )

                                        SettingsDivider()

                                        SettingsSwitchRow(
                                            icon = Icons.Rounded.Repeat,
                                            title = "Persistencia automática en Urgente",
                                            subtitle = "Activa recordatorios repetidos al crear tareas con prioridad Urgente",
                                            checked = preferences.autoPersistentForUrgent,
                                            onCheckedChange = {
                                                onEvent(SettingsUiEvent.UpdateAutoPersistentForUrgent(it))
                                            },
                                        )

                                        SettingsDivider()

                                        SettingsClickableRow(
                                            icon = Icons.Rounded.Repeat,
                                            title = "Intervalo de repetición persistente",
                                            subtitle = "Frecuencia entre avisos repetidos",
                                            trailingBadge = "${preferences.persistentRepeatIntervalMinutes} min",
                                            onClick = { onEvent(SettingsUiEvent.OpenRepeatIntervalPicker) },
                                        )

                                        SettingsDivider()

                                        SettingsClickableRow(
                                            icon = Icons.Rounded.Repeat,
                                            title = "Tope de repeticiones",
                                            subtitle = "Máximo de avisos consecutivos por recordatorio persistente",
                                            trailingBadge = "${preferences.persistentMaxRepeats}",
                                            onClick = { onEvent(SettingsUiEvent.OpenMaxRepeatsPicker) },
                                        )
                                    }

                                    if (state.channels.isNotEmpty()) {
                                        SettingsCardSurface {
                                            SettingsSubsectionLabel(text = "Canales de sonido y vibración (Android)")
                                            state.channels.forEachIndexed { index, channel ->
                                                if (index > 0) SettingsDivider()
                                                NotificationChannelRow(
                                                    channel = channel,
                                                    onClick = { onOpenChannelSettings(channel.channelId) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Organización
                            item(key = "section_organization") {
                                SettingsSectionHeader(title = "Organización")
                                Spacer(modifier = Modifier.height(KronoSpacing.xs))
                                SettingsCardSurface {
                                    SettingsClickableRow(
                                        icon = Icons.Rounded.Category,
                                        title = "Gestionar categorías",
                                        subtitle = "Crea, edita o elimina categorías personalizadas",
                                        onClick = onManageCategories,
                                    )

                                    SettingsDivider()

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(KronoSpacing.lg),
                                        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarToday,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = "Primer día de la semana",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }

                                        val supportedDays = UserPreferences.SUPPORTED_FIRST_DAYS_OF_WEEK
                                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                            supportedDays.forEachIndexed { index, day ->
                                                SegmentedButton(
                                                    selected = preferences.firstDayOfWeek == day,
                                                    onClick = { onEvent(SettingsUiEvent.UpdateFirstDayOfWeek(day)) },
                                                    shape = SegmentedButtonDefaults.itemShape(
                                                        index = index,
                                                        count = supportedDays.size,
                                                    ),
                                                    label = {
                                                        Text(
                                                            text = day.toSpanishLabel(),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 5. Datos locales
                            item(key = "section_local_data") {
                                SettingsSectionHeader(title = "Datos locales")
                                Spacer(modifier = Modifier.height(KronoSpacing.xs))
                                SettingsCardSurface {
                                    val lastBackupSubtitle = if (preferences.lastBackupEpochMillis > 0L) {
                                        "Último respaldo: ${
                                            formatBackupTimestamp(preferences.lastBackupEpochMillis, state.zoneId)
                                        }"
                                    } else {
                                        "Guarda una copia completa en JSON (tareas, categorías y ajustes)"
                                    }

                                    SettingsClickableRow(
                                        icon = Icons.Rounded.Download,
                                        title = "Exportar datos (JSON)",
                                        subtitle = lastBackupSubtitle,
                                        enabled = !state.isBusy,
                                        onClick = { onEvent(SettingsUiEvent.RequestExportBackup) },
                                    )

                                    SettingsDivider()

                                    SettingsClickableRow(
                                        icon = Icons.Rounded.UploadFile,
                                        title = "Importar datos (JSON)",
                                        subtitle = "Restaura un respaldo JSON reemplazando los datos actuales",
                                        enabled = !state.isBusy,
                                        onClick = { onEvent(SettingsUiEvent.RequestImportBackup) },
                                    )

                                    SettingsDivider()

                                    SettingsClickableRow(
                                        icon = Icons.Rounded.DeleteOutline,
                                        title = "Eliminar todos los datos",
                                        subtitle = "Borra tareas, historial, recordatorios, categorías personalizadas y ajustes",
                                        titleColor = MaterialTheme.colorScheme.error,
                                        iconTint = MaterialTheme.colorScheme.error,
                                        enabled = !state.isBusy,
                                        showChevron = false,
                                        onClick = { onEvent(SettingsUiEvent.RequestClearAllData) },
                                    )
                                }
                            }

                            item(key = "app_footer") {
                                Text(
                                    text = "Krono · v${BuildConfig.VERSION_NAME} · Almacenamiento 100% local",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = KronoSpacing.sm),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    SettingsDialogsHost(
        uiState = uiState,
        onEvent = onEvent,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsDialogsHost(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
) {
    when (val dialog = uiState.activeDialog) {
        is SettingsDialog.EditDisplayName -> {
            AlertDialog(
                onDismissRequest = { onEvent(SettingsUiEvent.DismissDialog) },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = {
                    Text(
                        text = "Nombre para el saludo",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    OutlinedTextField(
                        value = dialog.draftName,
                        onValueChange = { onEvent(SettingsUiEvent.DisplayNameDraftChanged(it)) },
                        label = { Text("Tu nombre") },
                        placeholder = { Text("Ej. Sofía") },
                        singleLine = true,
                        supportingText = {
                            Text("Se mostrará en el saludo diario de Inicio (opcional).")
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onEvent(SettingsUiEvent.SaveDisplayName) },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onEvent(SettingsUiEvent.SaveDisplayName) },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Guardar")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onEvent(SettingsUiEvent.DismissDialog) },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Cancelar")
                    }
                },
            )
        }

        SettingsDialog.PickDefaultReminderTime -> {
            val initialTime = uiState.preferences.defaultReminderTime
            val timePickerState = rememberTimePickerState(
                initialHour = initialTime.hour,
                initialMinute = initialTime.minute,
                is24Hour = true,
            )
            AlertDialog(
                onDismissRequest = { onEvent(SettingsUiEvent.DismissDialog) },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = {
                    Text(
                        text = "Horario habitual",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = { TimePicker(state = timePickerState) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onEvent(
                                SettingsUiEvent.UpdateDefaultReminderTime(
                                    hour = timePickerState.hour,
                                    minute = timePickerState.minute,
                                ),
                            )
                        },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onEvent(SettingsUiEvent.DismissDialog) },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Cancelar")
                    }
                },
            )
        }

        SettingsDialog.PickOverdueGraceMinutes -> {
            IntOptionPickerDialog(
                title = "Minutos de gracia",
                options = listOf(5, 15, 30, 60, 120),
                selectedValue = uiState.preferences.overdueGraceMinutes,
                formatLabel = { "$it min" },
                onSelect = { onEvent(SettingsUiEvent.UpdateOverdueGraceMinutes(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
            )
        }

        SettingsDialog.PickDefaultSnoozeMinutes -> {
            IntOptionPickerDialog(
                title = "Duración al posponer",
                options = listOf(5, 10, 15, 30, 60),
                selectedValue = uiState.preferences.defaultSnoozeMinutes,
                formatLabel = { "$it min" },
                onSelect = { onEvent(SettingsUiEvent.UpdateDefaultSnoozeMinutes(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
            )
        }

        SettingsDialog.PickPersistentRepeatInterval -> {
            IntOptionPickerDialog(
                title = "Intervalo de repetición",
                options = listOf(5, 10, 15, 30, 60),
                selectedValue = uiState.preferences.persistentRepeatIntervalMinutes,
                formatLabel = { "Cada $it min" },
                onSelect = { onEvent(SettingsUiEvent.UpdatePersistentRepeatIntervalMinutes(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
            )
        }

        SettingsDialog.PickPersistentMaxRepeats -> {
            IntOptionPickerDialog(
                title = "Tope de repeticiones",
                options = listOf(3, 5, 10, 15, 20),
                selectedValue = uiState.preferences.persistentMaxRepeats,
                formatLabel = { "$it avisos" },
                onSelect = { onEvent(SettingsUiEvent.UpdatePersistentMaxRepeats(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
            )
        }

        is SettingsDialog.ConfirmImportBackup -> {
            KronoConfirmDialog(
                title = "Importar respaldo JSON",
                message = "Esta acción reemplazará todas tus tareas, recordatorios, categorías personalizadas y preferencias actuales con el contenido del archivo seleccionado. ¿Deseas continuar?",
                confirmLabel = "Importar",
                onConfirm = { onEvent(SettingsUiEvent.ConfirmImportBackup) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
                icon = Icons.Rounded.UploadFile,
                isDestructive = false,
            )
        }

        SettingsDialog.ConfirmClearAllData -> {
            KronoConfirmDialog(
                title = "Eliminar todos los datos",
                message = "Esta acción eliminará todas tus tareas, historial, recordatorios, categorías personalizadas y preferencias de forma irreversible.",
                confirmLabel = "Eliminar todo",
                onConfirm = { onEvent(SettingsUiEvent.ConfirmClearAllData) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDialog) },
                icon = Icons.Rounded.DeleteOutline,
                isDestructive = true,
            )
        }

        null -> Unit
    }
}

@Composable
private fun IntOptionPickerDialog(
    title: String,
    options: List<Int>,
    selectedValue: Int,
    formatLabel: (Int) -> String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val mergedOptions = remember(options, selectedValue) {
        if (selectedValue in options) options else (options + selectedValue).sorted()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column {
                mergedOptions.forEach { value ->
                    val selected = value == selectedValue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = KronoSpacing.minTouchTarget)
                            .selectable(
                                selected = selected,
                                onClick = { onSelect(value) },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = KronoSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                        )
                        Spacer(modifier = Modifier.width(KronoSpacing.md))
                        Text(
                            text = formatLabel(value),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
            ) {
                Text("Cerrar")
            }
        },
    )
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = KronoSpacing.xs)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsSubsectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(
                start = KronoSpacing.lg,
                end = KronoSpacing.lg,
                top = KronoSpacing.md,
                bottom = KronoSpacing.xs,
            )
            .semantics { heading() },
    )
}

@Composable
private fun SettingsCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.kronoColors.isDark
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = KronoSpacing.lg),
    )
}

@Composable
private fun SettingsClickableRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    showChevron: Boolean = true,
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KronoSpacing.minTouchTarget)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint.copy(alpha = alpha),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(KronoSpacing.md))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor.copy(alpha = alpha),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
        if (trailingBadge != null) {
            Spacer(modifier = Modifier.width(KronoSpacing.sm))
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = trailingBadge,
                    style = KronoNumericTypography.timeMeta,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(KronoSpacing.xs))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KronoSpacing.minTouchTarget)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(KronoSpacing.md))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(KronoSpacing.sm))
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isHealthy: Boolean,
    badgeLabel: String,
    onClick: () -> Unit,
) {
    val extendedColors = MaterialTheme.kronoColors
    val badgeContainer = if (isHealthy) {
        extendedColors.successContainer
    } else {
        extendedColors.warningContainer
    }
    val badgeContent = if (isHealthy) {
        extendedColors.onSuccessContainer
    } else {
        extendedColors.onWarningContainer
    }
    val iconColor = if (isHealthy) extendedColors.success else extendedColors.warning

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KronoSpacing.minTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(KronoSpacing.md))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(KronoSpacing.sm))
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = badgeContainer,
        ) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = badgeContent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.width(KronoSpacing.xs))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NotificationChannelRow(
    channel: NotificationChannelStatus,
    onClick: () -> Unit,
) {
    val extendedColors = MaterialTheme.kronoColors
    val statusText = formatChannelStatusSummary(channel)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KronoSpacing.minTouchTarget)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = channel.name.ifBlank { channel.channelId },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (channel.description.isNotBlank()) {
                Text(
                    text = channel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (channel.isEnabled) {
                    extendedColors.success
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        Spacer(modifier = Modifier.width(KronoSpacing.sm))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatChannelStatusSummary(channel: NotificationChannelStatus): String {
    if (!channel.isEnabled) return "Silenciado en los ajustes del sistema"
    val capabilities = buildList {
        if (channel.hasSound) add("Sonido")
        if (channel.hasVibration) add("Vibración")
    }
    return if (capabilities.isEmpty()) {
        "Activo · Silencioso"
    } else {
        "Activo · ${capabilities.joinToString(" y ")}"
    }
}

private fun formatShortOffsetLabel(offsetMinutes: Int): String = when (offsetMinutes) {
    60 -> "1 h"
    else -> "$offsetMinutes min"
}

private fun formatBackupTimestamp(epochMillis: Long, zoneId: ZoneId): String {
    val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
    val date = DateTimeFormatters.formatMediumDate(zoned.toLocalDate())
    val time = DateTimeFormatters.formatTime(zoned.toLocalTime())
    return "$date · $time"
}

private fun ThemeMode.toSpanishLabel(): String = when (this) {
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
    ThemeMode.SYSTEM -> "Automático"
}

private fun DayOfWeek.toSpanishLabel(): String = when (this) {
    DayOfWeek.MONDAY -> "Lunes"
    DayOfWeek.TUESDAY -> "Martes"
    DayOfWeek.WEDNESDAY -> "Miércoles"
    DayOfWeek.THURSDAY -> "Jueves"
    DayOfWeek.FRIDAY -> "Viernes"
    DayOfWeek.SATURDAY -> "Sábado"
    DayOfWeek.SUNDAY -> "Domingo"
}

private fun writeBackupToUri(
    context: Context,
    uri: Uri,
    json: String,
): AppResult<Unit> {
    return try {
        val resolver = context.contentResolver
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri)
            ?: return AppResult.Error("No se pudo abrir el archivo de destino.")

        stream.use { output ->
            output.write(json.toByteArray(Charsets.UTF_8))
            output.flush()
        }
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Error("No se pudo guardar el archivo de respaldo.", e)
    }
}

private fun readBackupFromUri(
    context: Context,
    uri: Uri,
): AppResult<String> {
    return try {
        val stream = context.contentResolver.openInputStream(uri)
            ?: return AppResult.Error("No se pudo abrir el archivo seleccionado.")

        val raw = stream.use { input ->
            val buffer = ByteArray(8 * 1024)
            val out = ByteArrayOutputStream()
            var totalBytes = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                totalBytes += read
                if (totalBytes > BackupPayload.MAX_BACKUP_BYTES) {
                    return AppResult.Error("El archivo seleccionado supera el tamaño máximo de 20 MB.")
                }
                out.write(buffer, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }

        if (raw.isBlank()) {
            AppResult.Error("El archivo seleccionado está vacío.")
        } else {
            AppResult.Success(raw)
        }
    } catch (e: Exception) {
        AppResult.Error("No se pudo leer el archivo seleccionado.", e)
    }
}

private fun createAppDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
    }

private fun launchSettingsIntent(
    context: Context,
    primary: Intent,
    fallback: Intent,
): Boolean {
    val launchedPrimary = runCatching {
        context.startActivity(primary)
        true
    }.getOrDefault(false)
    if (launchedPrimary) return true
    return runCatching {
        context.startActivity(fallback)
        true
    }.getOrDefault(false)
}

private val IMPORT_MIME_TYPES = arrayOf(
    "application/json",
    "text/plain",
    "application/octet-stream",
)

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    KronoTheme {
        Surface {
            SettingsScreen(
                uiState = SettingsUiState(
                    isLoading = false,
                    preferences = UserPreferences(
                        userDisplayName = "Sofía",
                        themeMode = ThemeMode.SYSTEM,
                        lastBackupEpochMillis = 1_765_460_000_000L,
                    ),
                    systemPermissions = SystemPermissionsStatus(
                        hasPostNotificationsPermission = true,
                        areSystemNotificationsEnabled = true,
                        canScheduleExactAlarms = false,
                        isIgnoringBatteryOptimizations = false,
                    ),
                    channels = persistentListOf(
                        NotificationChannelStatus(
                            channelId = NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL,
                            name = "Recordatorios de tareas",
                            description = "Avisos anticipados y en la hora de vencimiento de tus tareas.",
                            isEnabled = true,
                            importance = 4,
                            hasSound = true,
                            hasVibration = true,
                        ),
                    ),
                ),
                snackbarHostState = remember { SnackbarHostState() },
                onEvent = {},
                onManageCategories = {},
                onOpenAppNotificationSettings = {},
                onOpenExactAlarmSettings = {},
                onOpenBatteryOptimizationSettings = {},
                onOpenChannelSettings = {},
            )
        }
    }
}
