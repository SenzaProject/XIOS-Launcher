package com.senzaproject.xios.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/** Saturasi backdrop +20% supaya warna wallpaper terlihat \"hidup\" di balik kaca. */
private val BackdropSaturation: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.2f) })

/**
 * Satu-satunya komponen efek Liquid Glass iOS 27. Lapisan (dari bawah ke atas):
 * backdrop blur bersama (+20% saturasi) -> refraksi tepi (backdrop 1.04x pada cincin tepi) -> tint
 * -> kilau -> specular diagonal kiri-atas -> bayangan dalam tepi bawah -> garis tepi gradien 1dp,
 * dengan bayangan luar lembut. Tanpa blur (low-end / hemat daya / dimatikan) jatuh ke gradien
 * semi-transparan dengan tepi dan sorotan yang sama.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Float = 1f,
    elevation: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val look = LocalLook.current
    val backdrop = LocalBackdrop.current
    var pos by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .onGloballyPositioned { pos = it.positionInRoot() }
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val minDim = min(w, h)
                val ringInset = minDim * 0.10f
                val innerRadius = max(0f, min(minDim * 0.5f - ringInset, minDim * 0.34f))
                val ring = Path().apply {
                    if (w > ringInset * 2f && h > ringInset * 2f) {
                        addRoundRect(
                            RoundRect(ringInset, ringInset, w - ringInset, h - ringInset, CornerRadius(innerRadius))
                        )
                    }
                }
                val specular = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.50f),
                    0.40f to Color.Transparent,
                    1f to Color.Transparent,
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
                val gloss = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = (0.14f * tint).coerceIn(0f, 0.4f)), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.6f
                )
                val innerShadowH = 6.dp.toPx()
                val innerShadow = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f)),
                    startY = h - innerShadowH,
                    endY = h
                )
                val useBackdrop = look.blurOn && backdrop != null
                val tintBase = if (look.dark) 0.12f else 0.28f
                val fallback = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f))
                )

                onDrawBehind {
                    if (useBackdrop && backdrop != null) {
                        drawBackdropRegion(backdrop, pos, BackdropSaturation)
                        // Refraksi tepi: backdrop sedikit diperbesar hanya di cincin tepi.
                        if (!ring.isEmpty) {
                            clipPath(ring, clipOp = ClipOp.Difference) {
                                scale(1.04f, pivot = center) {
                                    drawBackdropRegion(backdrop, pos, BackdropSaturation, alpha = 0.55f)
                                }
                            }
                        }
                    } else {
                        drawRect(Color.Black.copy(alpha = 0.26f))
                        drawRect(fallback)
                    }
                    if (look.wallpaperBright) drawRect(Color.Black.copy(alpha = 0.18f))
                    drawRect(Color.White.copy(alpha = (tintBase * tint).coerceIn(0f, 0.7f)))
                    drawRect(gloss)
                    drawRect(specular)
                    drawRect(
                        innerShadow,
                        topLeft = Offset(0f, h - innerShadowH),
                        size = Size(w, innerShadowH)
                    )
                }
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.60f), Color.White.copy(alpha = 0.12f))
                ),
                shape
            ),
        content = content
    )
}

/**
 * Latar layar penuh dari backdrop wallpaper yang di-blur + scrim (hitam 35% tema gelap,
 * putih 55% tema terang). Opak: konten di belakangnya tidak tembus.
 */
@Composable
fun BackdropFill(modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val backdrop = LocalBackdrop.current
    var pos by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .onGloballyPositioned { pos = it.positionInRoot() }
            .drawBehind {
                if (backdrop != null) {
                    drawBackdropRegion(backdrop, pos, BackdropSaturation)
                } else {
                    drawRect(if (look.dark) Color(0xFF101319) else Color(0xFFE9ECF2))
                }
                drawRect(if (look.dark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f))
            }
    )
}

private fun DrawScope.drawBackdropRegion(b: Backdrop, pos: Offset, filter: ColorFilter?, alpha: Float = 1f) {
    val img = b.image
    val kx = img.width / b.virtualW
    val ky = img.height / b.virtualH
    val sx = ((pos.x - b.dx()) * kx).toInt().coerceIn(0, max(0, img.width - 1))
    val sy = ((pos.y + b.offsetY) * ky).toInt().coerceIn(0, max(0, img.height - 1))
    val sw = (size.width * kx).toInt().coerceIn(1, img.width - sx)
    val sh = (size.height * ky).toInt().coerceIn(1, img.height - sy)
    drawImage(
        image = img,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(sw, sh),
        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
        alpha = alpha,
        colorFilter = filter,
        filterQuality = FilterQuality.Medium
    )
}
