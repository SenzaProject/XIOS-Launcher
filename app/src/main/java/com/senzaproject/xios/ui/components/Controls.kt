@file:OptIn(ExperimentalFoundationApi::class)

package com.senzaproject.xios.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.common.Haptics
import com.senzaproject.xios.ui.theme.GlassSurface
import com.senzaproject.xios.ui.theme.LocalLook
import kotlin.math.roundToInt

/** Klik tanpa ripple (kontrol launcher memakai efek skala, bukan ripple Material). */
@Composable
fun Modifier.plainClickable(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )

/** Area ketuk yang melaporkan batasnya (untuk animasi buka aplikasi) dan mendukung tekan-lama. */
@Composable
fun TapTarget(
    modifier: Modifier = Modifier,
    onLongTap: ((Rect) -> Unit)? = null,
    onTap: (Rect) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onLongTap?.let { handler -> { handler(bounds) } },
                onClick = { onTap(bounds) }
            ),
        content = content
    )
}

/** Kapsul kaca bergaya iOS: tinggi 34dp, padding horizontal 14dp, teks Inter SemiBold 15sp. */
@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Color.White) {
    GlassSurface(
        modifier = modifier.height(34.dp).plainClickable(onClick),
        shape = RoundedCornerShape(50),
        elevation = 4.dp,
        tint = 1.6f
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp).align(Alignment.Center)
        )
    }
}

/** Kapsul kaca berisi tanda "+" (tombol kiri atas mode edit). */
@Composable
fun GlassPlusButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassSurface(
        modifier = modifier.size(width = 44.dp, height = 34.dp).plainClickable(onClick).semantics { role = Role.Button },
        shape = RoundedCornerShape(50),
        elevation = 4.dp,
        tint = 1.6f
    ) {
        Canvas(Modifier.size(16.dp).align(Alignment.Center)) {
            val w = 2.2.dp.toPx()
            val c = size.minDimension / 2f
            drawLine(Color.White, Offset(c, 1f), Offset(c, size.height - 1f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(1f, c), Offset(size.width - 1f, c), strokeWidth = w, cap = StrokeCap.Round)
        }
    }
}

/** Chevron ">" tipis di sisi kanan baris tindakan. */
@Composable
fun Chevron(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 8.dp, height = 13.dp)) {
        val w = 1.8.dp.toPx()
        drawLine(color, Offset(1f, 1f), Offset(size.width - 1f, size.height / 2f), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width - 1f, size.height / 2f), Offset(1f, size.height - 1f), strokeWidth = w, cap = StrokeCap.Round)
    }
}

private val SwitchOn = Color(0xFF34C759)
private val SwitchOff = Color(0x66787880)

/**
 * Switch iOS: track 51x31dp, hijau #34C759 saat aktif, thumb putih 27dp berbayang,
 * pindah dengan spring (damping 0,7) dan haptic ringan.
 */
@Composable
fun IosSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val x by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "switchThumb"
    )
    val track by animateColorAsState(if (checked) SwitchOn else SwitchOff, label = "switchTrack")
    Box(
        modifier
            .size(width = 51.dp, height = 31.dp)
            .background(track, RoundedCornerShape(50))
            .semantics { role = Role.Switch }
            .plainClickable {
                Graph.haptics.perform(view, Haptics.Kind.TICK)
                onChange(!checked)
            }
    ) {
        Box(
            Modifier
                .offset(x = x, y = 2.dp)
                .size(27.dp)
                .shadow(3.dp, CircleShape, clip = false)
                .background(Color.White, CircleShape)
        )
    }
}

/**
 * Slider iOS: track tipis 4dp (bagian kosong transparan), thumb lingkaran putih 28dp berbayang,
 * tanpa garis vertikal. Haptic "tick" ringan saat menyentuh ujung rentang.
 */
@Composable
fun IosSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val look = LocalLook.current
    val view = LocalView.current
    val current = rememberUpdatedState(value)
    val callback = rememberUpdatedState(onChange)
    var widthPx by remember { mutableFloatStateOf(0f) }
    val thumb = 28.dp
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val filled = if (look.dark) Color.White else look.panelText.copy(alpha = 0.80f)
    val empty = if (look.dark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.16f)

    Box(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(range) {
                val thumbR = thumb.toPx() / 2f
                var lastEnd = 0
                fun update(x: Float) {
                    val usable = (size.width - thumbR * 2f).coerceAtLeast(1f)
                    val f = ((x - thumbR) / usable).coerceIn(0f, 1f)
                    val v = range.start + f * (range.endInclusive - range.start)
                    val end = if (f <= 0f) -1 else if (f >= 1f) 1 else 0
                    if (end != 0 && end != lastEnd) Graph.haptics.perform(view, Haptics.Kind.TICK)
                    lastEnd = end
                    if (v != current.value) callback.value.invoke(v)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    lastEnd = 0
                    update(down.position.x)
                    drag(down.id) { change ->
                        update(change.position.x)
                        change.consume()
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val th = 4.dp.toPx()
            val r = thumb.toPx() / 2f
            val cy = size.height / 2f
            val left = r
            val right = size.width - r
            val x = left + (right - left) * frac
            drawRoundRect(empty, Offset(left - r, cy - th / 2f), Size(right - left + r * 2f, th), androidx.compose.ui.geometry.CornerRadius(th / 2f))
            drawRoundRect(filled, Offset(left - r, cy - th / 2f), Size((x - left) + r, th), androidx.compose.ui.geometry.CornerRadius(th / 2f))
        }
        val thumbX = if (widthPx > 0f) ((widthPx - with(androidx.compose.ui.platform.LocalDensity.current) { thumb.toPx() }) * frac) else 0f
        Box(
            Modifier
                .offset { IntOffset(thumbX.roundToInt(), 0) }
                .align(Alignment.CenterStart)
                .size(thumb)
                .shadow(4.dp, CircleShape, clip = false)
                .background(Color.White, CircleShape)
        )
    }
}

/**
 * Segmented control iOS: pill dengan penanda geser (spring) ke opsi terpilih. Semua opsi selalu
 * terlihat penuh (tanpa scroll); label dipendekkan oleh pemanggil bila perlu.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val look = LocalLook.current
    val view = LocalView.current
    val n = options.size.coerceAtLeast(1)
    val trackBg = if (look.dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
    val indicator = if (look.dark) Color.White.copy(alpha = 0.26f) else Color.White
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(trackBg, RoundedCornerShape(17.dp))
            .padding(2.dp)
    ) {
        val segW = maxWidth / n
        val x by animateDpAsState(
            targetValue = segW * selectedIndex.coerceIn(0, n - 1),
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            label = "segIndicator"
        )
        Box(
            Modifier
                .offset(x = x)
                .width(segW)
                .fillMaxSize()
                .shadow(if (look.dark) 0.dp else 2.dp, RoundedCornerShape(15.dp), clip = false)
                .background(indicator, RoundedCornerShape(15.dp))
        )
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .semantics { role = Role.Tab }
                        .plainClickable {
                            if (i != selectedIndex) Graph.haptics.perform(view, Haptics.Kind.TICK)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (i == selectedIndex) FontWeight.SemiBold else FontWeight.Medium,
                        color = look.panelText,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
