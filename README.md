# Krono

Aplicación móvil nativa para **Android** 100% **offline-first** diseñada para gestionar tareas, actividades diarias, fechas límite, estadísticas de productividad y recordatorios automatizados de alta fiabilidad (personal, universidad, trabajo, salud, compras y categorías personalizadas).

---

## Funcionalidades Principales

- **Gestión de Tareas**: creación rápida, edición, eliminación, prioridades (`Baja`, `Media`, `Alta`, `Urgente`), fecha y hora límite, categorías con color e icono, completar con **Deshacer**, historial de completadas, posponer aviso (`+10 min`) y reprogramación de vencimiento.
- **Motor de Recordatorios y Notificaciones (Prioridad Crítica)**:
  - Múltiples recordatorios por tarea (`5 min`, `15 min`, `30 min`, `1 hora` antes y en la hora exacta).
  - Recordatorios **persistentes / repetidos** (hasta completar, posponer o alcanzar el límite configurado).
  - Acciones rápidas en la notificación: **Completar**, **Posponer 10 min** y **Abrir tarea** (`krono://task/{taskId}`).
  - Avisos de tareas **vencidas** con política anti-inundación (resumen consolidado cuando hay `> 3` vencidas con deep link `krono://tasks?filter=overdue`).
  - Supervivencia a cierre de app y reinicio del dispositivo (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).
  - Garantía **anti-duplicados** en 5 capas y soporte de permisos Android 13+ (`POST_NOTIFICATIONS`) y Android 14+ (`SCHEDULE_EXACT_ALARM` con degradación elegante).
- **Categorías**: 6 categorías predeterminadas protegidas (`Personal`, `Universidad`, `Trabajo`, `Salud`, `Compras`, `Otros`) + CRUD de categorías personalizadas con paleta curada de 12 colores y reasignación atómica a `Otros` al eliminar.
- **Inicio (Dashboard)**: saludo dinámico con nombre personalizable, fecha localizada, contadores clicables (`Pendientes`, `Completadas hoy`, `Vencidas`), progreso diario, próximas tareas y acceso rápido.
- **Tareas (Vistas y Filtros)**: 7 filtros (`Hoy`, `Mañana`, `Próximos 7 días`, `Todas`, `Pendientes`, `Completadas`, `Vencidas`), filtro por categoría, búsqueda por texto y ordenación (`Fecha`, `Prioridad`, `Categoría`).
- **Calendario**: vista **mensual** y **semanal** con `HorizontalPager` + `java.time` (sin librerías externas), indicadores de color de categoría y vencidas por día, y respeto al primer día de la semana (`Lunes`, `Domingo`, `Sábado`).
- **Estadísticas**: completadas por día y por semana, porcentaje de cumplimiento, racha, comparativa pendientes vs completadas y ranking de categorías con gráficas nativas en Jetpack Compose `Canvas`.
- **Configuración y Respaldo Local**: tema (`Claro`, `Oscuro`, `Automático`) + Dynamic Color opcional (API 31+), horario habitual de recordatorios, acceso a canales del sistema Android 8+, primer día de la semana, **Exportar / Importar JSON** mediante SAF (sin permisos de almacenamiento heredados, transacción atómica en Room + reprogramación de alarmas) y **Borrar todos los datos** con confirmación explícita.

---

## Arquitectura y Stack Tecnológico

Krono implementa **Clean Architecture + MVVM + Flujo Unidireccional de Datos (UDF)** en un módulo único `:app` con separación estricta entre capas:

- **`domain/`**: Kotlin puro + `java.time` + `Flow` (sin dependencias de `android.*`, `androidx.*`, Room ni Compose). Contiene modelos, interfaces de repositorios y scheduler, y casos de uso.
- **`data/`**:
  - **Room (`KronoDatabase`, `v1`, `exportSchema = true`)**: tablas `categories`, `tasks` y `task_reminders` con integridad referencial (`SET_NULL` / `CASCADE`), índices optimizados, semilla idempotente de las 6 categorías base (**cero tareas ficticias**) y transiciones **CAS atómicas** (`schedule_version`) contra disparos duplicados.
  - **DataStore Preferences (`krono_preferences`)**: preferencias portables del usuario separadas de flags locales del dispositivo (excluidos de copias de seguridad).
  - **Backup JSON (`kotlinx.serialization`)**: esquema versionado (`schemaVersion = 1`), validación estricta (<= 20 MB, fechas ISO, referencias) e importación atómica con política anti-tormenta de notificaciones pasadas.
  - **Zonas Horarias y DST**: fechas objetivo como tiempo local flotante (`LocalDate`/`LocalTime`) + instante UTC cacheado con `ZonedDateTime.withEarlierOffsetAtOverlap()` y recálculo automático ante `TIMEZONE_CHANGED`/`TIME_SET`.
- **`notifications/`**:
  - **`AlarmManager`** (`AlarmWindowScheduler`, ventana deslizante `K = 100` / horizonte 14 días para evitar el límite OS de 500 alarmas por app) para disparos puntuales en Doze.
  - **`WorkManager`** (`@HiltWorker`): `RescheduleRemindersWorker`, `ReminderReconciliationWorker` (periódico cada 6h) y `NotificationActionFallbackWorker`.
  - **Canales Android 8+**: `krono_channel_reminders_normal`, `krono_channel_reminders_urgent` y `krono_channel_overdue` leídos en vivo desde `NotificationManager` y editables vía `ACTION_CHANNEL_NOTIFICATION_SETTINGS`.
  - **IDs deterministas (`NotificationIdGenerator`)**: particionado de bits positivo garantizando máximo 1 notificación activa por tarea.
- **`ui/`**: Jetpack Compose + **Material Design 3**, Navigation Compose type-safe (`kotlinx.serialization`), `StateFlow` + `collectAsStateWithLifecycle`, colecciones inmutables (`kotlinx-collections-immutable`), edge-to-edge Android 15+, estados `Loading` / `Error` / `Empty` / `Content` y accesibilidad (touch targets >= `48.dp`, `contentDescription`, `tnum`).

### Versiones Clave (`gradle/libs.versions.toml`)
- **SDK**: `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` (Android 15)
- **Toolchain**: Gradle `8.11.1`, AGP `8.7.3`, Kotlin `2.1.0`, KSP `2.1.0-1.0.29` (sin `kapt`), JDK `17`
- **Librerías**: Compose BOM `2025.01.01`, Navigation Compose `2.8.5`, Room `2.7.1`, DataStore `1.1.2`, Hilt `2.55`, WorkManager `2.10.0`, Coroutines `1.9.0`, Serialization JSON `1.7.3`, Immutable Collections `0.3.8`

---

## Estructura de Paquetes (`com.krono.app`)

```text
app/src/main/java/com/krono/app/
├── KronoApplication.kt          # @HiltAndroidApp + HiltWorkerFactory + canales y reconciliación
├── MainActivity.kt              # @AndroidEntryPoint + edge-to-edge + deep links singleTop
├── core/
│   ├── common/                  # AppResult, DispatcherProvider, UiText, DateTimeFormatters
│   └── time/                    # ClockProvider reactivo (medianoche/TZ), DateTimeCalculator
├── domain/
│   ├── model/                   # Entidades de dominio, filtros, estadísticas, backup
│   ├── repository/              # Interfaces de repositorios
│   ├── scheduler/               # Interfaces de ReminderScheduler, NotificationDispatcher, permisos
│   └── usecase/                 # task/, reminder/, category/, dashboard/, calendar/, statistics/, settings/
├── data/
│   ├── local/                   # database/, entity/, dao/ (Room)
│   ├── datastore/               # PreferencesKeys, KronoPreferencesDataSource
│   ├── backup/                  # BackupDto, BackupJsonSerializer, BackupValidator, BackupMappers
│   ├── mapper/                  # Mappers Entity <-> Domain
│   └── repository/              # Implementaciones de los 5 repositorios
├── notifications/
│   ├── channel/                 # NotificationChannelManager, AndroidNotificationPermissionChecker
│   ├── alarm/                   # AlarmWindowScheduler, NotificationIdGenerator, PendingIntentFactory
│   ├── builder/                 # TaskNotificationBuilder, AndroidNotificationDispatcher
│   ├── receiver/                # ReminderAlarmReceiver, NotificationActionReceiver, SystemEventReceiver
│   └── worker/                  # RescheduleRemindersWorker, ReminderReconciliationWorker, FallbackWorker
├── di/                          # CoroutinesModule, TimeModule, DatabaseModule, DataStoreModule, RepositoryModule, NotificationModule
└── ui/
    ├── theme/                   # Color, KronoColors, Type, Shape, Theme (MD3 Light/Dark/Auto)
    ├── components/              # TaskCard, PriorityBadge, CategoryChip, PostponeTaskSheet, StateViews, ConfirmDialog, PermissionBanner
    ├── navigation/              # KronoRoutes, KronoNavHost, KronoBottomBar, DeepLinkHandler, TaskFilterNavigator
    └── feature/                 # dashboard/, calendar/, tasks/, categories/, statistics/, settings/
```

---

## Requisitos de Compilación y Comandos CLI

### Prerrequisitos
- **JDK 17** completo (`javac` disponible y `JAVA_HOME` configurado).
- **Android SDK** (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`) configurado en `ANDROID_HOME` o en `local.properties`:
  ```properties
  sdk.dir=/ruta/a/Android/Sdk
  ```
- Conectividad de red en la primera sincronización para descargar dependencias Maven (posteriormente soporta `--offline`).

### Compilación, Tests y Lint

```bash
# Compilar APK debug
./gradlew assembleDebug

# Ejecutar todas las pruebas unitarias e integración Room/WorkManager (JVM + Robolectric)
./gradlew testDebugUnitTest

# Ejecutar análisis estático Android Lint
./gradlew lintDebug

# Ejecutar pruebas instrumentadas en dispositivo/emulador conectado
./gradlew connectedDebugAndroidTest
```

### Verificación Manual de Notificaciones y Deep Links con `adb`

```bash
# 1. Probar deep link directo a detalle de tarea
adb shell am start -a android.intent.action.VIEW -d "krono://task/1" com.krono.app

# 2. Probar deep link de resumen de tareas vencidas
adb shell am start -a android.intent.action.VIEW -d "krono://tasks?filter=overdue" com.krono.app

# 3. Inspeccionar alarmas registradas por Krono
adb shell dumpsys alarm | grep -A 5 com.krono.app

# 4. Simular Doze Mode para validar puntualidad de AlarmManager
adb shell dumpsys deviceidle force-idle
# (Al finalizar, salir de Doze:)
adb shell dumpsys deviceidle unforce

# 5. Simular broadcast de reinicio (requiere permisos de shell/emulador debug)
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p com.krono.app
```

---

## Licencia

Distribuido bajo licencia **MIT**. Consulta [LICENSE](LICENSE) para más información.
