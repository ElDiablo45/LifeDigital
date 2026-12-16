# Plan del proyecto LifeDigital

Juego Android de hábitos en pixel art: el usuario crea misiones, al cumplirlas gana monedas,
y al fallarlas recibe retos castigo; si se queda sin vidas, debe resucitar cumpliendo una misión
especial con los mercados cerrados. Todo **local**: sin cuentas, sin servidor, sin conexión.

- **Plataforma:** Android vertical, minSdk 26 / targetSdk 36 / compileSdk 36 (SDK 36.1 instalado).
- **Dispositivo de referencia:** Pixel 9.
- **Stack:** Kotlin, Jetpack Compose, Room, WorkManager, Health Connect. Versiones estables.
- **Paquete (applicationId):** `com.dblife.app` — **Nombre visible:** «dbLife» (decidido por el usuario; se fija antes de crear el proyecto de la Fase 1).

---

## 1. Diagnóstico del entorno (2026-12-11, verificado)

| Componente | Estado | Detalle |
|---|---|---|
| Android Studio | ✅ Instalado | `C:\Program Files\Android\Android Studio`, con **JBR OpenJDK 21.0.9** en `…\jbr` |
| JDK en el PATH | ❌ Solo Java 8 | `java` del PATH es 1.8.0_491 **sin `javac`**; `JAVA_HOME` vacío. No sirve para Gradle actual |
| Android SDK | ⚠️ Instalado pero no expuesto | En `%LOCALAPPDATA%\Android\Sdk`: plataformas `android-36.1`, build-tools `36.0.0`/`36.1.0`, `platform-tools\adb.exe` ✅. Faltan `cmdline-tools`; `ANDROID_HOME` vacío y `adb`/`sdkmanager` **no están en el PATH** |
| Gradle / Kotlin (CLI) | ❌ No en PATH | No hacen falta: se usará el **Gradle Wrapper** (`gradlew.bat`) del proyecto |
| git | ✅ | 2.55.0.windows.3 |
| GitHub CLI (`gh`) | ❌ Sesión inválida | 2.96.0 instalado, pero el token en keyring de `ElDiablo45` **no es válido** |
| Repositorio | ⚠️ Remoto existe, vacío | `origin` = `https://github.com/ElDiablo45/LifeDigital`, sin commits; sin verificar si es privado (auth inválida) |
| Pixel 9 por adb | ❌ No conectado | `adb devices` vacío (ni cable ni depuración todavía) |

### Cómo instalar/completar lo que falta (lo hace el usuario en su terminal)

1. **JDK 21 para Gradle** — la opción simple es usar el JBR que ya trae Android Studio (no instalar nada más):
   ```powershell
   # Solo para esta sesión de PowerShell:
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
   ```
   Permanente (opcional): la misma pareja en «Variables de entorno» de Windows. Alternativa: instalar Temurin JDK 21 (`winget install EclipseAdoptium.Temurin.21.JDK`). **No** reutilizar el Java 8 del PATH.
2. **Variables del SDK** (permanente, en «Variables de entorno»):
   - `ANDROID_HOME` = `C:\Users\mdavi\AppData\Local\Android\Sdk`
   - Añadir al PATH: `%ANDROID_HOME%\platform-tools` (para `adb`).
   - `cmdline-tools` (para `sdkmanager`) se instala desde Android Studio → SDK Manager → *Android SDK Command-line Tools*, o se omite: el build no lo necesita si se usa el SDK ya instalado + Wrapper.
3. **Reautenticar GitHub** (el usuario, en su terminal; **nunca** contraseñas/tokens en el chat):
   ```powershell
   gh auth refresh -h github.com
   gh auth status        # debe salir OK para ElDiablo45
   ```
   Después, el agente principal comprueba si el repo es privado (`gh repo view --json visibility`) y, si es público, lo pasa a privado con `gh repo edit --visibility private`.
4. **Pixel 9** (para probar cada fase): Ajustes → Sistema → Opciones para desarrolladores → Depuración USB; conectar por cable, autorizar el PC y verificar con `adb devices`. El depurado inalámbrico también sirve.

Con `JAVA_HOME` apuntando al JBR y `ANDROID_HOME` definido, el proyecto compilará con el Gradle Wrapper sin instalar Gradle ni Kotlin en el sistema.

---

## 2. Arquitectura

Un solo módulo Gradle `:app` (suficiente y simple para una app local), organizado por capas con
dependencias en un solo sentido: UI → Dominio → Datos/Sistema. Inyección de dependencias **manual**
contenedor `AppContainer` (sin Hilt en la Fase 1: menos magia, test más fácil).

```
app/src/main/java/<paquete>/
├── MainActivity.kt            # única Activity, host de Compose
├── LifeDigitalApp.kt          # Application: contenedor, workers al arrancar
├── core/
│   ├── GameConfig.kt          # ★ ÚNICO archivo con los números del juego
│   └── AppClock.kt            # reloj inyectable (interface Clock + impl. sistema)
├── data/                      # Room: entidades, DAOs, repositorios  [logica-juego]
│   ├── db/AppDatabase.kt, Converters.kt
│   ├── entity/…               # MissionDef, Completion, PlayerState, …
│   ├── dao/…
│   └── repository/…           # interfaces públicas = contrato con UI/Sistema
├── domain/                    # reglas puras, sin Android  [logica-juego]
│   ├── Periods.kt             # día/semana/mes, periodKey, cortes 00:00 / domingo
│   ├── Streaks.kt, Levels.kt  # racha y curva de XP/nivel
│   ├── MissionService.kt      # completar, recompensas idempotentes, edición lunes→martes
│   ├── PunishmentService.kt   # generar castigos, vencimientos, perder vidas
│   ├── MarketService.kt       # compras, inventario, escudo/frasco
│   └── BlackMarketService.kt  # oferta diaria determinista, límites, vales
├── system/                    # Health Connect, temporizador, workers, avisos [android-sistema]
│   ├── health/HealthConnectGateway.kt
│   ├── timer/TimerService.kt  # foreground service: completa aunque se apague la pantalla
│   └── work/DailyCloseWorker.kt, ReminderWorker.kt, …
└── ui/                        # Compose, tema pixel, sprites, animaciones [interfaz-pixel]
    ├── theme/  sprites/  components/
    └── screens/HomeScreen.kt, MarketScreen.kt, BlackMarketScreen.kt,
        SettingsScreen.kt, CalendarScreen.kt, StatsScreen.kt
```

**Interfaces compartidas (se definen ANTES de repartir trabajo):** `Clock`, `GameConfig`,
modelos de dominio (`Mission`, `Player`, `PendingPunishment`, `ShopItem`, `BlackMarketOffer`, …)
y las interfaces de repositorio (`MissionRepository`, `PlayerRepository`, `EconomyRepository`, …).
Los subagentes programan contra estas interfaces; si una interfaz debe cambiar, la cambia el agente
principal y avisa, para que nadie edite el mismo archivo a la vez.

### Reparto de propiedad de archivos

| Zona | Dueño | No toca |
|---|---|---|
| `core/`, `data/`, `domain/`, tests de dominio | `logica-juego` | `ui/`, `system/` |
| `ui/`, `res/drawable`, fuente pixel, tema | `interfaz-pixel` | `domain/`, `data/` |
| `system/`, `AndroidManifest.xml` (permisos/servicios) | `android-sistema` | `domain/`, `ui/` |
| Revisión (solo lectura) | `revisor` | nada: no edita |

El agente principal integra, resuelve conflictos de interfaz y es el único que commitea/pushea.

---

## 3. Modelo de datos (Room)

Todas las tablas llevan `createdAt`/`updatedAt` de la hora inyectada. Las claves únicas son la
barrera anti-doble-aplicación junto a las transacciones.

| Entidad | Campos clave | Unicidad / notas |
|---|---|---|
| `PlayerState` (singleton id=1) | coins, xp, level, lives (0..5), streakDays, bestStreak, alive, setupCompleted | Una sola fila; cambios en transacción |
| `MissionDef` | name, iconKey, frequency (DAILY/WEEKLY/MONTHLY), targetQty, verifyType (MANUAL/TIMER/HEALTH), healthKind (STEPS/EXERCISE), timerMinutes, punishmentId? | Definición creada por el usuario; icono de catálogo cerrado |
| `MissionCompletion` | missionId, periodKey, progressQty, completedAt, rewarded | **UNIQUE(missionId, periodKey)** ⇒ recompensa una sola vez por periodo |
| `PeriodSettlement` | periodKey, type, settledAt | **UNIQUE(periodKey)**: al volver tras días fuera, cada periodo perdido se liquida **una sola vez** |
| `PunishmentDef` | name (ej. «Caminar 1 km») | Lista del usuario, reutilizable |
| `PendingPunishment` | missionId, punishmentId, generatedAt, deadlineAt, status (PENDING/DONE/ANNULLED/EXPIRED), resolvedAt | UNIQUE parcial lógica vía servicio: máximo 3 PENDING (ver §4) |
| `ShopItemDef` (catálogo en código) | key (SHIELD/LIFE_FLASK/rope/clothing…), priceCoins, kind | Precios desde `GameConfig`/catálogo; ropa además desbloqueable por nivel |
| `InventoryItem` | itemKey, qty, equipped (ropa/accesorios) | Equipado = ítem de cosmética activo en el sprite |
| `PurchaseLog` | itemKey, pricePaid, idempotencyKey, purchasedAt | **UNIQUE(idempotencyKey)** ⇒ ninguna compra se duplica |
| `BlackItemDef` | name, iconKey, priceCoins, limitType (WEEKLY/MONTHLY), limitQty=1 | Configurable; límite propio por capricho |
| `BlackOffer` | dateKey, blackItemId, priceCoins | **UNIQUE(dateKey)**: una oferta al día, determinista (ver §4) |
| `BlackCoupon` | purchaseId, blackItemId, enjoyedAt? | Vale hasta marcarlo disfrutado; no caduca |
| `Reminder` | missionId?, timeOfDay, enabled | Avisos configurables por hora y misión |
| `ResurrectionDef` (singleton) | name, iconKey, verifyType, targetQty, timerMinutes, healthKind | Misión configurable por el usuario |
| `EditDraft` | payload JSON, createdMonday, appliesAt (martes 00:00) | Cambios hechos el lunes en borrador; se aplican el martes |
| `PlayerCosmetic` | slot (HAIR/CLOTHES/ACCESSORY), variantKey | Personalización del muñeco (sobre `InventoryItem`) |
| `TimerSession` | missionId, endsAtEpochMs, status | Persiste el fin: sobrevive a apagar la pantalla/reiniciar |

**Claves de periodo (`periodKey`):** diaria `2026-12-11`, semanal `2026-W50` (lunes a domingo,
la semana acaba el domingo), mensual `2026-12`. El día cierra a las **00:00** hora local.
Con `Clock` inyectado, todo esto se testea sin tocar la hora real del móvil.

---

## 4. Reglas del juego (valores iniciales en `GameConfig.kt`)

### Misiones y recompensas
- El usuario crea misiones: nombre, icono, frecuencia, cantidad objetivo y verificación
  (manual / temporizador / Health Connect).
- Recompensa única por periodo: diaria **10**, semanal **50**, mensual **200** monedas
  (multiplicada por el bonus de racha). Al completarla se muestra como hecha y no paga dos veces.
- Semanales/mensuales: la cantidad objetivo se alcanza acumulando progreso en el periodo
  (manuales suman con el botón +; temporizador/Health al cumplir).

### Niveles y racha
- Cada misión completada da XP (**propuesta inicial** en `GameConfig`: diaria 10 XP, semanal 30,
  mensual 100; curva de nivel `xpForLevel(n) = 100 * n^1.5` redondeada; niveles desbloquean ropa).
  *— a aprobar por el usuario; se ajusta en un solo sitio.*
- Racha = días consecutivos con todas las diarias completadas. Bonus de monedas:
  `min(50 %, floor(streakDays / 7) * 10 %)`, aplicado a toda recompensa.

### Fallos, castigos y vidas
- Máx. **5 vidas**. Al cerrar un periodo con una misión incumplida se genera **un** reto castigo
  elegido de la lista del usuario (se asigna una lista por misión; si no tiene, de la lista general).
- El castigo se puede cumplir hasta el final del plazo según el tipo de misión que lo generó
  (**decidido**): diaria → final del día siguiente al cierre; semanal → final del domingo
  siguiente al cierre; mensual → 7 días naturales tras el cierre (23:59 del séptimo día).
  Si vence sin cumplir: **−1 vida** y el castigo se marca expirado.
- Un castigo pendiente se puede anular con un objeto (escudo o frasco).
- **Máximo 3 castigos pendientes (decidido).** Si ya hay 3 pendientes y se produce un nuevo fallo,
  **no se crea un cuarto**: el fallo se registra en el historial como «sin castigo (límite
  alcanzado)» y se liquida sin generar un nuevo reto. Al cumplirse/anularse/expirar uno, se libera
  el hueco para fallos futuros.
- Si el usuario no abre la app varios días, al volver se liquidan los periodos perdidos
  (días, semanas, meses) **una sola vez cada uno** (`PeriodSettlement`).
- **Sin vidas (0):** aparece la misión de resurrección configurable; **Mercado y Mercado negro
  quedan cerrados** hasta cumplirla. Al cumplirla: revive con **3 vidas**.

### Mercado e inventario
- **Escudo (40):** anula un castigo pendiente (se consume al usarlo).
- **Frasco de vida (60):** recupera 1 vida (máx. 5) **o** anula un castigo (elección al usarlo).
- Ropa y accesorios comprables con monedas (algunos además exigen nivel) para personalizar el muñeco.
- Tendero pixel art que atiende la tienda; la compra reproduce la animación de compra.

> **Decisión del usuario (2026-12-15):** «la tienda no quiero que aparezca nada, solo los objetos que crees tú» y «Quitarla también» (por la sección «Ropa y estilo»). La **Tienda del pueblo solo lista objetos propios** creados en Configuración; los objetos de serie y los cosméticos ya no se ofrecen en la tienda (el dominio los conserva y lo ya comprado se usa/equipa desde la pestaña Inventario). Esta decisión **sustituye a PLAN/spec en este punto** (lo descrito arriba sobre escudo/frasco/ropa comprables en la tienda y la spec de objetos personalizados).
>
> **Firma de releases (decidido 2026-12-16):** cada release de GitHub Actions se firmaba con una clave debug nueva (certificados distintos por versión), así que Android rechazaba la instalación in-place de una actualización sobre otra firma. El usuario aprobó **adoptar como única clave estable la de depuración de este PC** (SHA-256 `315F3705…`, la que ya lleva su móvil: cero pérdida de datos). Vive fuera de git en `%USERPROFILE%\.android\debug.keystore` (copia de seguridad en `%USERPROFILE%\.android\dbLife-clave-estable\debug.keystore`, a resguardar también fuera del PC) y como secreto `DBLIFE_DEBUG_KEYSTORE_B64` en GitHub; el workflow la restaura antes de compilar y **falla si el secreto falta** en vez de publicar con otra firma. Los builds locales ya la usan por defecto. Si se perdiera esa clave, tocaría desinstalar una vez e instalar desde cero. Ojo: es una clave de depuración (contraseñas estándar públicas), así que **la barrera de seguridad es custodiar el fichero** (PC + copia de seguridad), no su contraseña; y quien hubiera instalado releases históricas con claves efímeras necesitará esa única desinstalación al pasar a la estable (al móvil del usuario no le aplica: ya trae esta firma).

### Economía (estudio previo, más adelante)
- Los valores de esta sección (recompensas 10/50/200, escudo 40, frasco 60, precios de ropa y del
  mercado negro) son **provisionales** mientras no se haga el estudio de economía.
- Antes de cerrar los precios de la Fase 2 se entregará un estudio (`docs/ECONOMIA.md`) que mida
  fuentes de monedas (misiones por periodo y bonus de racha) frente a sumideros (escudo, frasco,
  ropa/accesorios, caprichos), estime lo que se puede ganar por día/semana con un uso normal y
  proponga ajustes para que nada se farmee sin límite ni quede inalcanzable. El usuario aprueba
  esos ajustes; después solo se tocan en `GameConfig.kt`.
- Las recompensas por frecuencia no se editan desde la app: cualquier cambio de números es de
  código/configuración, nunca un ajuste dentro de la partida.

### Mercado negro (capricho del día)
- Caprichos configurables (nombre, icono, precio, límite: 1/semana o 1/mes; 1 por defecto).
- **Un** capricho al azar **por día**, determinista por fecha: mismo resultado todo el día aunque se
  cierre la app (semilla = `dateKey` + catálogo disponible). Sin botón de re-tirar.
- Los caprichos que alcanzaron su límite en el periodo no salen en el sorteo.
- Si no se compra, al día siguiente sale otro. Lo comprado queda como **vale** hasta marcarlo disfrutado.

### Antitrampas y edición (lunes)
- Tras la configuración inicial, crear/editar/borrar misiones, castigos, caprichos y la misión de
  resurrección **solo el lunes** (todo el día, hora local; **decidido**); lo guardado se aplica el
  **martes a las 00:00** (`EditDraft`). El resto de la semana esos controles aparecen bloqueados con explicación.
- **Temporizador:** servicio en primer plano con fin persistido; la misión manual por tiempo
  solo se completa cuando `now >= endsAt`, aunque la pantalla esté apagada (la notificación avisa
  al terminar). Cambiar la hora del sistema no adelanta: se guarda también el tiempo restante
  monótono de referencia y se detecta el salto (ver riesgo en §8).
- **Health Connect:** solo lectura de pasos/ejercicio agregado del día/semana/mes. Se ignoran los
  registros introducidos a mano (cuando la API expone `recordingMethod`/origen). Esas misiones
  **no** se pueden marcar manualmente: si falta el permiso, la misión muestra «sin permiso» con un
  botón que explica y lleva a concederlo. Permisos mínimos: `health.READ_STEPS` (y `READ_EXERCISE`
  solo si hay misión de ejercicio). En Android < 14 requiere instalar Health Connect.
- Las recompensas por frecuencia no son editables desde la app.

### Recordatorios y avisos
- Recordatorios por misión y hora (configurables, conmutable cada uno).
- Aviso de castigos a punto de vencer (cuando falte < 24 h para su `deadlineAt`).
- Moto: WorkManager para tareas periódicas + AlarmManager para la hora exacta del recordatorio;
  permiso de notificaciones (Android 13+) pedido solo la primera vez que se activa un aviso.

---

## 5. Pantallas (barra inferior) y visual pixel art

Barra inferior con 3 destinos: **Inicio**, **Mercado**, **Mercado negro**. Configuración,
Calendario y Estadísticas accesibles desde Inicio (engranaje / iconos superiores).

1. **Inicio:** muñeco en la parte superior sobre fondo de pueblo/granja (casitas, huertos, madera),
   vidas (corazones), monedas, nivel y racha, misiones del periodo agrupadas (diarias/semanales/
   mensuales) con completadas/apagadas, castigos pendientes con cuenta atrás y la misión de
   resurrección si `lives == 0` (mercados bloqueados visibles).
2. **Mercado:** tendero pixel y su puesto; objetos (escudo, frasco), ropa y accesorios,
   e **inventario** debajo con equipar/usar. Sin vidas: puesto cerrado con cartel.
3. **Mercado negro:** tendero oscuro/caprichoso, capricho del día (precio, «hoy» sin re-tiro),
   vales comprados pendientes de disfrutar. Sin vidas: cerrado.

**Además:** Configuración (misiones/castigos/caprichos/resurrección con el bloqueo de lunes→martes,
recordatorios, permisos Health), Calendario (días cumplidos por misión/todo) y Estadísticas
(por misión: completadas, rachas, % de cumplimiento).

**Muñeco:** sprite por capas (cuerpo, pelo, ropa, accesorio) dibujado con píxeles cuadrados sin
suavizado (`filterQuality = None`, `imageRendering`-equivalente en Compose). Ánimo según vidas:
p. ej. ≥4 sano, 2-3 preocupado, 1 muy débil, 0 caído.
**Animaciones:** respirar (idle), celebrar (al completar), recibir daño (al perder vida),
caer (0 vidas), resucitar, monedas volando hacia el contador (al cobrar) y compra en la tienda.
Todo el arte es **original**, creado por código/assets propios; nada copiado de otros juegos.

**Fuente pixel legible con tildes y ñ:** requisito explícito — se verificará que el archivo de
fuente elegido incluya `á é í ó ú ü ñ ¡ ¿` antes de la Fase 1 (candidatas con soporte latin-ext:
*Pixelify Sans* para texto y *Silkscreen/Press Start 2P* para titulares solo si traen esos glifos;
si una no los trae, no se usa). Tamaños grandes: la fuente pixel no baja de ~14sp en letra pequeña.

---

## 6. Fases (cada una: `revisor` → compilar → pruebas → cómo probarla en el Pixel 9 → visto bueno)

1. **Versión jugable:** configurar misiones (manuales), completarlas, monedas y guardado (Room),
   ya con estilo pixel (Inicio + base visual + muñeco básico). Criterio: crear una diaria,
   completarla suma 10 una sola vez, cerrar y reabrir conserva el estado.
2. **Vidas, castigos, resurrección, mercado e inventario:** liquidación de periodos, castigos con
   vencimiento, −1 vida, escudo/frasco, mercados cerrados sin vidas, resurrección a 3 vidas,
   edición de lunes (aplica el martes). Precios cerrados tras el estudio de economía (§4).
3. **Mercado negro y bloqueos semanales/mensuales:** oferta diaria determinista, límites por
   capricho, vales, recompensas semanales 50 / mensuales 200.
4. **Temporizador, Health Connect y recordatorios:** servicio de temporizador resistente a apagar
   pantalla, lectura Health Connect (pasos/ejercicio, ignorando manual), recordatorios y aviso
   de castigos por vencer. Requiere el Pixel 9 con Health Connect para la prueba real.
5. **Niveles, rachas, personalización, estadísticas y pulido:** XP/niveles con desbloqueos,
   bonus de racha hasta +50 %, ropa/accesorios equipables, calendario, estadísticas por misión
   y pulido de animaciones (respirar, celebrar, daño, caer, resucitar, monedas, compra).

En cada fase el agente principal hace commit verificado en `desarrollo` y `push` (cuando `gh` esté
reautenticado). Al terminar una fase **y** tras tu OK en el móvil: PR `desarrollo` → `main`,
merge normal con tu visto bueno y etiqueta `v0.1`, `v0.2`, …

---

## 7. Calidad y pruebas

- `Clock` inyectado en todo el dominio; tests unitarios con relojes falsos para cambios de día
  (23:59 → 00:00), de semana (domingo → lunes) y de mes, incluido «varios días sin abrir la app».
- Tests de idempotencia: completar dos veces no duplica monedas; comprar dos veces con la misma
  `idempotencyKey` no duplica ítems; liquidar un periodo dos veces no resta vidas dos veces.
- Tests del mercado negro: misma fecha ⇒ misma oferta; capricho al límite no sale; sin re-tiro.
- Comandos por fase (PowerShell, con el JBR de JAVA_HOME):
  ```powershell
  .\gradlew.bat testDebugUnitTest
  .\gradlew.bat assembleDebug
  .\gradlew.bat installDebug   # con el Pixel 9 conectado por adb
  ```

---

## 8. Riesgos y decisiones a aprobar

1. **Estudio de economía (§4 «Economía»):** pendiente a propósito. Antes de cerrar precios de la
   Fase 2 se entrega `docs/ECONOMIA.md` con el equilibrio fuentes/sumideros y se aprueba;
   hasta entonces todos los precios son provisionales en `GameConfig.kt`.
2. **Curva de XP/niveles** y XP por frecuencia (§4): propuesta inicial, ajustable en `GameConfig.kt`.
3. **Decidido — castigos:** con 3 pendientes no se crea un 4.º (se registra el fallo sin reto);
   plazos por tipo: diaria +1 día, semanal hasta el domingo siguiente, mensual +7 días.
4. **Decidido — edición:** lunes todo el día, cambios aplicados el martes a las 00:00.
6. **Temporizador vs. cambio de hora del reloj del móvil:** se mitiga guardando deadline en tiempo
   monótono + de pared y exigiendo ambos; aun así, un usuario con root siempre puede hacer trampas:
   el objetivo es que la app normal no tenga atajos.
7. **GitHub:** usar el repo existente `ElDiablo45/LifeDigital`; pendiente tu `gh auth refresh` y
   confirmar que quede **privado** antes del primer push.

## 9. Git: preparación realizada

- `.gitignore` Android creado (sin `local.properties`, keystores, `.gradle/`, `build/`, claves).
- Commit inicial en `main` solo con documentación/preparación y creación de la rama `desarrollo`.
- Push a `desarrollo` **pendiente** de tu reautenticación de `gh` (no se puede pushear con el token inválido).
