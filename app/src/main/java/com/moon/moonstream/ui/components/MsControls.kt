package com.moon.moonstream.ui.components

import com.moon.moonstream.index.tools.LibraryToolsRunner
import com.moon.moonstream.ui.components.MsToast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.moon.moonstream.ui.theme.MsColors
import com.moon.moonstream.ui.theme.MsRadii

// ---------------------------------------------------------------------------
// Mockup-faithful shared controls. Flat cards, lime pills with dark text,
// Inter everywhere via MaterialTheme typography.
// ---------------------------------------------------------------------------

/** Primary action: iOS-style blue button, rounded 14dp (moon's iOS rebuild 2026-11-04). */
@Composable
fun LimePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: Int = 17,
    /** Optional leading glyph (moon's 2026-11-09 icon pass). */
    icon: ImageVector? = null,
    cornerRadius: Int = 14,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MsColors.Accent,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF38383A),
            disabledContentColor = MsColors.TextSecondary,
        ),
        shape = RoundedCornerShape(cornerRadius.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        PillLabel(text = text, fontSize = fontSize, icon = icon, bold = true)
    }
}

/** Secondary action: iOS-style gray button, blue text (moon's iOS rebuild 2026-11-04). */
@Composable
fun MsOutlinePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: Int = 17,
    /** Optional leading glyph (moon's 2026-11-09 icon pass). */
    icon: ImageVector? = null,
    /**
     * Inner padding. The default 14dp vertical padding needs ~46dp of
     * height; a caller that forces a shorter height (the subtitle Delay
     * steppers were 36dp) clips the text. Pass a compact padding for
     * short buttons instead of forcing a height.
     */
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF1B1F27),
            contentColor = MsColors.Accent,
            disabledContainerColor = Color(0xFF1C1C1E),
            disabledContentColor = MsColors.TextSecondary,
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = contentPadding,
    ) {
        PillLabel(text = text, fontSize = fontSize, icon = icon, bold = false)
    }
}

/**
 * Label inside a pill: optional 16dp glyph + the text, kept on one line.
 * Shared by both pill styles so the icon/text spacing can never drift.
 */
@Composable
private fun PillLabel(
    text: String,
    fontSize: Int,
    icon: ImageVector?,
    bold: Boolean,
) {
    if (icon == null) {
        Text(
            text = text,
            style = if (bold) MaterialTheme.typography.bodyLarge
            else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = fontSize.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                // Smaller than the text's cap height so the pill keeps its
                // compact height and the label keeps its room.
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = if (bold) MaterialTheme.typography.bodyLarge
                else MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = fontSize.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Lime text button (e.g. "Create entry", "wrong title?"). */
@Composable
fun LimeTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    /** Optional leading glyph (moon's 2026-11-09 icon pass). */
    icon: ImageVector? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MsColors.Accent,
                modifier = Modifier.size((fontSize + 3).dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            fontSize = fontSize.sp,
            color = MsColors.Accent,
        )
    }
}

/** Flat mockup card: #161B24, 20dp corners, no shadow. */
@Composable
fun MsCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // iOS-style grouped card (moon's iOS rebuild 2026-11-04): 14dp, #1C1C1E.
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1C1C1E),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MsColors.CardBorder),
        content = content,
    )
}

/** Rounded outline text field, 16dp corners, lime focus ring. */
@Composable
fun MsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    // Single-line fields get a compact 48dp field so the box hugs the text
    // instead of floating in Material's roomy default padding. Multi-line
    // fields keep the standard OutlinedTextField.
    // NOTE: forcing 48dp on OutlinedTextField clips the top of the text —
    // its inner padding is built for a 56dp+ box (and this Compose version
    // has no contentPadding override). So the compact field is a
    // BasicTextField with a hand-drawn border: exact height, text perfectly
    // centered, nothing to clip.
    val compact = singleLine && minLines <= 1
    if (compact) {
        CompactTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            hint = hint,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            trailingIcon = trailingIcon,
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            textStyle = MaterialTheme.typography.bodyMedium,
            placeholder = if (hint.isNotEmpty()) {
                { Text(hint, color = MsColors.TextSecondary) }
            } else null,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = RoundedCornerShape(MsRadii.Field),
            trailingIcon = trailingIcon,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MsColors.TextPrimary,
                unfocusedTextColor = MsColors.TextPrimary,
                cursorColor = MsColors.Accent,
                focusedBorderColor = MsColors.Accent,
                unfocusedBorderColor = MsColors.TextSecondary.copy(alpha = 0.35f),
                focusedPlaceholderColor = MsColors.TextSecondary,
                unfocusedPlaceholderColor = MsColors.TextSecondary,
            ),
        )
    }
}

/**
 * Compact 48dp single-line text field with a hand-drawn border.
 * The text is vertically centered in the full inner height, so it can
 * never clip the way a height-forced OutlinedTextField does.
 */
@Composable
private fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // iOS style (moon's request 2026-11-04): focused = accent border + white text;
    // unfocused = no border, gray text (looks like a saved/disabled value).
    val borderColor = if (focused) MsColors.Accent else Color.Transparent
    val borderWidth = if (focused) 1.5.dp else 0.dp
    val textColor = if (focused) MsColors.TextPrimary else Color(0xFF98989F)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.height(40.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        cursorBrush = SolidColor(MsColors.Accent),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (focused) MsColors.SurfaceAlt else Color(0xFF1C1C1E))
                    .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty() && hint.isNotEmpty()) {
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MsColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (trailingIcon != null) {
                    Spacer(Modifier.width(8.dp))
                    trailingIcon()
                }
            }
        },
    )
}

/** Neutral gray outline circle with an "i" — the on-brand info affordance. */
@Composable
fun InfoDot(onClick: () -> Unit, modifier: Modifier = Modifier) {
    // iOS-style info button: small, thin, gray (moon's request 2026-11-04).
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .border(1.dp, Color(0xFF98989F), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "i",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF98989F),
        )
    }
}

/** Lime-tinted quality chip, 8dp corners. */
@Composable
fun QualityChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(MsRadii.Chip))
            .background(MsColors.Accent.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MsColors.Accent,
        )
    }
}

/** Blue ANIME badge. */
@Composable
fun AnimeBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MsColors.Accent.copy(alpha = 0.18f))
            .border(0.5.dp, MsColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "ANIME",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MsColors.Accent,
        )
    }
}

/**
 * Small uppercase tag for a channel's non-default mode (moon's 2026-11-09:
 * MANUAL channels, next to the existing ANIME badge).
 */
@Composable
fun MsTagBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MsColors.Accent,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(0.5.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

/** Mockup toggle: lime track when on, dark track when off. */
@Composable
fun MsToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // iOS-style switch (moon's pick 2026-11-04): 51x31, green when on.
    val trackColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (checked) Color(0xFF30D158) else Color(0xFF39393B),
        label = "iosTrack",
    )
    val knobOffset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        label = "iosKnob",
    )
    Box(
        modifier = modifier
            .size(51.dp, 31.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = knobOffset)
                .padding(start = 2.dp)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * iOS-style slider (moon's 2026-11-10): a thin rounded track with a white
 * round thumb and a soft shadow — the same look as iOS Settings sliders.
 * Used for subtitle Size and Position in the player sheet.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MsSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = MsColors.Accent,
            inactiveTrackColor = MsColors.TrackOff,
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .shadow(4.dp, CircleShape)
                    .background(Color.White, CircleShape),
            )
        },
    )
}

/** Pulsing status dot (red = off, green = on). */
@Composable
fun PulsingDot(color: Color, modifier: Modifier = Modifier, pulse: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "dotPulse")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(900)),
        label = "dotScale",
    )
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(900)),
        label = "dotAlpha",
    )
    Box(
        modifier = modifier
            .size(14.dp)
            .scale(if (pulse) scale else 1f)
            .alpha(if (pulse) alpha else 1f)
            .background(color, CircleShape),
    )
}

/**
 * Power glyph built from primitives (font-independent — never a text glyph).
 * A determinate progress arc (80% sweep, rotated so the gap sits at the top)
 * plus a vertical bar. No Canvas/Stroke needed.
 */
@Composable
fun PowerGlyph(color: Color, modifier: Modifier = Modifier, strokeWidth: Dp = 3.dp) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = 0.8f,
            modifier = Modifier
                .fillMaxSize()
                .rotate(36f),
            color = color,
            strokeWidth = strokeWidth,
            strokeCap = StrokeCap.Round,
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = strokeWidth / 2)
                .width(strokeWidth)
                .fillMaxHeight(0.34f)
                .clip(RoundedCornerShape(strokeWidth / 2))
                .background(color),
        )
    }
}

/**
 * The mockup's big power switch: large pill track, subtle outer ring,
 * white circular thumb with a dark power glyph, springy toggle animation.
 * NOT the default Material Switch.
 */
@Composable
fun PowerSwitch(
    on: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val knobOffset by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "powerKnob",
    )
    val trackWidth = 128.dp
    val trackHeight = 68.dp
    val thumbSize = 54.dp
    val travel = trackWidth - thumbSize - 14.dp // 7dp inset each side

    // CRASH FIX (v0.3.0): the bouncy spring overshoots below 0 when toggling
    // 1 -> 0, which made `7.dp + travel * knobOffset` negative. Negative
    // padding throws IllegalArgumentException ("Padding must be non-negative")
    // and killed the app on every server-off toggle. Clamp the thumb travel.
    val clampedOffset = knobOffset.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .clip(CircleShape)
            .background(if (on) MsColors.Accent.copy(alpha = 0.22f) else MsColors.SurfaceAlt)
            .border(
                3.dp,
                if (on) MsColors.Accent else MsColors.TextSecondary.copy(alpha = 0.5f),
                CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 7.dp + travel * clampedOffset)
                .size(thumbSize)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PowerGlyph(color = MsColors.Bg, modifier = Modifier.size(26.dp))
        }
    }
}

/** Bare icon button — no background circle, just a tinted glyph. */
@Composable
fun BareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MsColors.TextPrimary,
    enabled: Boolean = true,
) {
    // No ripple (moon 2026-12-17): the M3 icon ripple lingered too
    // long on the 3-dot; iOS buttons just fire.
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else MsColors.TextSecondary.copy(alpha = 0.4f),
        )
    }
}

/**
 * Tap-outside-to-unfocus (moon's 2026-11-06): tapping empty space inside
 * this container clears text-field focus (outline + keyboard go away).
 * Taps on buttons, toggles and the fields themselves are consumed by
 * those children, so they still work normally.
 */
@Composable
fun Modifier.unfocusOnTapOutside(): Modifier {
    val focusManager = LocalFocusManager.current
    return pointerInput(Unit) {
        detectTapGestures(onTap = { focusManager.clearFocus() })
    }
}

/** Sheet content wrapper: title + body, mockup spacing. */
@Composable
fun MsSheetContent(title: String, scrollable: Boolean = false, body: @Composable () -> Unit) {
    // Every bottom sheet gets tap-outside-to-unfocus (moon's 2026-11-06):
    // Fix Metadata search, Add Custom Stream / Subtitle fields, Add
    // Channel ID, Filters — tapping empty sheet space unfocuses.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .unfocusOnTapOutside()
            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MsColors.TextPrimary,
            modifier = Modifier.padding(end = 44.dp),
        )
        body()
    }
}

/** Section label inside forms. */
@Composable
fun MsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MsColors.TextPrimary,
    )
}

/** Lime group header for Settings. */
@Composable
fun MsGroupHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MsColors.Accent,
        modifier = modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/** Key-value stat row used on the Server screen. */
@Composable
fun MsStatBox(label: String, value: String, modifier: Modifier = Modifier) {    MsCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MsColors.TextPrimary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextSecondary,
            )
        }
    }
}

/**
 * Design-system dropdown: SurfaceAlt field, 16dp corners, lime check on the
 * selected option. Used by language pickers, quality pickers, etc.
 */
@Composable
fun MsDropdown(
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    // Measure the bar so the popup menu opens at the same width (moon's
    // request 2026-11-04: dropdown menu same width as the dropdown bar).
    var barWidth by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .onSizeChanged { barWidth = with(density) { it.width.toDp() } }
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1C1C1E))
                .border(
                    1.5.dp,
                    if (expanded) MsColors.Accent else Color.Transparent,
                    RoundedCornerShape(10.dp),
                )
                .clickable { expanded = true }
                .height(40.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MsColors.TextSecondary,
                    )
                }
                Text(
                    text = selected,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (expanded) MsColors.TextPrimary else Color(0xFF98989F),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Open options",
                tint = if (expanded) MsColors.Accent else MsColors.TextSecondary,
            )
        }
        // iOS context menu instead of bottom sheet (moon's request 2026-11-04):
        // popup near the button, like the channel ⋮ menu.
        IosContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            menuWidth = barWidth,
            anchorHeight = 40.dp,
            buttons = options.map { option ->
                IosSheetButton(
                    label = option,
                    onClick = { onSelect(option); expanded = false },
                )
            },
        )
    }
}

/**
 * Sliding-pill segmented control for settings (poster style, anime numbering).
 * Selected pill = accent fill + dark text; unselected = dark fill + gray text.
 *
 * Rebuilt (moon's 2026-11-06): segments are EQUAL widths that fill the track
 * (the old content-sized segments left dead space after short labels like
 * "Absolute"), and the selected pill is one sliding indicator — it RUNS to
 * the new option on tap (spring) instead of appearing there, and you can
 * press-and-drag the pill (or swipe across the control) to switch: on
 * release it snaps to the nearest segment. Labels stay single-line,
 * no-wrap, ellipsized — they can never stack vertically.
 */
@Composable
fun MsSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Indices that can't be picked (rendered greyed, taps ignored) — the
     *  Fanart.tv poster option uses this until a key is saved. */
    disabled: Set<Int> = emptySet(),
) {
    if (options.isEmpty()) return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val padPx = with(density) { 4.dp.toPx() }
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var rowHeightPx by remember { mutableIntStateOf(0) }

    // Equal segments from the track width alone: segment i runs from
    // i * segW to (i + 1) * segW inside the 4dp track padding.
    val segW = if (trackWidthPx > 0) (trackWidthPx - 2 * padPx) / options.size else 0f
    val pillW = (segW - 2 * padPx).coerceAtLeast(0f)
    fun pillX(i: Int) = i.coerceIn(0, options.size - 1) * segW + padPx

    val pillXAnim = remember { Animatable(0f) }
    var pillReady by remember { mutableStateOf(false) }

    // Snap into place on first measure, slide on every change after that.
    // The glide uses the Library tabs' spring (0.9 / 260 — slow and
    // visible, moon's fix 2026-11-11) so the pill moves like the rest
    // of the app instead of snapping.
    LaunchedEffect(selected, segW) {
        if (segW <= 0f) return@LaunchedEffect
        val target = pillX(selected.coerceIn(options.indices))
        if (!pillReady) {
            pillXAnim.snapTo(target)
            pillReady = true
        } else {
            pillXAnim.animateTo(
                target,
                animationSpec = spring(
                    dampingRatio = 0.9f,
                    stiffness = 260f,
                ),
            )
        }
    }

    val slideSpec = spring<Float>(
        dampingRatio = 0.9f,
        stiffness = 260f,
    )
    val dragState = rememberDraggableState { delta ->
        scope.launch {
            pillXAnim.snapTo(
                (pillXAnim.value + delta).coerceIn(pillX(0), pillX(options.size - 1)),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { trackWidthPx = it.width }
            .clip(CircleShape)
            .background(MsColors.SurfaceAlt)
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStopped = {
                    if (segW > 0f) {
                        val center = pillXAnim.value + pillW / 2f
                        val nearest = (center / segW).toInt()
                            .coerceIn(0, options.size - 1)
                        if (nearest != selected && nearest !in disabled) {
                            onSelect(nearest) // LaunchedEffect slides the pill there.
                        } else {
                            pillXAnim.animateTo(pillX(selected), slideSpec)
                        }
                    }
                },
            )
            .padding(4.dp),
    ) {
        // The sliding pill (behind the labels).
        Box(
            modifier = Modifier
                .offset { IntOffset(pillXAnim.value.roundToInt(), 0) }
                .width(with(density) { pillW.toDp() })
                .height(with(density) { rowHeightPx.toDp() })
                .clip(CircleShape)
                .background(MsColors.Accent),
        )
        // Labels on top — equal segments, taps select.
        Row(modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowHeightPx = it.height }) {
            options.forEachIndexed { i, label ->
                val isSel = i == selected
                val isDisabled = i in disabled
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(enabled = !isDisabled) { onSelect(i) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isDisabled -> MsColors.TextSecondary.copy(alpha = 0.45f)
                            isSel -> MsColors.OnAccent
                            else -> MsColors.TextSecondary
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Copy button that morphs into a checkmark on tap: the copy icon pops into a
 * solid accent circle with a dark check + a brief "Copied!" label, then
 * settles back. Replaces the bare toast — the state change IS the feedback.
 */
@Composable
fun CopyMorphButton(
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MsColors.TextSecondary,
    showLabel: Boolean = true,
) {
    var copied by remember { mutableStateOf(false) }
    val pop by animateFloatAsState(
        targetValue = if (copied) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "copyPop",
    )
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1600)
            copied = false
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    onCopy()
                    copied = true
                },
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (copied) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .scale(pop.coerceIn(0.01f, 1.2f))
                    .background(MsColors.Accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Copied",
                    tint = MsColors.OnAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (showLabel) {
                Text(
                    text = "Copied!",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MsColors.Accent,
                )
            }
        } else {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy",
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * Settings action button with a scan lifecycle, in the Channels screen's
 * scan-animation language: idle → scanning (spinner + animated dots, ~2s,
 * not re-tappable) → done (springy accent check, then back to idle).
 * Used for dead-link and duplicate checks.
 * TODO(Phase 3): wire to the real scan jobs; keep the animation language.
 */
@Composable
fun ScanActionButton(
    idleText: String,
    scanningText: String,
    doneToast: String,
    modifier: Modifier = Modifier,
    onScan: (suspend () -> String)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    // Animated ellipsis dots while scanning.
    var dots by remember { mutableIntStateOf(0) }
    LaunchedEffect(scanning) {
        if (scanning) {
            while (true) {
                kotlinx.coroutines.delay(400)
                dots = (dots + 1) % 4
            }
        } else {
            dots = 0
        }
    }

    // Springy pop for the done check, matching the Channels DoneCheck.
    val pop by animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "scanBtnPop",
    )
    LaunchedEffect(done) {
        if (done) {
            kotlinx.coroutines.delay(1800)
            done = false
        }
    }

    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, MsColors.TextSecondary.copy(alpha = 0.55f), CircleShape)
            .clickable(enabled = !scanning) {
                if (!scanning && !done) {
                    scanning = true
                    scope.launch {
                        val result = try {
                            onScan?.invoke() ?: doneToast
                        } catch (e: Exception) {
                            "Failed: ${e.message}"
                        }
                        kotlinx.coroutines.delay(500)
                        scanning = false
                        done = true
                        MsToast.show(result)
                    }
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            scanning -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MsColors.Accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = scanningText + ".".repeat(dots),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MsColors.Accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            done -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .scale(pop.coerceIn(0.01f, 1.2f))
                            .background(MsColors.Accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Done",
                            tint = MsColors.OnAccent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MsColors.Accent,
                    )
                }
            }
            else -> {
                Text(
                    text = idleText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MsColors.Accent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Button for Library Tools that run in [LibraryToolsRunner]'s background
 * scope. Survives screen changes — the button observes the runner's state
 * and shows live progress (moon's fix 2026-11-02).
 */
@Composable
fun BackgroundToolButton(
    toolId: String,
    idleText: String,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val running = LibraryToolsRunner.isToolRunning(toolId)
    val anyRunning = LibraryToolsRunner.isRunning
    val progress = LibraryToolsRunner.progressText

    // Animated ellipsis dots while running.
    var dots by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        if (running) {
            while (true) {
                kotlinx.coroutines.delay(400)
                dots = (dots + 1) % 4
            }
        } else {
            dots = 0
        }
    }

    val label = when {
        running && progress != null -> progress!! + ".".repeat(dots)
        running -> "Working" + ".".repeat(dots)
        else -> idleText
    }

    // iOS style (moon's 2026-11-05): #1C1C1E pill, 14dp radius, Apple spinner when running
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C1C1E))
            .clickable(enabled = !anyRunning) { onStart() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (running) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IosSpinner(
                    modifier = Modifier.size(20.dp),
                    color = MsColors.Accent,
                    size = 16.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MsColors.Accent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MsColors.Accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * iOS-style spinner (UIActivityIndicatorView look) — 12 fading blades.
 * moon's pick 2026-11-04: replaces the Expressive morphing loader.
 */
@Composable
fun IosSpinner(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    size: Dp = 44.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "iosSpinner")
    val head by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "iosHead",
    )
    val radius = size * 0.32f
    val bladeW = size * 0.09f
    val bladeH = size * 0.26f
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        for (i in 0 until 12) {
            val behind = ((head - i) % 12 + 12) % 12 / 12f
            val alpha = 0.12f + 0.88f * (1f - behind)
            val angleRad = Math.toRadians((i * 30).toDouble())
            Box(
                Modifier
                    .offset(
                        x = (kotlin.math.sin(angleRad) * radius.value).dp,
                        y = (-kotlin.math.cos(angleRad) * radius.value).dp,
                    )
                    .rotate(i * 30f)
                    .width(bladeW)
                    .height(bladeH)
                    .clip(RoundedCornerShape(50))
                    .background(color.copy(alpha = alpha)),
            )
        }
    }
}

/**
 * iOS-style grouped card: rounded 14dp, dark fill, thin dividers between rows.
 * moon's iOS rebuild 2026-11-04.
 */
@Composable
fun IosGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C1C1E)),
    ) {
        Column {
            content()
        }
    }
}

/**
 * iOS-style settings row: label left, chevron right, thin divider handled by parent.
 */
@Composable
fun IosNavRow(
    title: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "›",
                fontSize = 22.sp,
                color = Color(0xFF3A3A3C),
                fontWeight = FontWeight.Light,
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp)
                    .height(0.5.dp)
                    .background(Color(0xFF38383A)),
            )
        }
    }
}

/**
 * iOS-style action sheet: bottom sheet with rounded top, full-width options,
 * separate Cancel button. moon's iOS rebuild 2026-11-04.
 */
@Composable
fun IosActionSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    message: String? = null,
    buttons: List<IosSheetButton>,
) {
    // Use Dialog so the sheet escapes parent layout bounds (fixes nested
    // action sheets rendering clipped/ghosting, moon's bug 2026-11-04).
    // Fast iOS slide-up (moon's 2026-11-17): the sheet springs up in
    // ~250ms and the scrim fades in behind it — the M3 bottom sheet's
    // baked-in tween was the slow part, and M3 exposes no animation hook
    // in 1.3.0, so this Dialog sheet is the fast path. No exit animation:
    // the caller removes the sheet from composition on dismiss, so it
    // leaves instantly (the exit specs below only apply if visibility is
    // ever driven off while mounted).
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
        ),
    ) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onDismiss() },
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = 1200f, dampingRatio = 0.9f),
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(200),
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Main options group.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1C1E).copy(alpha = 0.95f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* swallow taps */ },
            ) {
                Column {
                    if (title != null) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF98989F),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
                        )
                    }
                    if (message != null) {
                        Text(
                            text = message,
                            fontSize = 13.sp,
                            color = Color(0xFF98989F),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp, start = 16.dp, end = 16.dp),
                        )
                    }
                    buttons.forEachIndexed { i, btn ->
                        if (i > 0 || title != null || message != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(Color(0xFF38383A)),
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clickable { btn.onClick() }
                                .padding(vertical = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = btn.label,
                                fontSize = 17.sp,
                                fontWeight = if (btn.isDestructive) FontWeight.Normal else FontWeight.Normal,
                                color = if (btn.isDestructive) Color(0xFFFF453A) else MsColors.Accent,
                            )
                        }
                    }
                }
            }
            // Cancel button (separate group, iOS style).
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1C1E).copy(alpha = 0.95f))
                    .clickable { onDismiss() }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MsColors.Accent,
                )
            }
        }
        } // sheet AnimatedVisibility
    }
    } // Dialog
}

data class IosSheetButton(
    val label: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
)

/**
 * iOS-style context menu: popup near the anchor, dark translucent,
 * rounded corners, thin dividers. Like iOS UIMenu (moon's request 2026-11-04).
 */
@Composable
fun IosContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    buttons: List<IosSheetButton>,
    menuWidth: Dp? = null,
    popupAlignment: Alignment = Alignment.BottomStart,
    /** Height of the anchor view — popup positions below it (moon's fix 2026-11-05). */
    anchorHeight: Dp? = null,
) {
    // Sharp-corner fix (moon's bug 2026-11-04): M3 1.1.1's DropdownMenu has no
    // shape/containerColor params, so its internal Surface keeps sharp corners
    // behind our rounded background. Using Popup directly with the rounded
    // shape on our own Box — only rounded corners, no sharp edge behind.
    // menuWidth (moon's request 2026-11-04): when set, the popup matches the
    // anchor's width instead of sizing to content.
    // Open/close animation (moon 2026-12-17): scale+fade from the
    // anchor corner instead of popping in suddenly.
    var mounted by remember { mutableStateOf(false) }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
            anim.snapTo(0f)
            anim.animateTo(1f, tween(180))
        } else if (mounted) {
            anim.animateTo(0f, tween(120))
            mounted = false
        }
    }
    if (!mounted) return
    val menuSizing = if (menuWidth != null && menuWidth > 0.dp) {
        Modifier.width(menuWidth)
    } else {
        // Max width prevents full-screen menu (moon's fix 2026-11-05).
        Modifier.widthIn(min = 220.dp, max = 252.dp)
    }
    val density = LocalDensity.current
    // Position BELOW the anchor (moon's fix 2026-11-05): was appearing over the
    // anchor because BottomStart aligns popup's bottom with anchor's bottom.
    // Now: popup's top aligns with anchor's top, offset down by anchor height + gap.
    val belowAlignment = when (popupAlignment) {
        Alignment.BottomEnd -> Alignment.TopEnd
        else -> Alignment.TopStart
    }
    val yOffsetPx = with(density) {
        val ah = (anchorHeight ?: 40.dp).roundToPx()
        ah + 4.dp.roundToPx()
    }
    // Flip above the anchor when there is no room below
    // (moon 2026-12-18: quality dropdown at screen bottom
    // opened downward off-screen instead of above).
    val endAligned = popupAlignment == Alignment.BottomEnd
    val positionProvider = remember(yOffsetPx, endAligned) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val x = if (endAligned) {
                    anchorBounds.right - popupContentSize.width
                } else {
                    anchorBounds.left
                }
                val belowY = anchorBounds.top + yOffsetPx
                val fitsBelow = belowY + popupContentSize.height <= windowSize.height
                val y = if (fitsBelow) {
                    belowY
                } else {
                    (anchorBounds.top - popupContentSize.height - 4)
                        .coerceAtLeast(0)
                }
                return androidx.compose.ui.unit.IntOffset(
                    x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                    y,
                )
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = menuSizing
                .graphicsLayer {
                    val t = anim.value
                    alpha = t
                    scaleX = 0.85f + 0.15f * t
                    scaleY = 0.85f + 0.15f * t
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        if (popupAlignment == Alignment.BottomEnd) 1f else 0f, 0f,
                    )
                }
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1C1C1E).copy(alpha = 0.98f))
                .border(0.5.dp, Color(0xFF38383A), RoundedCornerShape(14.dp)),
        ) {
            androidx.compose.foundation.layout.Column {
                buttons.forEachIndexed { index, button ->
                    if (index > 0) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color(0xFF38383A))
                                .padding(horizontal = 16.dp),
                        )
                    }
                    // Compact row (moon 2026-12-17): DropdownMenuItem
                    // padded too tall; 44dp rows, tight icon gap.
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { button.onClick(); onDismissRequest() }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(
                            text = button.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (button.isDestructive) Color(0xFFFF453A) else Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        button.icon?.let { icon ->
                            androidx.compose.foundation.layout.Spacer(
                                Modifier.width(8.dp)
                            )
                            androidx.compose.material3.Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (button.isDestructive) Color(0xFFFF453A)
                                    else Color(0xFF98989F),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS-style bottom sheet wrapper: grabber handle, rounded top, dark fill.
 * moon's iOS rebuild 2026-11-04. Wraps M3 ModalBottomSheet.
 *
 * Dismiss (moon's 2026-11-21): the sheet closes ONLY by dragging the top
 * bar down — scrolling the content never closes it. Drags can never hide
 * the sheet (confirmValueChange vetoes Hidden); the handle's own drag
 * detector is the one path that may hide it, via the allowHide flag.
 * Tapping outside the sheet and the back button still close it.
 */
@Composable
fun IosBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Custom sheet (moon 2026-12-17): M3 ModalBottomSheet animation
    // is baked in and felt slow/jumpy. Same look, our own fast spring
    // slide-up, scrim fade, grabber drag that follows the finger.
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var sheetHeightPx by remember { mutableStateOf(0f) }
    // 1 = fully below screen, 0 = open. Fraction of sheet height so
    // the first frame never depends on a measured size (0.15.195 bug:
    // sheet stayed off-screen, only the dialog dim showed).
    val slide = remember { Animatable(1f) }
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            slide.animateTo(1f, tween(220))
            onDismissRequest()
        }
    }
    LaunchedEffect(Unit) {
        slide.animateTo(
            0f,
            spring(dampingRatio = 0.9f, stiffness = 700f),
        )
    }
    val scrimAlpha = (1f - slide.value).coerceIn(0f, 1f) * 0.55f
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { close() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            // Let the dialog window resize for the keyboard so the
            // sheet sits above it instead of stretching full height
            // with a dead gap (moon 2026-12-17 Add Subtitle video).
            decorFitsSystemWindows = true,
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { close() },
            )
            val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
            Column(
                modifier = modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        translationY = slide.value * size.height
                    }
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(Color(0xFF1B1F27))
                    .navigationBarsPadding(),
            ) {
                // Grabber strip: drag down follows the finger, past
                // 100dp closes, short drag springs back.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        val h = sheetHeightPx.coerceAtLeast(1f)
                                        slide.snapTo(
                                            (slide.value + dragAmount / h)
                                                .coerceIn(0f, 1f),
                                        )
                                    }
                                },
                                onDragEnd = {
                                    val threshold = with(density) { 100.dp.toPx() }
                                    if (slide.value * sheetHeightPx > threshold) {
                                        close()
                                    } else {
                                        scope.launch {
                                            slide.animateTo(
                                                0f,
                                                spring(
                                                    dampingRatio = 0.9f,
                                                    stiffness = 700f,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { slide.animateTo(0f) }
                                },
                            )
                        },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF48484A)),
                    )
                }
                Box(Modifier.fillMaxWidth()) {
                    content()
                    Surface(
                        onClick = { close() },
                        shape = CircleShape,
                        color = Color(0xFF2A303B),
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.TopEnd)
                            .padding(end = 16.dp, top = 2.dp)
                            .size(32.dp),
                    ) {
                        Box(
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color(0xFFDBE4EF),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS-style centered dialog (UIAlertController alert style): rounded 14dp,
 * title + message + stacked buttons. For forms, put fields in `content`.
 * moon's iOS rebuild 2026-11-04.
 */
@Composable
fun IosDialog(
    onDismiss: () -> Unit,
    title: String,
    buttons: List<IosSheetButton>,
    modifier: Modifier = Modifier,
    content: @Composable (() -> Unit)? = null,
) {
    // Use Dialog so it escapes parent layout bounds (same fix as IosActionSheet).
    // The card tap below also clears text-field focus (moon's 2026-11-06):
    // e.g. the Set Episode dialog's Season/Episode fields unfocus when
    // tapping empty card space. Taps on the fields/buttons themselves are
    // consumed by those children, so they still work normally.
    val focusManager = LocalFocusManager.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
        ),
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier
                .padding(horizontal = 32.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1C1C1E).copy(alpha = 0.98f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { focusManager.clearFocus() },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp),
                )
                if (content != null) {
                    Box(Modifier.padding(16.dp)) { content() }
                }
                buttons.forEach { btn ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(Color(0xFF38383A)),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clickable { btn.onClick() }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = btn.label,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            color = if (btn.isDestructive) Color(0xFFFF453A) else MsColors.Accent,
                        )
                    }
                }
                // Bottom padding for last button.
                Spacer(Modifier.height(4.dp))
            }
        }
    }
    } // Dialog
}
