// The switch outline against heights measured from the supplied reference in Chrome.
package abode

import abode.home.Goo
import org.junit.Assert.*
import org.junit.Test

class GooTest {
    private fun heights(circles: Float, bridge: Float) =
        FloatArray(293).also { out ->
            Goo.shape(circles, bridge)
            for (x in out.indices) out[x] = Goo.height(x.toFloat())
        }

    @Test
    fun restingThumbIsACircleInsideTheTrack() {
        val off = heights(0f, 0f)
        assertEquals(57.5f, off[71], 1f)
        assertEquals(0f, off[10], 0f)
        assertEquals(0f, off[140], 0f)
        assertTrue(off.all { it < 71f })
    }

    @Test
    fun onIsTheMirrorOfOff() {
        val off = heights(0f, 0f)
        val on = heights(1f, 1f)
        for (x in 0..292) assertEquals(off[x], on[292 - x], .2f)
    }

    @Test
    fun thumbStretchesAcrossTheWaistWithoutBreaking() {
        for (i in 1..19) {
            val h = heights(i / 20f, i / 20f)
            val filled = h.indices.filter { h[it] > 0f }
            assertTrue("Empty at $i", filled.size > 90)
            assertEquals("Split at $i", filled.last() - filled.first() + 1, filled.size)
        }
        assertTrue(heights(.5f, .5f).max() < 40f)
    }
}
