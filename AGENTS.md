# LifeDigital — Juego de hábitos en pixel art para Android

App Android **local** (sin cuentas, sin servidor y sin conexión) que convierte los hábitos diarios del usuario en un juego pixel art de pueblo/granja. Kotlin + Jetpack Compose + Room + WorkManager + Health Connect. Orientación **vertical**. Target: Pixel 9, compatible con Android en general (minSdk 26).

Idioma de trabajo y de la app: **español** (con tildes y ñ en textos y fuente). Paquete: `com.dblife.app`, nombre visible «dbLife».

> Estado: preparación (documentación, subagentes y ramas). **No hay código de app todavía.** La Fase 1 empieza solo tras la aprobación del plan (`docs/PLAN.md`).

## Reglas del proyecto

### Git y GitHub
- Ramas: `main` solo contiene versiones funcionales probadas; el trabajo diario va en `desarrollo`.
- **Nunca** commits de código directamente en `main` (salvo el commit inicial que crea las ramas).
- Ciclo de cada cambio: `git pull` de `desarrollo` → cambio pequeño y completo → revisión del subagente `revisor` + compilar + pruebas → corregir y re-revisar si falla → commit verificable en `desarrollo` (ej.: `Verificado: completar una misión diaria suma 10 monedas una sola vez`) → `git push` a `desarrollo`.
- Solo el **agente principal** hace commits, push y pull requests. Prohibido `push --force` y reescribir historial.
- Paso a `main`: cuando una fase funciona y el usuario la ha probado en el móvil, PR de `desarrollo` → `main` con resumen y pruebas; fusión solo con visto bueno del usuario, merge normal (sin squash) y etiqueta `v0.1`, `v0.2`, …
- Nunca subir claves, keystores, `local.properties` ni secretos (ver `.gitignore`). No pedir contraseñas ni tokens por el chat: la autenticación de `gh` la hace el usuario en su terminal.

### Calidad (no negociable)
- Reloj **inyectable** (`AppClock`): toda la lógica de periodos usa la hora inyectada, nunca `System.currentTimeMillis()` directo en el dominio. Pruebas unitarias de cambio de día, semana y mes obligatorias en cada regla nueva.
- **Idempotencia**: ninguna recompensa, penalización o compra se aplica dos veces. Transacciones Room + claves únicas + `idempotencyKey` en compras (ver `docs/PLAN.md`).
- No decir que algo funciona sin haberlo comprobado (compilar + `gradlew test`). Si no se puede probar, decirlo explícitamente.
- Al terminar cada fase: pasa el `revisor`, compila, ejecuta pruebas, se explica cómo probarla en el Pixel 9 y se espera el visto bueno del usuario.

### Números del juego
- Todos los valores iniciales (recompensas 10/50/200, escudo 40, frasco 60, máximo 5 vidas, máximo 3 castigos pendientes, revivir con 3 vidas…) viven **solo en `GameConfig.kt`**, único archivo de ajuste. Las recompensas por frecuencia **no** se editan desde la app. Son **provisionales** hasta el estudio de economía (`docs/ECONOMIA.md`, antes de cerrar precios en la Fase 2): fuentes frente a sumideros de monedas, aprobado por el usuario.

### Antitrampas
- Configuración inicial libre. Después, crear/editar/borrar misiones, castigos, caprichos y la misión de resurrección solo **el lunes** (todo el día); los cambios se aplican el **martes a las 00:00**.
- Temporizador: solo completa al agotar el tiempo, aunque la pantalla se apague.
- Health Connect: pasos/ejercicio verificados con Health Connect (ignorando registros manuales); nunca marcables a mano. Pedir solo los permisos necesarios y explicar el proceso si se deniegan.

### Subagentes (`.opencode/agents/`)
Cada uno empieza sin contexto: al delegar hay que darle objetivo, archivos, reglas que le afectan y criterio de «terminado». No poner a dos agentes a editar los mismos archivos a la vez; las interfaces compartidas se definen primero (ver tabla de propiedad en `docs/PLAN.md`).

| Subagente | Ámbito | Permisos clave |
|---|---|---|
| `logica-juego` | Reglas, economía, Room, lógica de periodos, pruebas unitarias | Edita dominio/datos; sin git push/commit |
| `interfaz-pixel` | Pantallas Compose, sprites, animaciones, tema pixel | Edita UI/recursos; sin tocar dominio |
| `android-sistema` | Health Connect, temporizador, notificaciones, WorkManager | Edita capa de sistema; sin tocar dominio |
| `revisor` | Revisión de cada fase, fallos y trampas | **Solo lectura** (+ ejecutar Gradle/tests); nunca edita |
| `probador-dispositivo` | Pruebas con Robolectric en la JVM (pantallas reales, toques por semántica y capturas PNG) | **Solo lectura** sobre el proyecto; solo `gradlew test`/`assemble`; nunca edita código ni usa el móvil físico |

### Pruebas sin móvil (Robolectric en la JVM; el Pixel físico es solo revisión manual)
- Por orden del usuario (2026-12-11): el agente principal y `probador-dispositivo` prueban con **Robolectric** sobre la JVM — sin emulador (exige SVM en BIOS y el usuario no quiere activarla) y sin el Pixel físico (reservado a su revisión manual).
- Harness verificado en Fase 1: `Fase1AppSmokeTest` abre la shell real con Room, apaga la respiración infinita vía `LocalPixelBreathing` (única animación infinita; sin ella Compose no sincroniza en Robolectric), interactúa por el árbol de semántica directamente (las APIs de sincronización de compose-ui-test se cuelgan con la ventana del diálogo) y guarda capturas PNG en `app/build/test-screenshots/` (fuera de git). El agente lee esas capturas como imagen: así «ve» la app, incluidos defectos visuales (textos cortados en chips/iconos/pestaña «Mercado negro» detectados en Fase 1, a pulir en la pasada de estilo).
- Paralelo por diseño: `probador-dispositivo` ejecuta los tests Robolectric mientras `revisor` lee el código; al tester se le prohíbe editar código de producción.
- Limitación honesta: Robolectric no valida rendimiento real, gestos del sistema, notificaciones, pantalla apagada ni Health Connect del dispositivo; eso queda para la revisión manual del usuario en su Pixel (o un emulador si algún día se activa SVM).

### Estilo visual
Pixel art original de pueblo/granja acogedor (colores cálidos, madera, huertos, casitas), sin copiar personajes ni recursos de otros juegos. Sprites con escalado **sin suavizado**. Muñeco personalizable (pelo, ropa, accesorios comprables) con ánimo según vidas. El aspecto de la Fase 1 es una **base provisional** que el usuario ha encontrado demasiado tosca; se rediseñará/pulirá en una pasada de estilo dedicada más adelante (antes de dar la app por terminada), sin bloquear las fases funcionales.

### Tecnología
Versiones **estables** y fijadas en el catálogo/version catalog de Gradle cuando exista el proyecto. Nada de cuentas, servidor, red ni telemetría.
