package com.pmorales.michi.link.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.pmorales.michi.link.R
import com.pmorales.michi.link.data.model.CatBreed
import com.pmorales.michi.link.data.model.CollarModel
import com.pmorales.michi.link.ui.components.CatBreedSvgImage
import com.pmorales.michi.link.ui.components.CurvedClockPill

/**
 * Second view of the Wear OS application:
 * - Material 3 Expressive list matching the native Google Maps for Wear OS 7 list design (Screenshot 2):
 *   - Pure black background (`#000000`)
 *   - `TimeText` at top coordinated by `ScreenScaffold`
 *   - Centered `ListHeader` title (`Mis Mascotas`)
 *   - `TransformingLazyColumn` with `SurfaceTransformation` morphing stadium-shaped `FilledTonalButton` pills
 *   - Native Wear OS 7 / Android 17 rotary crown scroll support with item snap and haptics (`rotaryScrollable`)
 *   - Lateral curved scroll indicator (`ScrollIndicator`)
 *   - Each pill displays the cat's breed SVG on the left and the cat's name on the right.
 *   - Selecting a cat updates the active collar and returns to the MapScreen.
 */
@Composable
fun CatsListScreen(
    collars: List<CollarModel>,
    selectedCollarId: String?,
    onSelectCollar: (String) -> Unit,
    onRequestSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val colorScheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val configuration = LocalConfiguration.current

    val horizontalPadding = (configuration.screenWidthDp * 0.09f).dp.coerceAtLeast(18.dp)
    val topPaddingBase = (configuration.screenHeightDp * 0.14f).dp.coerceAtLeast(26.dp)
    val bottomPaddingBase = (configuration.screenHeightDp * 0.28f).dp.coerceAtLeast(52.dp)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val rotaryBehavior = RotaryScrollableDefaults.snapBehavior(columnState)

    ScreenScaffold(
        scrollState = columnState,
        timeText = {},
        scrollIndicator = {
            ScrollIndicator(state = columnState)
        },
        modifier = modifier.fillMaxSize(),
    ) { contentPadding ->
        val topPadding = max(contentPadding.calculateTopPadding(), topPaddingBase)
        val bottomPadding = max(contentPadding.calculateBottomPadding(), bottomPaddingBase)

        Box(modifier = Modifier.fillMaxSize()) {
            TransformingLazyColumn(
                state = columnState,
                contentPadding =
                    PaddingValues(
                        top = topPadding,
                        bottom = bottomPadding,
                        start = horizontalPadding,
                        end = horizontalPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                    Modifier
                        .fillMaxSize()
                        .rotaryScrollable(
                            behavior = rotaryBehavior,
                            focusRequester = focusRequester,
                        ),
            ) {
            item(key = "header") {
                ListHeader(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(
                        text = stringResource(R.string.pets_list_title),
                        color = colorScheme.onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (collars.isEmpty()) {
                item(key = "empty_prompt") {
                    FilledTonalButton(
                        onClick = onRequestSync,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = colorScheme.surfaceContainer,
                                contentColor = colorScheme.onSurface,
                                secondaryContentColor = colorScheme.onSurfaceVariant,
                            ),
                        icon = {
                            Box(contentAlignment = Alignment.Center) {
                                CatBreedSvgImage(
                                    breed = CatBreed.DEFAULT_BREED,
                                    size = 26.dp,
                                )
                            }
                        },
                        secondaryLabel = {
                            Text(
                                text = stringResource(R.string.pets_empty_subtitle),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.pets_empty_title),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            } else {
                items(
                    items = collars,
                    key = { it.deviceId },
                ) { collar ->
                    val isSelected = collar.deviceId == selectedCollarId
                    FilledTonalButton(
                        onClick = { onSelectCollar(collar.deviceId) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        shape = ButtonDefaults.shape,
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor =
                                    if (isSelected) {
                                        colorScheme.surfaceContainerHigh
                                    } else {
                                        colorScheme.surfaceContainer
                                    },
                                contentColor = colorScheme.onSurface,
                                iconColor = colorScheme.primary,
                            ),
                        border =
                            if (isSelected) {
                                BorderStroke(1.5.dp, colorScheme.primary.copy(alpha = 0.75f))
                            } else {
                                null
                            },
                        contentPadding =
                            PaddingValues(
                                horizontal = 12.dp,
                                vertical = 8.dp,
                            ),
                        icon = {
                            Box(
                                modifier = Modifier.padding(end = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CatBreedSvgImage(
                                    breed = collar.breed,
                                    size = 26.dp,
                                )
                            }
                        },
                        label = {
                            Text(
                                text = collar.name,
                                color = colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        // Curved stadium clock pill matching MapScreen and Google Maps
        CurvedClockPill()
    }
}
}
