package com.dblife.app

import android.app.Application

/**
 * Contenedor manual de dependencias (Fase 1: sin Hilt).
 * La base de datos y los repositorios se crean aquí cuando exista la capa data/dominio.
 */
class LifeDigitalApp : Application()
