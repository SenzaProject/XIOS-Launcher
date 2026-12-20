package com.senzaproject.xios.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.layout
import com.senzaproject.xios.core.apps.IconLoader
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.ui.theme.GlassSurface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.data.BadgeMode
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.ItemType
import com.senzaproject.xios.ui.theme.LocalLook
import com.senzaproject.xios.ui.theme.LocalMotion
import com.senzaproject.xios.ui.theme.LocalSettings
import kotlin.math.PI
import kotlin.math.sin

/** Bentuk squircle iOS untuk bayangan ikon (jalur yang sama dengan topeng bitmap ikon). */
private object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(IconLoader.shapePath(IconShape.SQUIRCLE, size.minDimension).asComposePath())
}

private fun shadowShapeOf(shape: IconShape): Shape = when (shape) {
    IconShape.SQUIRCLE -> SquircleShape
    IconShape.CIRCLE -> CircleShape
    IconShape.ROUNDED, IconShape.ORIGINAL -> RoundedCornerShape(percent = 22)
}

/**
 * Ikon aplikasi dari IconLoader (bitmap berukuran tepat, di-cache). Ukuran tampil ditentukan
 * [modifier]. Dengan [depthShadow], digambar bayangan halus di bawah ikon (blur ~6dp, y 2dp, 20%).
 */
@Composable
fun AppIconImage(app: AppInfo, bitmapPx: Int, modifier: Modifier = Modifier, depthShadow: Boolean = false) {
    val settings = LocalSettings.current
    val accent = LocalLook.current.accent.toArgb()
    val shape = settings.iconShape
    val mode = settings.iconMode
    val px = bitmapPx.coerceAtLeast(8)
    val bitmap by produceState<ImageBitmap?>(
        Graph.icons.peek(app, px, shape, mode, accent), app.key, px, shape, mode, accent
    ) {
        value = Graph.icons.peek(app, px, shape, mode, accent) ?: Graph.icons.load(app, px, shape, mode, accent)
    }
    val base = if (depthShadow) {
        modifier.shadow(
            elevation = 3.dp,
            shape = shadowShapeOf(shape),
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.20f),
            spotColor = Color.Black.copy(alpha = 0.20f)
        )
    } else modifier
    Box(base) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                filterQuality = FilterQuality.Medium
            )
        }
    }
}

/**
 * Ikon folder: material kaca penuh (blur backdrop + tint + sorotan tepi) dengan pratinjau 3x3.
 * Padding ~12%, jarak ~4%, radius ~22% sama dengan ikon aplikasi.
 */
@Composable
fun FolderIcon(apps: List<AppInfo>, sizePx: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(percent = 22)
    val sizeDp = with(density) { sizePx.toDp() }
    val pad = sizeDp * 0.12f
    val gap = sizeDp * 0.04f
    val mini = (sizeDp - pad * 2 - gap * 2) / 3
    val miniPx = with(density) { mini.toPx() }.toInt()
    GlassSurface(
        modifier = modifier.size(sizeDp),
        shape = shape,
        tint = 1.1f,
        elevation = 3.dp
    ) {
        Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0 until 3) {
                        val a = apps.getOrNull(r * 3 + c)
                        Box(Modifier.size(mini)) {
                            if (a != null) AppIconImage(a, miniPx, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

/** Isi ikon (aplikasi atau folder) tanpa label — dipakai di grid, dock, dan bayangan drag. */
@Composable
fun IconBody(item: HomeItem, app: AppInfo?, folderApps: List<AppInfo>, iconPx: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val dp = with(density) { iconPx.toDp() }
    if (item.type == ItemType.FOLDER) {
        FolderIcon(folderApps, iconPx, modifier)
    } else if (app != null) {
        AppIconImage(app, iconPx.toInt(), modifier.size(dp), depthShadow = true)
    }
}

/** Label ikon iOS: Inter Medium 11.5sp, tracking 0, putih dengan bayangan lembut. */
@Composable
fun labelStyle(sizeSp: Float) = LocalTextStyle.current.copy(
    fontSize = sizeSp.sp,
    fontWeight = FontWeight.Medium,
    color = Color.White,
    textAlign = TextAlign.Center,
    letterSpacing = 0.sp,
    shadow = Shadow(Color.Black.copy(alpha = 0.40f), Offset(0f, 1f), 3f)
)

@Composable
fun NotificationBadge(count: Int, mode: BadgeMode, modifier: Modifier = Modifier) {
    val visible = mode != BadgeMode.OFF && count > 0
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = 500f)) + fadeIn(),
        exit = scaleOut() + fadeOut()
    ) {
        if (mode == BadgeMode.DOT) {
            Box(Modifier.size(12.dp).background(Color(0xFFFF3B30), CircleShape).border(1.5.dp, Color.White, CircleShape))
        } else {
            Box(
                Modifier
                    .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                    .background(Color(0xFFFF3B30), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = count.coerceAtMost(99),
                    transitionSpec = {
                        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                    },
                    label = "badgeCount"
                ) { n ->
                    Text(n.toString(), style = labelStyle(12f).copy(fontWeight = FontWeight.Bold, shadow = null))
                }
            }
        }
    }
}

/**
 * Satu sel ikon di grid/dock: ikon, label, badge, tombol hapus (mode edit), efek tekan, jiggle.
 * Semua gestur ditangani di level halaman; di sini hanya tampilan dan semantik aksesibilitas.
 */
@Composable
fun HomeIcon(
    item: HomeItem,
    app: AppInfo?,
    label: String,
    folderApps: List<AppInfo>,
    iconPx: Float,
    cellW: Float,
    cellH: Float,
    labelPx: Float,
    showLabel: Boolean,
    labelScale: Float,
    editing: Boolean,
    clock: State<Float>,
    pressed: Boolean,
    hovered: Boolean,
    hidden: Boolean,
    badge: Int,
    badgeMode: BadgeMode,
    a11yActions: List<CustomAccessibilityAction>,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val motion = LocalMotion.current
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            hovered -> 1.14f
            else -> 1f
        },
        animationSpec = if (pressed) motion.fast<Float>() else motion.bouncy<Float>(),
        label = "iconScale"
    )
    // Amplitudo jiggle naik/turun dengan spring supaya berhenti halus saat keluar mode edit.
    val jiggle = animateFloatAsState(
        targetValue = if (editing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "jiggle"
    )
    val deleteBadge = animateFloatAsState(
        targetValue = if (editing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "deleteBadge"
    )
    val phase = remember(item.id) { ((item.id * 7919L) % 1000L) / 1000f }
    // Periode penuh 0,20-0,28 dtk (0,10-0,14 dtk per sisi), acak per ikon.
    val freq = remember(item.id) { 1f / (0.20f + ((item.id * 104729L) % 80L) / 1000f) }
    val iconDp = with(density) { iconPx.toDp() }
    val bobPx = with(density) { 0.6.dp.toPx() }

    Box(
        modifier
            .size(with(density) { cellW.toDp() }, with(density) { cellH.toDp() })
            .graphicsLayer { alpha = if (hidden) 0f else 1f }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                onClick(label = "Buka") { onActivate(); true }
                customActions = a11yActions
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
                val amp = jiggle.value
                if (amp > 0.001f) {
                    val t = clock.value * freq + phase
                    rotationZ = amp * 2.0f * sin((2.0 * PI * t).toFloat())
                    // Translasi y tidak sefase dengan rotasi.
                    translationY = amp * bobPx * sin((2.0 * PI * (t * 0.93f + 0.31f)).toFloat())
                } else {
                    rotationZ = 0f
                    translationY = 0f
                }
            }
        ) {
            Box(Modifier.size(iconDp)) {
                IconBody(item, app, folderApps, iconPx)
                NotificationBadge(
                    count = badge,
                    mode = badgeMode,
                    modifier = Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp)
                )
                // Badge hapus iOS: lingkaran 24dp #3A3A3C 92%, tanda minus putih 2dp, bayangan 1dp.
                // Muncul/hilang dengan spring (tanpa AnimatedVisibility agar tidak bentrok dengan receiver Column).
                if (deleteBadge.value > 0.01f) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .offset((-8).dp, (-8).dp)
                            .graphicsLayer {
                                val v = deleteBadge.value
                                scaleX = v
                                scaleY = v
                                alpha = v.coerceIn(0f, 1f)
                            }
                            .size(24.dp)
                            .shadow(1.dp, CircleShape, clip = false)
                            .background(Color(0xFF3A3A3C).copy(alpha = 0.92f), CircleShape)
                            .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(width = 11.dp, height = 2.dp).background(Color.White, RoundedCornerShape(1.dp)))
                    }
                }
            }
            if (showLabel && labelPx > 0f) {
                // Kecilkan font hingga 90% sebelum memotong dengan "…" (tidak agresif pada nama pendek).
                var shrink by remember(label, labelScale) { mutableStateOf(false) }
                Text(
                    text = label,
                    style = labelStyle(11.5f * labelScale * (if (shrink) 0.9f else 1f)),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (it.hasVisualOverflow && !shrink) shrink = true },
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(with(density) { (cellW - 2.dp.toPx()).toDp() })
                )
            }
        }
    }
}
