package com.pmorales.michi.link.config

/**
 * Entornos soportados por la aplicación Wear OS.
 */
enum class AppEnvironment {
    /**
     * Entorno de prueba/mock con datos estáticos de mascotas registradas.
     * Muestra dos mascotas registradas ("Michín" y "Luna"), permite alternar entre ellas,
     * ver el mapa con su marcador SVG, estación base y radio perimetral, y consultar la lista.
     * No requiere emulador con Play Services, conexión a teléfono ni Firestore activo.
     */
    MOCK,

    /**
     * Entorno de producción que se conecta a Firestore en tiempo real y sincroniza
     * collares y topics de notificaciones mediante la Wearable Data Layer API.
     */
    PROD,
}

/**
 * Configuración global del entorno de la aplicación.
 */
object AppConfig {
    /**
     * Variable global constante para cambiar de entorno según la necesidad de prueba.
     *
     * Cambiar a [AppEnvironment.MOCK] para probar con datos estáticos locales.
     * Cambiar a [AppEnvironment.PROD] para ejecutar la sincronización y Firestore en producción.
     */
    val ENVIRONMENT: AppEnvironment = AppEnvironment.PROD

    val isMock: Boolean get() = ENVIRONMENT == AppEnvironment.MOCK
}
