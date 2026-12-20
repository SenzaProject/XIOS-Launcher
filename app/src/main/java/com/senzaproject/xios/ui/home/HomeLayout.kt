package com.senzaproject.xios.ui.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.senzaproject.xios.core.data.DOCK_SIZE
import com.senzaproject.xios.core.data.XiosSettings
import com.senzaproject.xios.core.model.HomeItem
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Geometri grid, dock, dan indikator. Rendering dan hit-test memakai angka yang sama. */
class GridMetrics(
    val width: Float,
    val height: Float,
    val cols: Int,
    val rows: Int,
    val gridLeft: Float,
    val gridTop: Float,
    val cellW: Float,
    val cellH: Float,
    val iconPx: Float,
    val labelH: Float,
    val dock: Rect,
    val dockIconPx: Float,
    val indicatorY: Float,
    val topBarBottom: Float,
    val dp: Float
) {
    fun cellRect(col: Int, row: Int) =
        Rect(gridLeft + col * cellW, gridTop + row * cellH, gridLeft + (col + 1) * cellW, gridTop + (row + 1) * cellH)

    fun iconRect(col: Int, row: Int): Rect {
        val c = cellRect(col, row)
        val contentH = iconPx + labelH + (if (labelH > 0f) 4f * dp else 0f)
        val top = c.top + (c.height - contentH) / 2f
        val left = c.left + (c.width - iconPx) / 2f
        return Rect(left, top, left + iconPx, top + iconPx)
    }

    fun cellAt(p: Offset): Pair<Int, Int>? {
        val x = p.x - gridLeft
        val y = p.y - gridTop
        if (x < 0f || y < 0f) return null
        val c = (x / cellW).toInt()
        val r = (y / cellH).toInt()
        if (c >= cols || r >= rows) return null
        return c to r
    }

    val dockPad: Float get() = 15f * dp

    /** Lebar satu slot dock; dock selalu 4 slot supaya stabil saat drag. */
    val dockSlotW: Float get() = (dock.width - 2f * dockPad) / DOCK_SIZE

    /** Rect ikon ke-[i] dari [count] ikon; grup ikon dipusatkan di dalam dock 4 slot. */
    fun dockSlotRect(i: Int, count: Int = DOCK_SIZE): Rect {
        val cx = dockSlotCenterX(dock.left, dockPad, dockSlotW, i, count)
        val cy = dock.center.y
        return Rect(cx - dockIconPx / 2f, cy - dockIconPx / 2f, cx + dockIconPx / 2f, cy + dockIconPx / 2f)
    }

    /** Indeks ikon dock di bawah [p] (dibatasi ke 0..count-1). */
    fun dockIndexAt(p: Offset, count: Int = DOCK_SIZE): Int =
        dockIndexFor(p.x, dock.left, dockPad, dockSlotW, count)

    /** Sama seperti [dockIndexAt] tetapi null bila [p] berada di luar grup ikon. */
    fun dockHitIndex(p: Offset, count: Int): Int? {
        if (count <= 0) return null
        val first = dockSlotCenterX(dock.left, dockPad, dockSlotW, 0, count) - dockSlotW / 2f
        val x = p.x - first
        if (x < 0f || x >= dockSlotW * count) return null
        return dockIndexFor(p.x, dock.left, dockPad, dockSlotW, count)
    }
}

/** Pusat-X ikon ke-[index] dari [count] ikon dalam dock [slots] slot, grup dipusatkan. */
fun dockSlotCenterX(left: Float, pad: Float, slotW: Float, index: Int, count: Int, slots: Int = DOCK_SIZE): Float {
    val startSlot = (slots - count.coerceIn(0, slots)) / 2f
    return left + pad + slotW * (startSlot + index + 0.5f)
}

/** Indeks ikon dock untuk posisi [x] (0..count-1), dengan grup ikon dipusatkan. */
fun dockIndexFor(x: Float, left: Float, pad: Float, slotW: Float, count: Int, slots: Int = DOCK_SIZE): Int {
    if (count <= 0 || slotW <= 0f) return 0
    val startSlot = (slots - count.coerceIn(0, slots)) / 2f
    val raw = floor((x - left - pad) / slotW - startSlot).toInt()
    return raw.coerceIn(0, count - 1)
}

fun computeMetrics(
    width: Float,
    height: Float,
    topInset: Float,
    bottomInset: Float,
    dp: Float,
    s: XiosSettings
): GridMetrics {
    // Margin samping iOS: ~27pt dari 393pt (6,87% lebar); ikon ~60pt di sel ~84,75pt (4 kolom),
    // jadi proporsi dihitung dari lebar layar, bukan dp tetap.
    val side = width * 0.0687f
    val cols = s.gridCols
    val rows = s.gridRows
    val cellW = (width - 2f * side) / cols
    val baseIcon = min(cellW * 0.708f * s.iconScale, 84f * dp)

    // Dock: kapsul 4 slot terpusat, tinggi = ikon + 2x14dp, 8dp di atas indikator gestur.
    val dockMargin = 14f * dp
    val dockPad = 15f * dp
    val dockW = min(width - 2f * dockMargin, 4f * cellW + 2f * dockPad)
    val dockH = baseIcon + 28f * dp
    val dockBottom = height - bottomInset - 8f * dp
    val dockLeft = (width - dockW) / 2f
    val dock = Rect(dockLeft, dockBottom - dockH, dockLeft + dockW, dockBottom)

    val indicatorH = 22f * dp
    // Jaga jarak dari status bar / Dynamic Island walau inset dilaporkan kecil.
    val safeTop = max(topInset, 24f * dp)
    val gridTop = safeTop + 46f * dp
    val gridBottom = dock.top - indicatorH - 6f * dp
    val cellH = ((gridBottom - gridTop) / rows).coerceAtLeast(40f * dp)
    val labelH = if (s.showLabels) 15f * dp * s.labelScale else 0f
    val fit = (cellH - labelH - 10f * dp).coerceAtLeast(24f * dp)
    val iconPx = min(baseIcon, fit)
    return GridMetrics(
        width, height, cols, rows, side, gridTop, cellW, cellH, iconPx, labelH,
        dock, baseIcon, dock.top - indicatorH - 2f * dp, safeTop + 46f * dp, dp
    )
}

/** Status drag yang sedang berlangsung. Setiap properti adalah state agar UI bereaksi tepat sasaran. */
@Stable
class DragState(val item: HomeItem, val fromDock: Boolean, val grab: Offset, val originIndex: Int) {
    var pos by mutableStateOf(Offset.Zero)
    var previewIndex by mutableIntStateOf(originIndex)
    var intoDock by mutableStateOf(fromDock)
    var dockIndex by mutableIntStateOf(0)
    var hoverTargetId by mutableStateOf<Long?>(null)
    var folderReady by mutableStateOf(false)
    var edge by mutableIntStateOf(0)
}

internal class LongPressHolder {
    var hit: com.senzaproject.xios.feature.gesture.GestureHit? = null
    var start: Offset = Offset.Zero
}
