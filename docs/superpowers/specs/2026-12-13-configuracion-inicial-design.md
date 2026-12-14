# Configuración inicial guiada (primera ejecución) — especificación

> Estado: decisiones del usuario 2026-12-13 (asistente por pasos, nombre en Inicio+Perfil, plantillas marcables, mínimo obligatorio). Complementa la UI profesional vigente.

## 1. Cuándo se muestra y cómo se sale

- Al abrir la app, si `player.setupCompleted == false`, el shell muestra el **asistente de configuración inicial a pantalla completa** (sin barra inferior ni pestañas). No hay botón de saltar todo: para terminar hay que cumplir el mínimo de cada paso (§3). Cerrar la app a mitad retoma el asistente al volver (lo ya guardado persiste: nombre, misiones, castigos y caprichos se guardan al momento de crearlos, en modo inicial libre).
- El botón Atrás retrocede de paso; en el primer paso deja salir de la app (comportamiento estándar). Al terminar (`finishInitialSetup` existente), se entra a Inicio y desde ahí rige la regla del lunes para editar.

## 2. Pasos

1. **Bienvenida**: «Bienvenido a dbLife» + tres líneas con iconos de línea (tus hábitos se convierten en misiones; gana monedas y vida; completa tu día para mantener la racha). Botón «Empezar».
2. **Tu nombre**: campo «¿Cómo quieres que te llamemos?» (obligatorio para continuar: se recorta, vacío no avanza; máximo 24 caracteres visibles). Se guarda con `setPlayerDisplayName` al continuar. Se muestra como saludo «Hola, <nombre>» en la cabecera de Inicio (oculto si el nombre está vacío en partidas anteriores a esta actualización) y como título de la tarjeta de Perfil.
3. **Notificaciones**: explicación corta (recordatorios de misiones, temporizador terminado, avisos de castigos por vencer) y botón «Activar notificaciones» que pide el permiso del sistema (Android 13+; en versiones anteriores no hace falta). Continuar siempre es posible, con texto honesto si se deniega («Puedes activarlas luego en los ajustes del sistema»). Toggle opcional «Recordatorio diario» con hora (por defecto 09:00, general): si está activo al continuar, se crea ese recordatorio en el repo.
4. **Misiones** (mínimo 1 para continuar): plantillas marcables con un toque (se crean al marcar, se borran al desmarcar solo si aún no tienen completados — en el asistente nunca los tienen):
   - «Leer 20 minutos» (diaria, objetivo 1, manual, icono hoja)
   - «Beber 2 vasos de agua» (diaria, objetivo 2, manual, icono agua)
   - «Caminar 8.000 pasos» (diaria, objetivo 8000, Health Connect pasos, icono paseo)
   - «Meditar 10 minutos» (diaria, temporizador 10 min, icono sol/luna según catálogo)
   - «Entrenar 30 minutos» (semanal, objetivo 1, manual, icono estrella)
   Y «Añadir mi misión» con el mismo formulario/diálogo de creación actual (nombre, icono, frecuencia, objetivo, tipo manual/temporizador/salud). El botón Continuar solo se habilita con ≥1 misión creada.
5. **Castigos** (mínimo 1): sugerencias marcables («Sin videojuegos hoy», «10 minutos sin móvil», «Ordenar la habitación», «Ducha fría») + campo «Añadir mi castigo» (nombre). Continuar con ≥1.
6. **Caprichos** (mínimo 1): sugerencias marcables («Ver una serie», «Videojuegos 1 hora», «Comer fuera», «Mi postre favorito», precio 50 semanal por defecto al marcar) + formulario propio (nombre, precio en monedas, límite semanal/mensual). Continuar con ≥1.
7. **Resumen**: líneas con el nombre elegido, nº de misiones/castigos/caprichos creados y estado de notificaciones (activadas / sin activar). Botón «Empezar» → `finishInitialSetup()` → Inicio con saludo.

La misión de resurrección no aparece en el asistente (conserva su configuración actual en Configuración, con el valor por defecto existente).

## 3. Datos (Task lógica)

- Nuevo campo `displayName` en `Player` + columna `displayName TEXT NOT NULL DEFAULT ''` en `player_state` (BD **v8**, migración 7→8, cadena completa registrada). `GameRepository.setPlayerDisplayName(name: String)` valida no vacío tras trim e IllegalArgumentException si vacío (patrón de la casa), y sigue la convención de liquidación de mutaciones del repo (documentar la decisión en KDoc).
- Las plantillas de misiones/castigos/caprichos se crean con los métodos de creación existentes (modo inicial libre ya garantiza aplicación inmediata mientras `setupCompleted == false`).

## 4. Accesibilidad y verificación

- Cada paso con título visible, indicador de progreso («Paso 2 de 6» o barra fina), botones ≥48dp, campo de nombre con etiqueta «Tu nombre», errores junto al campo, foco ordenado por orden visual, y textos de los humos existentes intactos.
- Tests: migración 7→8 y `setPlayerDisplayName` (repo), humo nuevo de onboarding (BD fresca: no se puede terminar sin mínimo; flujo completo mínimo llega a Inicio con saludo; nombre guardado visible en Perfil), y regresión del camino de vuelta (partida ya configurada no ve el asistente).
- `probador-dispositivo`: instalación limpia en emulador (desinstalar antes) recorriendo el asistente entero con foto de permisos denegados/concedidos según lo que ofrezca el emulador, y actualización sobre la BD v7 existente sin asistente.

## 5. Fuera de alcance

- Editar el nombre después desde Configuración (puede añadirse luego en Perfil si se quiere; no bloquea esta iteración), cuentas/sincronización, y cualquier cambio de reglas.
