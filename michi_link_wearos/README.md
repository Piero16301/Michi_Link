# Michi Link Wear OS (`michi_link_wearos`)

Aplicación nativa para **Wear OS 7** (orientada a **Android 17 / API 37**) diseñada con **Material 3 Expressive** (`androidx.wear.compose:compose-material3`) para el monitoreo en tiempo real de mascotas mediante la red LoRa + GPS de Michi Link.

## Características Principales

1. **Vista Principal de Mapa (`MapScreen`)**:
   - Inspirada en el diseño nativo de Google Maps para Wear OS 7 con estilo oscuro **Material 3 Expressive** (`MapStyles.DARK_M3`).
   - Muestra el marcador personalizado con el **SVG de la raza del gato**, el marcador de la **estación base** (`RadioTower`) y el **rango perimetral de zona segura** (`Circle` con `maxDistanceM`) con el mismo diseño visual que `michi_link_mobile`.
   - Cápsula superior con la hora actual (`MapTopClockPill`), botón circular flotante izquierdo para abrir el listado de mascotas y botón circular flotante derecho (mira GPS en color primario) para centrar la cámara en la ubicación en tiempo real de la mascota, además de soporte de zoom con la corona rotatoria (`onRotaryScrollEvent`).

2. **Vista de Listado de Mascotas (`CatsListScreen`)**:
   - Inspirada en la vista de lista de Google Maps para Wear OS 7 usando `ScreenScaffold`, `TransformingLazyColumn`, `SurfaceTransformation`, `ListHeader` y botones tipo píldora `FilledTonalButton` de Material 3 Expressive.
   - Muestra cada gato registrado con su **SVG de raza** a la izquierda y su **nombre** a la derecha.
   - Al seleccionar un gato, actualiza el collar activo y regresa al mapa centrando la vista en la mascota elegida.

3. **Conexión en Tiempo Real a Cloud Firestore**:
   - Lee en tiempo real la colección `collars/{deviceId}` de Firebase Firestore con el mismo esquema de modelos (`CollarModel`, `CollarCoords`, `CollarConfig`, `CatBreed`, `CollarRadio`, `CollarStatus`) que `michi_link_mobile`.

4. **Sincronización con `michi_link_mobile` mediante Wearable Data Layer API**:
   - Comparte el mismo `applicationId` (`com.pmorales.michi.link`) para su publicación conjunta en Google Play Store y comunicación directa por `DataClient`, `MessageClient` y `CapabilityClient`.
   - Al vincular un gato en `michi_link_mobile`, se sincroniza automáticamente en el reloj (`/michi_link/collars_sync` y `/michi_link/collar_added`) y el reloj se **suscribe al topic FCM** del collar (`deviceId`).
   - Al desvincular/eliminar un gato en `michi_link_mobile`, se elimina también en el reloj (`/michi_link/collar_removed`) y el reloj se **desuscribe del topic FCM** correspondiente.

5. **Notificaciones Push Sin Redundancia**:
   - Ambas aplicaciones declaran `com.google.android.wearable.notificationBridgeMode = NO_BRIDGING` y `setLocalOnly(true)`.
   - Cuando la aplicación de Wear OS está presente/activa (`michi_link_wear_app` / `/michi_link/wear_status`), `michi_link_mobile` omite las notificaciones del móvil y delega la recepción de los topics FCM al reloj para evitar alertas duplicadas.
