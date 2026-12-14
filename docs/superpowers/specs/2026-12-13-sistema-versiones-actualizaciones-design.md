# Sistema de versiones y aviso de actualización — especificación

> Estado: decisiones del usuario 2026-12-13 (repo público OK, popup opcional con «Más tarde», descarga en navegador, chequeo al abrir máx. 1 vez/día). Investigación previa: el popup oficial de Google (Play Core In-App Updates) solo funciona para apps distribuidas por Google Play; para APKs descargadas (GitHub) el mecanismo correcto es un manifiesto público de versiones consultado por la app.

## 1. Versionado (la base de todo)

- Hoy la APK lleva siempre `versionName 0.1` / `versionCode 1`: hay que corregirlo. Cada release sube ambos: `versionCode` entero monotónico (siguiente: **2**) y `versionName` semántico (`0.7.0` para la próxima feature tras la `v0.6`). Los cambios de versión se hacen en `app/build.gradle.kts` en el commit de release.
- **Actualizar nunca borra datos** si se cumple el contrato: misma clave de firma + `versionCode` mayor + instalar encima (`install -r` o el instalador del sistema sobre la APK descargada). La BD migra sola (Room); las imágenes del personaje en `filesDir` se conservan en la actualización in-place. Lo único que perdía datos era cambiar de clave de firma (lección de la instalación limpia en el Pixel).
- La versión instalada se ve en la app: **Perfil** (pie de la tarjeta del jugador: «dbLife v<versionName> · código <versionCode>») desde `BuildConfig`.

## 2. Manifiesto público de versiones

- El repo pasa a **público** (autorizado por el usuario el 2026-12-13; lo ejecuta el agente principal con `gh repo edit --visibility public` en la fase de publicación). El código, issues y releases quedan visibles (sin secretos en el repo, verificado por el revisor en cada cierre).
- Fichero `update-manifest.json` en la raíz del repo (rama `main`), servido por `raw.githubusercontent.com/ElDiablo45/LifeDigital/main/update-manifest.json`:
  ```json
  {
    "latestVersionCode": 2,
    "latestVersionName": "0.7.0",
    "downloadUrl": "https://github.com/ElDiablo45/LifeDigital/releases/download/v0.7/dblife-v0.7.0.apk",
    "releaseNotes": "…"
  }
  ```
- Al publicar una versión: tag `vX.Y.Z`, release con la APK adjunta y commit en `main` actualizando el manifiesto (proceso documentado en el plan; lo ejecuta el agente principal).

## 3. Chequeo al abrir (sin molestar y sin enviar datos)

- La app añade **solo** el permiso `INTERNET` (hoy retirado del manifiesto) exclusivamente para este chequeo: un GET al manifiesto, sin identificadores, cuentas ni telemetría. Todo lo demás sigue siendo 100 % local y sin servidor.
- Cuándo: al abrir la app, como máximo **1 vez cada 24 h** (timestamp persistido). Con timeout corto (≤5 s) en IO; cualquier fallo (sin red, 404, JSON raro) = silencio total y reintento mañana. Nunca bloquea el arranque.
- Persistencia del estado del chequeo en la tabla `settings` (BD **v9**): `lastUpdateCheckEpochMs` y `dismissedUpdateVersionCode` (versión que el usuario descartó con «Más tarde»). Sin migración destructiva.

## 4. Popup de actualización

- Si `manifest.latestVersionCode > BuildConfig.VERSION_CODE` y `> dismissedUpdateVersionCode`, al entrar en el shell (tras la puerta de configuración inicial) aparece un **diálogo centrado**: icono de actualización, «Nueva versión disponible», `v<latestVersionName>`, notas de la versión (del manifiesto, texto nuestro sin formato) y dos botones: **«Más tarde»** (guarda `dismissedUpdateVersionCode` y no vuelve a salir para esa versión) y **«Actualizar»** (abre `downloadUrl` en el navegador con un Intent VIEW; la descarga e instalación las hace el navegador/instalador del sistema conservando los datos). Sin botón forzoso: la app sigue usable si se descarta.
- El popup no tapa el asistente de primera ejecución (solo se evalúa con `setupCompleted=true`).

## 5. Verificación

- Tests de dominio/datos para v9 (migración 8→9 conservando settings/personaje, setters/getters del chequeo) y del comparador + throttle + descartado con un fetcher falso (sin red en tests).
- `probador-dispositivo`: instalar la build anterior (código 1), publicar/apuntar el manifiesto a una build de prueba con código 2, abrir la app → popup visible; «Más tarde» → no reaparece para esa versión tras relanzar; «Actualizar» abre el navegador en la descarga. Siempre en emulador (su Pixel no se toca salvo petición expresa).
- Matiz de publicación: la APK de las releases seguirá siendo debug firmada con la clave de este PC hasta que haya publicación formal (Play/keystore de release): cambiar de clave el día de mañana rompería las actualizaciones in-place igual que ya pasó una vez; queda anotado para la pasada de publicación.

## 6. GitHub Pages (iteración siguiente, plan aparte)

La web pública en GitHub Pages con el diseño del juego (hero, novedades por versión alimentadas del manifiesto/releases, botón de descarga) se planea en su propio spec/plan cuando el usuario diga; este sistema de versiones **no depende** de ella (el manifiesto en raw basta).
