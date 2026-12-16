# Objetos personalizados de tienda — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Que el usuario cree en Configuración sus propios objetos de tienda (nombre, descripción, precio, rareza, icono, límite semanal/mensual y efecto del catálogo cerrado) y los use en la Tienda/Inventario igual que los de serie.

**Architecture:** `ShopItem` de dominio gana `rarity` y `effectType`; tabla `shop_item_defs` (BD v10) para los propios con soft delete; compra e inventario resuelven serie+propios por clave y los usos consumen por **efecto** (no por clave fija), conservando el comportamiento de los 9 de serie. La liquidación trata el día protegido como descanso y el núcleo de recompensas aplica el doble de monedas.

**Spec:** `docs/superpowers/specs/2026-12-13-objetos-personalizados-design.md`.

## Global Constraints

- Catálogo de efectos cerrado (13 tipos del spec §2); iconos solo de la lista permitida de la UI; rareza solo de las 5 etiquetas aprobadas. Validación en repo (IllegalArgumentException con mensaje en español) además de la de UI.
- Crear/editar/borrar propios tras el setup sigue lunes→martes vía el mecanismo de cambios pendientes existente (mismo patrón que misiones/castigos/caprichos); en configuración inicial, inmediato.
- Borrar = soft delete: fuera de la Tienda, usable desde el Inventario hasta agotar stock. Los de serie no se pueden editar ni borrar.
- Sin red ni permisos nuevos. El agente principal commitea/pushea.

---

### Task 1: Dominio/datos de objetos propios y efectos (logica-juego)

**Files:**
- Modify: `domain/Models.kt` (`ShopRarity`, `ShopEffectType`, `ShopItem.rarity/effectType`, catálogo de serie con valores), `domain/GameRepository.kt`, `data/entity/*`, `data/db/AppDatabase.kt` (v10 + `MIGRATION_9_10`), `data/AppContainer.kt`, `data/repository/RoomGameRepository.kt` (+ mappers/DAOs nuevos)
- Test: suite del Mercado ampliada (archivo nuevo `RoomGameRepositoryObjetosPropiosTest.kt` o ampliación homóloga) + registro de `MIGRATION_9_10` en tests de migración antiguos si compilarlo lo exige.

**Interfaces (exactas):**
- `enum ShopRarity { BASICO, COMUN, RARA, EPICA, LEGENDARIA }` y `enum ShopEffectType { REROLL_PUNISHMENT, EXTEND_DEADLINE_24H, DOUBLE_XP_TODAY, HALVE_PUNISHMENT, PLANT_SEED, ANNUL_PUNISHMENT, PROTECT_STREAK, LIFE_OR_ANNUL, REST_TOMORROW, DOUBLE_COINS_TODAY, PROTECTED_DAY, COMPLETE_TODAY_NO_REWARD, SACRIFICE_LIFE }` (en dominio; la UI mapea a colores/etiquetas como hoy).
- `ShopItem` gana `rarity: ShopRarity` y `effectType: ShopEffectType`; los 9 de serie llevan los del spec §2/§3.
- `data class CustomShopItemDraft(title, description, priceCoins, limitType: BlackLimitType?, hmm—decide: limitType WEEKLY/MONTHLY + limitCount, rarity, iconKey, effectType)` — el implementador define el DTO final siguiendo el patrón de `Mission`/`BlackItemDef` y lo documenta en el informe (la UI lo consume tal cual).
- `GameRepository`: además de lo existente,
  - `val shopItems: Flow<List<ShopItem>>` (serie en orden de catálogo + propios visibles por creación) — si el repo ya expone el catálogo como Flow, evoluciona ese; si es estático síncrono, añade el Flow sin romper la firma actual salvo que se migre a especificada en el informe.
  - `suspend fun createCustomShopItem(draft): String` (devuelve la key), `suspend fun updateCustomShopItem(key, draft)`, `suspend fun deleteCustomShopItem(key)` — con scheduling lunes→martes tras setup vía el mecanismo existente y validaciones (nombre no vacío, precio ≥1, límite en rango 1..5 semanal / 1..3 mensual, icono/rareza/efecto de catálogos cerrados, solo propios editables/borrables).
  - `buyItem` resuelve serie o propio por clave (propio borrado → false), límite por clave (semanal existente + mensual nuevo contado desde purchase_logs), idempotencia intacta.
  - Usos por efecto: los métodos actuales por clave de serie siguen funcionando (consumen primero la unidad de serie de ese efecto si existe, si no un propio con el mismo efecto); nuevos: `suspend fun activateItem(itemKey: String): Boolean` para efectos instantáneos sin objetivo (café, doble monedas, semilla, paraguas, acampada, protegido, día completado) resolviendo por el `effectType` del objeto comprado, y `suspend fun sacrificeCompleteMission(itemKey: String, missionId: Long): Boolean` + anulación por sacrificio dentro del gesto de castigo (método dedicado o parámetro: decide y documenta). El sacrificio exige vidas ≥1, consume 1 unidad y resta 1 vida en la misma transacción; completar por sacrificio cobra la recompensa normal una sola vez (vía el núcleo de completado existente) y anular no paga nada.
  - `PlayerEffects` gana `coinsBoostUntilEpochMs: Long?` y `protectedEpochDay: Long?`; la liquidación trata el día protegido como descanso (sin castigo ni pérdida, racha conservada) y el núcleo de recompensas multiplica monedas ×2 con boost activo (tras bonus de racha, antes de registrar `rewarded`).
  - `COMPLETE_TODAY_NO_REWARD`: al activarse marca las misiones diarias del periodo actual como completadas con progreso a objetivo y `rewarded=false` (sin monedas/XP ahora ni al liquidar).
  - Tabla `shop_item_defs` (key PK `custom_<uuid>`, title, description, priceCoins, limitType, limitCount, rarity, iconKey, effectType, deleted, createdAtEpochMs) en BD v10 junto a las dos columnas de `player_effects`.

- [ ] **Step 1: Tests (rojo)** de dominio/datos: defaults del catálogo llevan rareza/efecto correctos por clave; CRUD propio (crear en inicial aplica ya; tras setupCompleted en martes aplica — patrón lunes→martes existente); validaciones; compra de propio con límite semanal y mensual; borrado con stock sigue usable y sin stock desaparece del inventario; consumo por efecto (propio tipo escudo anula consumiendo el propio quedando el de serie intacto si no hay de serie… orden serie→propio); efectos nuevos (doble monedas no toca XP y caduca al cambiar de día; protegido suprime castigo y conserva racha; día completado sin recompensa y sin doble cobro al liquidar; sacrificio completa cualquier tipo cobrando una vez y anula, con −1 vida y sin revivir a 0); regresión de los 9 de serie (MercadoTest actual en verde sin cambiar aserciones salvo las que el nuevo modelo de datos obligue a tocar, justificándolas).
- [ ] **Step 2:** Implementa modelo/migración/repo siguiendo los patrones de `black_item_defs`, `CosmeticState` y el mecanismo de cambios pendientes existente.
- [x] **Step 3:** Suite completa verde (200 tests). Informe (sin commit). **Hecha (datos)**: BD v10 (`shop_item_defs` + efectos con soft delete), CRUD programado lunes→martes, compra semanal/mensual, consumo por efecto serie→propio y los 4 efectos nuevos con 20 tests nuevos; firmas entregadas en el informe de la Task 1 para la Task 2.

### Task 2: Editor de objetos y uso en Tienda/Inventario (interfaz-pixel)

**Files:**
- Modify: `ui/screens/ConfigScreen.kt` (sección «Objetos de la tienda»), `ui/screens/MarketScreen.kt` (catálogo mixto, detalle, inventario por efecto), `ui/screens/HomeScreen.kt` (botones de uso por efecto en castigos/misiones), iconos Lucide nuevos si la galería los exige (gem, sparkles, star ya existe, sword, key, gift… crear solo los de la lista permitida final)
- Test: humo nuevo de objeto propio (crear en inicial→ver en Tienda→comprar→usar efecto instantáneo) en el archivo que encaje.

**Interfaces:**
- Consume: firmas de Task 1 (`shopItems`, CRUD de propios, `activateItem`, sacrificio) tal cual las entregue el informe de datos — **no las redefines**.
- Produce: editor completo (crear/editar/borrar propios con validación honesta y mensajes del repo tal cual), galería de iconos permitidos, selector de rareza (5 chips con su color) y de efecto (13 opciones con nombre+descripción corta), y el uso en Tienda/Inventario/Home por efecto (instantáneos con «Activar», dirigidos desde la tarjeta del castigo/misión como hoy, sacrificio con confirmación visible del coste −1 vida).

- [ ] **Step 1:** Sección en Configuración: lista de propios (los de serie sin acciones de edición, marcados si se quiere), botón «Crear objeto», editor con todos los campos y errores junto al campo; mensajes de programación (lunes→martes) desde el resultado del repo.
- [ ] **Step 2:** Tienda: fusiona serie+propios en la lista por rarezas (los propios tras los de serie), detalle con límite real («2/semana» o «1/mes») y Comprar existente; Inventario con acciones según `effectType` (incluidos borrados con stock, visibles solo en Inventario).
- [ ] **Step 3:** Home: botones de castigo/misión por disponibilidad real de efecto en inventario (anular, frasco, sacrificio), conservando textos/semántica actuales y el orden pendientes→completadas.
- [ ] **Step 4:** Suite verde y capturas (editor, Tienda con un propio, detalle, Inventario tras usar un efecto instantáneo). Informe (sin commit).

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador — en modo inicial crear un objeto (nombre/precio/rareza/icono/efecto doble XP), verlo en la Tienda, comprarlo, activarlo y verificar juicio (XP doble al completar), y el sacrificio sobre una misión de temporizador si el guion lo permite sin forzar datos; con setup terminado, crear otro en lunes… (si el emulador no es lunes, verificar el mensaje de programación sin aplicar). **PASA parcial honesto**: editor completo verificado en emulador y rechazo correcto en martes por la regla del lunes; el flujo crear→comprar→activar→doble cobro quedó cubierto por el humo en modo inicial y la aplicación martes por tests de repo (el reloj del emulador no se puede adelantar: imagen de producción sin `adb root`).
- [x] `revisor`: estático — migración v10 y cadena, catálogo de efectos cerrado sin bypass de verificaciones (salvo sacrificio explícito), planificación lunes→martes consistente, soft delete usable, sin hex fuera de tema, textos/reglas de los de serie intactos. **APTO** tras corregir B1 (día completado en salud) y re-revisión APTO; menores M2–M5 registrados.
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`), merge a `main` y release automática de la siguiente versión solo tras visto bueno del usuario (su Pixel ya recibe los avisos por el sistema de versiones). **Hecho**: publicado como v0.7.9 vía workflow (tag → release + manifiesto automáticos).
