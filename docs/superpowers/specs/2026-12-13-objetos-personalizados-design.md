# Objetos personalizados de tienda — especificación

> Estado: decisiones del usuario 2026-12-13 (efectos existentes retocados + 4 nuevos; regla del lunes; límite semanal 1–5 o mensual; borrar de la tienda conserva las copias usables en Inventario).

## 1. Qué puede crear el usuario

En **Configuración → «Objetos de la tienda»** el usuario crea objetos propios con: nombre, descripción, precio en monedas, **rareza** (Básico/Común/Rara/Épica/Legendaria, con los colores ya tokenizados), **icono** (galería de iconos Lucide permitidos), **límite de compra** (semanal 1–5 o mensual 1–3) y **efecto** (uno del catálogo §2). Los objetos de serie no se editan ni se borran; los propios sí (editar cualquier campo y borrar).

- Tras la configuración inicial, crear/editar/borrar objetos propios sigue la **regla del lunes → aplica el martes** (mismo mecanismo de cambios pendientes que misiones/castigos/caprichos). Durante la configuración inicial, aplican al momento — el editor vive solo en Configuración, no en el onboarding.
- Borrar un objeto propio lo **retira de la Tienda** (soft delete); las copias que ya tengas en el Inventario **siguen siendo usables** hasta agotarlas (la definición se conserva internamente para resolver su efecto, invisible en la Tienda).
- Un objeto propio aparece en la Tienda tras los de serie, con la misma tarjeta por rareza (loseta con resplandor, precio amarillo, detalle al tocar con su descripción/límite y Comprar dentro) y en el Inventario con sus acciones según el efecto.

## 2. Catálogo de efectos (dominio)

Tipos reutilizables; los objetos de serie se redefinen con su tipo equivalente sin cambiar su comportamiento actual:

**Existentes retocados como tipos:**
`REROLL_PUNISHMENT` (dado) · `EXTEND_DEADLINE_24H` (reloj) · `DOUBLE_XP_TODAY` (café, hasta fin del día de activación) · `HALVE_PUNISHMENT` (botas) · `PLANT_SEED` (semilla; florece tras 3 días perfectos seguidos y entrega la maceta) · `ANNUL_PUNISHMENT` (escudo) · `PROTECT_STREAK` (paraguas; el próximo día imperfecto no rompe la racha) · `LIFE_OR_ANNUL` (frasco; +1 vida o anular, a elegir al usar) · `REST_TOMORROW` (acampada; mañana sin castigos y racha conservada).

**Nuevos:**
- `DOUBLE_COINS_TODAY` — doble de monedas en las recompensas que cobres hasta el fin del día de activación (se aplica tras el bonus de racha; el XP va por su lado con el café).
- `PROTECTED_DAY` — al activarlo, el día de hoy queda protegido: los fallos de hoy al liquidar **no generan castigo ni restan vida**, y la racha se conserva (como el descanso, pero hoy y a elección al activar).
- `COMPLETE_TODAY_NO_REWARD` — al activarlo, las misiones **diarias** del periodo actual quedan completadas **sin recompensa** (progreso a objetivo con la barrera de recompensa cerrada: no pagan monedas ni XP en ninguna liquidación posterior, ni aunque la sincronización de salud baje y vuelva a subir el progreso).
- `SACRIFICE_LIFE` — al usarlo eliges objetivo: completar al instante una misión (cualquier tipo, también temporizador/salud, cobrando su recompensa normal una sola vez) o anular un castigo pendiente. Coste: **1 vida** siempre (no usable a 0 vidas; completar por sacrificio a 0 vidas tampoco revive).

Reglas de consumo (sin trampas): todo uso exige stock, consume 1 unidad **solo si el efecto se aplica de verdad** y devuelve false sin consumir en caso contrario (mismo patrón que hoy). Los usos dirigidos (anular, +24 h, mitad, cambiar, sacrificio sobre misión/castigo) se lanzan desde la tarjeta del castigo/misión correspondiente o desde el Inventario con objetivo, como hoy; consumir la primera unidad cuyo objeto tenga el efecto (serie primero por orden de catálogo, luego propios por creación) cuando el gesto es genérico («Anular» en un castigo).

## 3. Datos (BD v10)

- Tabla `shop_item_defs`: `key` (PK, `custom_<uuid>`), `title`, `description`, `priceCoins`, `limitType` (WEEKLY/MONTHLY), `limitCount`, `rarity`, `iconKey`, `effectType`, `deleted` (0/1), `createdAtEpochMs`. Los de serie **no** se siembran en esta tabla: el catálogo visible = serie (con su rareza/efecto ya fijados en dominio) + propios no borrados, en ese orden.
- `ShopItem` de dominio gana `rarity: ShopRarity` y `effectType: ShopEffectType` (los 9 de serie con los valores del §2 y la tabla de rarezas ya aprobada: Básico dado/reloj, Común café/botas, Rara semilla/escudo, Épica paraguas/frasco, Legendaria acampada).
- `PlayerEffects` gana `coinsBoostUntilEpochMs: Long?` y `protectedEpochDay: Long?` (columnas con default NULL en la misma migración v10).
- La liquidación trata el día protegido (`protectedEpochDay == día liquidado`) como el descanso de acampada a efectos de castigo/vida/racha. El bonus de monedas dobles se multiplica en el núcleo único de recompensas junto al bonus de racha (nunca dos veces por la misma unidad: el flag `rewarded` sigue mandando).

## 4. UI

- **Configuración → «Objetos de la tienda»**: lista de propios (icono, nombre, precio, rareza, efecto, límite) con Editar/Borrar; botón «Crear objeto» con el editor (nombre, descripción, precio con stepper, selector de rareza con sus 5 colores, galería de iconos Lucide permitidos, selector de límite tipo+cantidad, selector de efecto con su descripción). Validación con errores junto al campo (nombre no vacío, precio ≥1, límite en rango, icono/efecto/rareza de los catálogos cerrados).
- **Tienda**: los propios salen tras los de serie con la misma tarjeta por rareza; el detalle muestra su descripción, precio amarillo, límite («2/semana» o «1/mes») y Comprar con su lógica actual (saldo, límite por clave, vidas > 0, idempotencia por `purchase_logs` — que ya cuenta por clave y sirve tal cual).
- **Inventario**: filas por objeto poseído (incluidos borrados de la tienda con stock): efectos instantáneos con «Activar»/«Usar»; dirigidos con las acciones actuales sobre castigos/misiones; el sacrificio ofrece completar la misión o anular el castigo desde sus tarjetas.

## 5. Verificación

- Tests de repo: CRUD programado (lunes→martes tras setup; inmediato en inicial), compra de propio con límite semanal y mensual, soft delete usable, consumo por efecto (un propio tipo escudo anula consumiendo el propio antes que… — orden serie→propios), efectos nuevos (doble monedas no toca XP, día protegido suprime castigo y conserva racha, día completado sin recompensa ni doble cobro posterior, sacrificio completo/anula con −1 vida y sin resucitar a 0), y regresión completa de los 9 de serie.
- Humo UI: crear un objeto propio desde Configuración en modo inicial, verlo en la Tienda, comprarlo y usarlo (efecto instantáneo) con el nuevo efecto más simple; capturas en el tema único.

## 6. Fuera de alcance

- Editar los objetos de serie, objetos sin efecto coleccionables, efectos totalmente nuevos programables por el usuario (los efectos son del catálogo cerrado §2), y cualquier cambio de precios/reglas de los objetos de serie.
