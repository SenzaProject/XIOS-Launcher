package com.senzaproject.xios

import com.senzaproject.xios.ui.home.dockIndexFor
import com.senzaproject.xios.ui.home.dockSlotCenterX
import com.senzaproject.xios.ui.library.libraryPreview
import org.junit.Assert.assertEquals
import org.junit.Test

class DockAndLibraryTest {
    // Dock selebar 400 dengan padding 20: 4 slot x 90.
    private val left = 10f
    private val pad = 20f
    private val slot = 90f

    @Test
    fun threeIconsAreCenteredInFourSlotDock() {
        val c0 = dockSlotCenterX(left, pad, slot, 0, 3)
        val c1 = dockSlotCenterX(left, pad, slot, 1, 3)
        val c2 = dockSlotCenterX(left, pad, slot, 2, 3)
        val dockCenter = left + pad + slot * 2f
        assertEquals(dockCenter, c1, 0.001f)
        assertEquals(c1 - c0, c2 - c1, 0.001f)
    }

    @Test
    fun fullDockUsesEverySlot() {
        assertEquals(left + pad + slot * 0.5f, dockSlotCenterX(left, pad, slot, 0, 4), 0.001f)
        assertEquals(left + pad + slot * 3.5f, dockSlotCenterX(left, pad, slot, 3, 4), 0.001f)
    }

    @Test
    fun indexAtMapsBackToCenteredSlots() {
        for (count in 1..4) {
            for (i in 0 until count) {
                val x = dockSlotCenterX(left, pad, slot, i, count)
                assertEquals(i, dockIndexFor(x, left, pad, slot, count))
            }
        }
        // di luar grup: dibatasi
        assertEquals(0, dockIndexFor(-50f, left, pad, slot, 3))
        assertEquals(2, dockIndexFor(900f, left, pad, slot, 3))
    }

    @Test
    fun libraryQuadrantOrder() {
        assertEquals(0, libraryPreview(0).full)
        assertEquals(1, libraryPreview(1).full)
        assertEquals(4, libraryPreview(4).full)
        assertEquals(0, libraryPreview(4).mini)
        assertEquals(3, libraryPreview(5).full)
        assertEquals(2, libraryPreview(5).mini)
        assertEquals(4, libraryPreview(40).mini)
    }
}
