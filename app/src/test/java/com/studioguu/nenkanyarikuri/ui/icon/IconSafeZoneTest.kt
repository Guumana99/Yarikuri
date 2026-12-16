package com.studioguu.nenkanyarikuri.ui.icon

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The drawing of the icon stays inside the safe zone: a circle of 66dp (radius 33) round the centre of the
 * 108dp canvas, so that no launcher shape (circle, squircle, teardrop) cuts into it. The icon files hold plain
 * polygons (M, L, Z), written by tools/make_icon.py; this reads their points. Unit tests run in app/.
 */
class IconSafeZoneTest {
    private val drawable = File("src/main/res/drawable")
    private val debugDrawable = File("src/debug/res/drawable")

    /** The farthest distance of a point of the path from the centre, in dp of a [canvas] dp icon. */
    private fun farthest(name: String, canvas: Double, dir: File = drawable): Double {
        val xml = File(dir, name).readText()
        val data = Regex("""android:pathData="([^"]+)"""").find(xml)!!.groupValues[1]
        val scale = canvas / 108.0
        val points = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""").findAll(data)
            .map { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }.toList()
        assertTrue("$name has points", points.size > 100)
        assertTrue("$name is only M, L and Z", data.all { it in "ML Z,.-0123456789" })
        return points.maxOf { (x, y) -> hypot(x - 54.0, y - 54.0) } * scale
    }

    @Test
    fun theForegroundIsInsideTheSafeCircle() {
        val far = farthest("ic_launcher_foreground.xml", canvas = 108.0)
        assertTrue("the foreground reaches $far dp from the centre", far <= 33.0)
    }

    @Test
    fun theWhiteGroundTrialIsInsideTheSafeCircle() {
        val far = farthest("ic_launcher_foreground_white.xml", canvas = 108.0, dir = debugDrawable)
        assertTrue("the white-ground foreground reaches $far dp from the centre", far <= 33.0)
    }

    @Test
    fun theThemedIconIsInsideTheSafeCircle() {
        val far = farthest("ic_launcher_monochrome.xml", canvas = 108.0)
        assertTrue("the monochrome reaches $far dp from the centre", far <= 33.0)
    }

    /** The splash icon is on a 288dp canvas; the system shows it in a circle of 192dp (radius 96). */
    @Test
    fun theSplashIconIsInsideItsCircle() {
        val far = farthest("ic_splash_icon.xml", canvas = 288.0)
        assertTrue("the splash icon reaches $far dp from the centre", far <= 96.0)
    }
}
