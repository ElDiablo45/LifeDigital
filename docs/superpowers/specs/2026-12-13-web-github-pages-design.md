# Web pública en GitHub Pages (descarga + changelog) — especificación

> Estado: decisiones del usuario 2026-12-13 (automático desde Releases, página completa con descarga y novedades, con galería de capturas). Una página estática en `docs/` del repo (ya público), servida por GitHub Pages desde `main`.

## 1. Estructura (una sola página, estilo profesional del juego)

Mismo lenguaje que la app profesional: fondo `#0A0A0B`, paneles `#141416` con borde fino `#262628`, texto `#F5F5F5`/secundario `#A1A1AA`, acento azul `#2563EB/#60A5FA`, radios 16dp, Nunito, iconos de línea Lucide.

1. **Hero**: «dbLife» + «Tus hábitos, convertidos en juego» + una línea («Misiones, monedas y vidas. Sin cuentas: todo se queda en tu móvil.») + botón principal «Descargar última versión» (a la release latest de GitHub) y secundario «Ver novedades» (ancla). Chip con la última versión detectada por la API («v0.7.1 · 13 dic 2026») cuando cargue.
2. **Capturas**: Inicio, Tienda y Perfil reales (capturas del emulador en la UI profesional), en marcos de móvil, optimizadas a ancho ≤420px (JPG) en `docs/img/`.
3. **Características** (4 tarjetas neutras con icono Lucide): Misiones diarias, semanales y mensuales · Temporizador con la pantalla apagada y Health Connect · Tienda por rarezas y Contrabando · 100 % local, sin cuentas ni servidor.
4. **Novedades (changelog)**: timeline de tarjetas. Cada release publicada (no borrador ni prerelease) es una tarjeta: versión (`tag_name`), **fecha y hora de publicación** formateadas en es-ES (día, mes, año, hora:minutos desde `published_at`), título (`name`), cuerpo de la release renderizado como párrafos/lista con escape previo (sin HTML crudo del manifiesto), y botón «Descargar APK» al asset `.apk` de esa release. La primera (más reciente) lleva distintivo «Última versión».
5. **Pie**: enlaces al repo y a las releases, y la nota «Tus datos se quedan en tu móvil.»

## 2. Fuente de datos

- JS al cargar: `fetch('https://api.github.com/repos/ElDiablo45/LifeDigital/releases?per_page=20')` sin autenticación (60 req/h por IP, suficiente). Filtra `draft` y `prerelease`. Ordena por fecha descendente (la API ya lo hace).
- Si la API falla (sin red, límite, 5xx): bloque de respaldo con la última versión conocida estática (v0.7.1 con su enlace a la release) y enlace a «Ver todas las versiones en GitHub». Nunca una página rota ni en blanco.
- Sin framework ni build: un `docs/index.html` con CSS/JS inline (o un `styles.css` hermano si crece), Nunito desde Google Fonts y Lucide desde CDN con `lucide.createIcons()`; si el CDN falla, los iconos inline críticos (descarga/flecha) van como SVG inline de respaldo en el propio HTML para el botón principal.

## 3. Publicación

- Los ficheros viven en `docs/` de `desarrollo` → PR a `main` (merge normal) → Pages se activa desde `main` + `/docs` vía API (`gh api`) por el agente principal: URL `https://eldiablo45.github.io/LifeDigital/`.
- Cada release futura alimenta el changelog sola (la conexión con el sistema de versiones: la misma release que dispara el popup en la app aparece aquí con fecha/hora).

## 4. Verificación

- Captura de la página en navegador (desktop y móvil 390px) revisada: hero, capturas, características y 3+ tarjetas de novedades con fecha/hora legibles y botones de descarga correctos, sin scroll horizontal.
- `curl`/fetch a la URL pública tras activar Pages devolviendo 200 y el HTML con el título dbLife.
- Sin secretos en `docs/` (solo assets públicos: capturas y código de la página).

## 5. Fuera de alcance

- Dominios propios, analíticas, buscador, i18n (solo español), y tocar el código Android. Las capturas se regeneran cuando cambie mucho la UI (trabajo posterior si el usuario lo pide).
