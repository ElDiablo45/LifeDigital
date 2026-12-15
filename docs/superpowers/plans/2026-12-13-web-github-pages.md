# Web GitHub Pages (descarga + changelog) — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: `interfaz-pixel` para la página; el agente principal publica en `main` y activa Pages). Steps use checkbox (`- [ ]`) syntax.

**Goal:** Página pública de dbLife en GitHub Pages con el estilo de la app: hero con descarga, capturas, características y changelog automático desde las Releases con fecha y hora.

**Architecture:** Estático sin build en `docs/index.html` (+ `docs/img/*.jpg` optimizadas): Nunito y Lucide por CDN, JS que lee la API pública de Releases y pinta las novedades; Pages sirve `/docs` desde `main`. Sin framework ni backend.

**Spec:** `docs/superpowers/specs/2026-12-13-web-github-pages-design.md`.

## Global Constraints

- Mismo lenguaje visual que la app profesional (tokens del spec §1): fondo `#0A0A0B`, panel `#141416`, borde `#262628`, azul `#2563EB/#60A5FA`, Nunito, iconos Lucide de línea.
- Texto siempre escapado antes de pintar el cuerpo de una release (nunca `innerHTML` con HTML crudo de la API: construir nodos de texto o escapar).
- Sin analíticas, sin cookies, sin buscador. Todo el JS en la propia página.
- El agente principal commitea/pushea y activa Pages; fuera del lote: `gradle.properties`.

---

### Task 1: Página en docs/ (interfaz-pixel)

**Files:**
- Create: `docs/index.html`
- Create: `docs/img/inicio.jpg`, `docs/img/tienda.jpg`, `docs/img/perfil.jpg` (desde las capturas del emulador en `%TEMP%\opencode\`: `emu-pro-1-inicio.png`, `emu-pro-3-tienda.png`, `emu-pro-6-perfil.png` — redimensiona a ancho ≤420 y JPEG q80; si algún fichero de origen no existe, usa las de `app/build/test-screenshots/` equivalentes y dilo)

- [ ] **Step 1:** Escribe `docs/index.html` completo según spec §1-§2: hero (título, tagline, botones «Descargar última versión» → `https://github.com/ElDiablo45/LifeDigital/releases/latest` y «Ver novedades» ancla), galería de 3 capturas en marcos de móvil, 4 características con iconos Lucide, sección Novedades con contenedor para el JS, y pie con enlaces al repo/releases y la nota de privacidad local. Meta título/descripción en español.
- [ ] **Step 2: JS del changelog**: fetch a la API de releases (per_page=20), filtra borradores/prereleases, ordena por `published_at` desc; por cada una pinta tarjeta con tag (o `name`), fecha+hora formateadas `es-ES` (día mes año · hora:min), distintivo «Última versión» en la primera, cuerpo escapado con saltos de línea → párrafos y líneas `- ` → lista, y botón «Descargar APK» al primer asset `.apk` (si no hay asset, enlace a la página de la release). Fallback sin red/ante error: tarjeta estática v0.7.1 con enlace a releases y mensaje honesto («No se han podido cargar las novedades; ver todas en GitHub»). El chip de versión del hero se rellena con el tag más reciente cuando la API responde.
- [ ] **Step 3:** Verifica en navegador local (sirve `docs/` con un servidor estático en el PC o ábrelo como fichero — ojo: el fetch a la API necesita http(s) o file:// puede bloquearlo; si file:// no deja, serve con `py -m http.server` y dilo): captura desktop y móvil 390px revisadas (sin scroll horizontal, tarjetas legibles, fecha/hora visibles).
- [x] **Step 4: Informe** (sin commit): secciones entregadas, fallback probado (apagando red en devtools o con URL forzada a error si es limpio), capturas locales revisadas con rutas, y desviaciones. **Hecha**: `docs/index.html` + 3 capturas JPG (~104 KB total); changelog automático con 6 releases y fecha/hora es-ES verificada en navegador local (desktop y móvil 390px por CDP, sin scroll horizontal ni errores).

### Task 2: Publicación en main + activación de Pages (agente principal)

- [x] PR `desarrollo` → `main` solo con `docs/` (merge normal tras visto bueno rápido del usuario si pide verla antes en local). **Hecha**: PR #7 fusionada.
- [x] Activar Pages desde `main` + `/docs` vía API de GitHub y verificar que `https://eldiablo45.github.io/LifeDigital/` devuelve 200 con el título dbLife y que el JS del changelog carga las releases reales (v0.7.1 con su fecha/hora). **Hecha**: Pages `built` desde `main:/docs`; la URL pública sirve el HTML con hero/chip v0.7.1 (el changelog se rellena en el navegador vía API; verificado en local con CDP en desktop y móvil).
- [ ] Sin cambios en la app Android en esta tarea.
