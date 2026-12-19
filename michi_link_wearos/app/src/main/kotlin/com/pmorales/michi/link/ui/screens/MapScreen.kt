package com.pmorales.michi.link.ui.screens

import android.os.Build
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.pmorales.michi.link.R
import com.pmorales.michi.link.data.model.CollarModel
import com.pmorales.michi.link.ui.components.CatBreedSvgImage
import com.pmorales.michi.link.ui.components.CurvedClockPill
import com.pmorales.michi.link.ui.components.WearMarkerBuilder
import com.pmorales.michi.link.ui.theme.MapStyles
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * First view of the Wear OS application:
 * - Full-screen Google Maps styled with Material 3 Expressive (`MapStyles.DARK_M3`)
 * - Shows the selected cat's custom SVG marker (`WearMarkerBuilder.createCatMarker`),
 *   the base station marker (`WearMarkerBuilder.createBaseStationMarker`), and the
 *   geofence perimeter circle (`Circle`) with the exact same design as `michi_link_mobile`.
 * - Layout matches the native Google Maps for Wear OS 7 design (top curved stadium clock pill,
 *   left translucent circular action button, right translucent circular GPS target button).
 * - Full rotary crown zoom with native tactile haptic feedback matching Google Maps.
 */
@Composable
fun MapScreen(
    collar: CollarModel?,
    hasLocationPermission: Boolean,
    onOpenCatsList: () -> Unit,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    val colorScheme = MaterialTheme.colorScheme
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var showPetCallout by remember { mutableStateOf(false) }

    val defaultCenter = remember { LatLng(-12.0464, -77.0428) }
    val baseLatLng =
        remember(collar?.baseCoords) {
            val base = collar?.baseCoords
            if (base != null && base.isValid) {
                LatLng(base.lat, base.lon)
            } else {
                null
            }
        }
    val catLatLng =
        remember(collar?.coords) {
            val coords = collar?.coords
            if (coords != null && coords.isValid) {
                LatLng(coords.lat, coords.lon)
            } else {
                null
            }
        }

    val radiusM =
        remember(collar?.config?.maxDistanceM) {
            val maxDist = collar?.config?.maxDistanceM ?: 0
            if (maxDist > 0) maxDist.toDouble() else 100.0
        }

    val initialTarget = catLatLng ?: baseLatLng ?: defaultCenter
    val initialZoom = remember(radiusM, initialTarget.latitude) {
        calculateZoomForRadius(radiusM, initialTarget.latitude)
    }

    val cameraPositionState =
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(initialTarget, initialZoom)
        }

    var lastFittedDeviceId by remember { mutableStateOf<String?>(null) }

    // Fit camera only when the selected collar changes (avoid hijacking user zoom on live GPS updates)
    LaunchedEffect(collar?.deviceId, baseLatLng, catLatLng) {
        val deviceId = collar?.deviceId ?: return@LaunchedEffect
        if (deviceId == lastFittedDeviceId) return@LaunchedEffect
        val center = baseLatLng ?: catLatLng ?: return@LaunchedEffect
        lastFittedDeviceId = deviceId
        val bounds = computeRadiusBounds(center, radiusM)
        try {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngBounds(bounds, (28 * density).roundToInt()),
            )
        } catch (_: Exception) {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(center, initialZoom)
        }
    }

    val requestRotaryFocus =
        remember(focusRequester) {
            {
                runCatching { focusRequester.requestFocus() }
                Unit
            }
        }

    LaunchedEffect(Unit) {
        requestRotaryFocus()
    }

    LifecycleResumeEffect(Unit) {
        requestRotaryFocus()
        onPauseOrDispose {}
    }

    LaunchedEffect(cameraPositionState.isMoving) {
        if (!cameraPositionState.isMoving) {
            requestRotaryFocus()
        }
    }

    val mapProperties =
        remember(hasLocationPermission) {
            MapProperties(
                isMyLocationEnabled = false,
                mapStyleOptions = MapStyleOptions(MapStyles.DARK_M3),
            )
        }

    val mapUiSettings =
        remember {
            MapUiSettings(
                zoomControlsEnabled = false,
                compassEnabled = false,
                mapToolbarEnabled = false,
                myLocationButtonEnabled = false,
                 indoorLevelPickerEnabled = false,
                rotationGesturesEnabled = true,
                scrollGesturesEnabled = true,
                zoomGesturesEnabled = true,
                tiltGesturesEnabled = false,
            )
        }

    val primaryColor = colorScheme.primary
    val secondaryColor = colorScheme.secondary
    val surfaceHighColor = colorScheme.surfaceContainerHigh

    var catMarkerDescriptor by remember {
        mutableStateOf<com.google.android.gms.maps.model.BitmapDescriptor?>(null)
    }
    var baseMarkerDescriptor by remember {
        mutableStateOf<com.google.android.gms.maps.model.BitmapDescriptor?>(null)
    }

    var hapticAccumulatorDp by remember { mutableFloatStateOf(0f) }
    var lastScrollDirection by remember { mutableFloatStateOf(0f) }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            if (event.changes.all { !it.pressed }) {
                                requestRotaryFocus()
                            }
                        }
                    }
                }.onRotaryScrollEvent { event ->
                    val scrollDp = event.verticalScrollPixels / density
                    if (scrollDp == 0f) return@onRotaryScrollEvent true

                    // Synchronous, immediate zoom proportional to rotary crown rotation (matching native Google Maps)
                    val zoomDelta = (scrollDp * 0.025f).coerceIn(-1.5f, 1.5f)
                    val currentZoom = cameraPositionState.position.zoom
                    val newZoom = (currentZoom + zoomDelta).coerceIn(3.0f, 20.0f)
                    val zoomChanged = newZoom != currentZoom
                    if (zoomChanged) {
                        cameraPositionState.move(CameraUpdateFactory.zoomTo(newZoom))
                    }

                    // Crisp tactile haptic tick per detent threshold (and immediately on direction start/reversal)
                    val direction = sign(scrollDp)
                    val detentThresholdDp = 14f
                    if (direction != lastScrollDirection) {
                        lastScrollDirection = direction
                        hapticAccumulatorDp = detentThresholdDp
                    } else {
                        hapticAccumulatorDp += abs(scrollDp)
                    }

                    if (hapticAccumulatorDp >= detentThresholdDp && zoomChanged) {
                        val feedbackConstant =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                            } else {
                                HapticFeedbackConstants.CLOCK_TICK
                            }
                        view.performHapticFeedback(feedbackConstant)
                        hapticAccumulatorDp %= detentThresholdDp
                    }

                    true
                }.focusRequester(focusRequester)
                .focusable(),
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            onMapLoaded = {
                requestRotaryFocus()
                if (collar != null) {
                    catMarkerDescriptor =
                        WearMarkerBuilder.createCatMarker(
                            context = context,
                            breed = collar.breed,
                            borderColor = primaryColor,
                            bgColor = surfaceHighColor,
                            density = density,
                        )
                    baseMarkerDescriptor =
                        WearMarkerBuilder.createBaseStationMarker(
                            borderColor = secondaryColor,
                            bgColor = surfaceHighColor,
                            iconColor = primaryColor,
                            density = density,
                        )
                }
            },
            onMapClick = {
                showPetCallout = false
                requestRotaryFocus()
            },
        ) {
            // Update custom SVG markers whenever the selected cat or breed changes
            LaunchedEffect(collar?.breed, primaryColor, secondaryColor, surfaceHighColor, density) {
                if (collar != null) {
                    catMarkerDescriptor =
                        WearMarkerBuilder.createCatMarker(
                            context = context,
                            breed = collar.breed,
                            borderColor = primaryColor,
                            bgColor = surfaceHighColor,
                            density = density,
                        )
                    baseMarkerDescriptor =
                        WearMarkerBuilder.createBaseStationMarker(
                            borderColor = secondaryColor,
                            bgColor = surfaceHighColor,
                            iconColor = primaryColor,
                            density = density,
                        )
                }
            }

            // Perimeter Safe Zone Range (exact match to michi_link_mobile)
            if (collar != null && baseLatLng != null && collar.config.maxDistanceM > 0) {
                Circle(
                    center = baseLatLng,
                    radius = collar.config.maxDistanceM.toDouble(),
                    strokeWidth = 2f * density,
                    strokeColor = primaryColor.copy(alpha = 0.65f),
                    fillColor = primaryColor.copy(alpha = 0.12f),
                    zIndex = 0f,
                )
            }

            // Base Station Marker
            if (baseLatLng != null) {
                val baseMarkerState = rememberUpdatedMarkerState(position = baseLatLng)
                Marker(
                    state = baseMarkerState,
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = 1f,
                    icon = baseMarkerDescriptor,
                    title = stringResource(R.string.base_station_title),
                    onClick = {
                        showPetCallout = !showPetCallout
                        true
                    },
                )
            }

            // Cat Real-Time Location Marker with Breed SVG
            if (catLatLng != null && collar != null) {
                val catMarkerState = rememberUpdatedMarkerState(position = catLatLng)
                Marker(
                    state = catMarkerState,
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = 2f,
                    icon = catMarkerDescriptor,
                    title = collar.name,
                    onClick = {
                        showPetCallout = !showPetCallout
                        true
                    },
                )
            }
        }

        // Top Center Clock Pill with curved stadium and oblique curved text (Screenshot 1 Google Maps style)
        CurvedClockPill()

        // Left Floating Circular Button -> Opens the Cats List Screen (Screenshot 1 left button position & style)
        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC141A22))
                    .clickable(onClick = onOpenCatsList),
            contentAlignment = Alignment.Center,
        ) {
            PetsListMenuIcon(
                color = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }

        // Right Floating Circular Button -> Centers on Cat / Safe Zone (Screenshot 1 right button style)
        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC141A22))
                    .clickable {
                        requestRotaryFocus()
                        coroutineScope.launch {
                            val target = catLatLng ?: baseLatLng
                            if (target != null) {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(target, 18.2f),
                                )
                            }
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            GpsTargetCrosshairIcon(
                color = colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
        }

        // Bottom Center Floating Circular Button -> Exits the app (since GoogleMap consumes swipe-to-dismiss)
        val closeDescription = stringResource(R.string.close_app)
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC141A22))
                    .semantics { contentDescription = closeDescription }
                    .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            CloseIcon(
                color = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }

        // Bottom compact Material 3 Expressive pet status pill (positioned above the close button)
        if (collar != null && showPetCallout) {
            val maxBottomPillWidth = (LocalConfiguration.current.screenWidthDp * 0.65f).dp
            PetStatusBottomPill(
                collar = collar,
                onClick = onOpenCatsList,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 52.dp)
                        .widthIn(max = maxBottomPillWidth),
            )
        }
    }
}

@Composable
private fun PetStatusBottomPill(
    collar: CollarModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val statusColor = if (collar.isOnline) colorScheme.primary else colorScheme.error
    val distanceMeters = collar.radio.distanceHomeM.roundToInt()

    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CatBreedSvgImage(
            breed = collar.breed,
            size = 20.dp,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = collar.name,
                    color = colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.distance_from_base, distanceMeters),
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Draws the Google Maps for Wear OS 7 GPS target crosshair icon (matching Screenshot 1 right button):
 * outer ring, 4 cardinal ticks, and filled center circle in `colorScheme.primary`.
 */
@Composable
private fun GpsTargetCrosshairIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val strokeWidth = w * 0.085f
        val ringRadius = w * 0.32f
        val tickOuter = w * 0.45f
        val tickInner = w * 0.32f

        // Outer ring
        drawCircle(
            color = color,
            radius = ringRadius,
            center = center,
            style = Stroke(width = strokeWidth),
        )
        // Center dot
        drawCircle(
            color = color,
            radius = w * 0.14f,
            center = center,
        )
        // Top tick
        drawLine(
            color = color,
            start = Offset(center.x, center.y - tickOuter),
            end = Offset(center.x, center.y - tickInner),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        // Bottom tick
        drawLine(
            color = color,
            start = Offset(center.x, center.y + tickInner),
            end = Offset(center.x, center.y + tickOuter),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        // Left tick
        drawLine(
            color = color,
            start = Offset(center.x - tickOuter, center.y),
            end = Offset(center.x - tickInner, center.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        // Right tick
        drawLine(
            color = color,
            start = Offset(center.x + tickInner, center.y),
            end = Offset(center.x + tickOuter, center.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Draws the cat paw icon (`HugeIcons.strokeRoundedPawPrint`) on the left circular button
 * to navigate to the registered cats list screen.
 */
@Composable
private fun PetsListMenuIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f

        // Four toe pads
        drawCircle(
            color = color,
            radius = w * 0.095f,
            center = Offset(w * 0.34f, h * 0.27f),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = w * 0.095f,
            center = Offset(w * 0.66f, h * 0.27f),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = w * 0.09f,
            center = Offset(w * 0.19f, h * 0.48f),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = w * 0.09f,
            center = Offset(w * 0.81f, h * 0.48f),
            style = Stroke(width = stroke),
        )

        // Central metacarpal pad
        drawOval(
            color = color,
            topLeft = Offset(w * 0.26f, h * 0.46f),
            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.36f),
            style = Stroke(width = stroke),
        )
    }
}

/**
 * Draws a crisp circular close ("X") icon matching the Google Maps Wear OS button style.
 */
@Composable
private fun CloseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val inset = w * 0.16f
        val stroke = w * 0.11f

        drawLine(
            color = color,
            start = Offset(inset, inset),
            end = Offset(w - inset, h - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w - inset, inset),
            end = Offset(inset, h - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun calculateZoomForRadius(
    radiusM: Double,
    lat: Double,
): Float {
    val cosLat = abs(cos(lat * Math.PI / 180.0)).coerceAtLeast(0.0001)
    val zoom = ln((156543.0 * cosLat * 180.0) / (2.0 * radiusM)) / ln(2.0)
    return zoom.toFloat().coerceIn(3.0f, 19.5f)
}

private fun computeRadiusBounds(
    center: LatLng,
    radiusM: Double,
): LatLngBounds {
    val latDelta = radiusM / 111320.0
    val cosLat = abs(cos(center.latitude * Math.PI / 180.0)).coerceAtLeast(0.0001)
    val lonDelta = radiusM / (111320.0 * cosLat)
    return LatLngBounds(
        LatLng(center.latitude - latDelta, center.longitude - lonDelta),
        LatLng(center.latitude + latDelta, center.longitude + lonDelta),
    )
}
