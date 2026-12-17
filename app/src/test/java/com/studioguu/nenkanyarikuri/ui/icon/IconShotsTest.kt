package com.studioguu.nenkanyarikuri.ui.icon

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.github.takahirom.roborazzi.captureRoboImage
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.theme.SerifFamily
import java.io.File
import kotlin.math.abs
import kotlin.math.pow
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the icon from its vector drawables (the real files the app uses) and writes the pictures of
 * docs/デザイン.md, "アイコン". Written only when asked for (Roborazzi does nothing in an ordinary run):
 *
 *     ./gradlew recordRoborazziDebug --tests "*IconShotsTest" --console=plain
 *
 * The indigo version of the store images (for the "gold or indigo" test in the store listing) is
 * written only with ICON_INDIGO=1 in the environment, to docs/store/indigo/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class IconShotsTest {
    @get:Rule
    val compose = createComposeRule()

    /** Unit tests run in app/. */
    private val shots = File("../docs/images/icon")
    private val store = File("../docs/store")

    private val ground = Color(0xFF0F1013)
    private val gold = Color(0xFFCDB37E)
    private val indigo = Color(0xFF8F9CF2)
    private val text = Color(0xFFEDEAE3)
    private val textSub = Color(0xFFA3A098)

    private fun shot(tag: String, file: File) {
        compose.waitForIdle()
        file.parentFile?.mkdirs()
        compose.onNodeWithTag(tag).captureRoboImage(file.path)
    }

    /** Turns [gold] into [to], and leaves the ground colour as it is: every other colour is in between (a linear map). */
    private fun recolour(to: Color): ColorFilter {
        fun channel(g: Float, t: Float, base: Float): Pair<Float, Float> {
            val scale = (t - base) / (g - base)
            return scale to base * (1 - scale)
        }
        val (rs, ro) = channel(gold.red, to.red, ground.red)
        val (gs, go) = channel(gold.green, to.green, ground.green)
        val (bs, bo) = channel(gold.blue, to.blue, ground.blue)
        return ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    rs, 0f, 0f, 0f, ro * 255f,
                    0f, gs, 0f, 0f, go * 255f,
                    0f, 0f, bs, 0f, bo * 255f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    /** The shapes a launcher cuts an icon into. */
    private val squircle = object : Shape {
        override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline {
            // A superellipse |x|^5 + |y|^5 = r^5, the "rounded square" of many launchers.
            val path = Path()
            val r = (size.width / 2).toDouble()
            val steps = 180
            for (i in 0..steps) {
                val t = 2 * Math.PI * i / steps
                val c = Math.cos(t)
                val s = Math.sin(t)
                val x = (r + r * Math.signum(c) * abs(c).pow(2.0 / 5.0)).toFloat()
                val y = (r + r * Math.signum(s) * abs(s).pow(2.0 / 5.0)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return Outline.Generic(path)
        }
    }
    private val teardrop = RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 50, bottomEndPercent = 8)

    /**
     * The icon as a launcher shows it: the 108dp canvas, cut to a [shape] of [visible] dp (72dp on a device).
     * The canvas is bigger than what is shown, so the drawing is laid out larger than [visible] and clipped.
     */
    @Composable
    private fun Icon(
        visible: Dp,
        shape: Shape,
        drawing: Int = R.drawable.ic_launcher_foreground,
        filter: ColorFilter? = null,
        background: Color = ground,
        tint: Color? = null,
    ) {
        Box(Modifier.size(visible).clip(shape).background(background), contentAlignment = Alignment.Center) {
            Image(
                ImageVectorOf(drawing),
                contentDescription = null,
                modifier = Modifier.requiredSize(visible * 1.5f),
                colorFilter = if (tint != null) ColorFilter.tint(tint) else filter,
            )
        }
    }

    @Composable
    private fun ImageVectorOf(id: Int) = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id)

    private val backdrop = Color(0xFFE4E0D7)

    private fun cutOut(name: String, shape: Shape) {
        compose.setContent {
            Box(Modifier.testTag("shot").size(108.dp).background(backdrop), contentAlignment = Alignment.Center) {
                Icon(72.dp, shape)
            }
        }
        shot("shot", File(shots, "$name.png"))
    }

    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun circle() = cutOut("icon-circle", CircleShape)

    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun squircle() = cutOut("icon-squircle", squircle)

    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun teardrop() = cutOut("icon-teardrop", teardrop)

    /** The home screen size: a 48dp icon at xxhdpi (144px), the drawing as it is in the launcher. */
    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun homeScreenSize() {
        compose.setContent {
            Box(Modifier.testTag("shot").size(48.dp).background(backdrop)) { Icon(48.dp, CircleShape) }
        }
        shot("shot", File(shots, "icon-48dp.png"))
    }

    private fun mono(name: String, background: Color, glyph: Color) {
        compose.setContent {
            Box(Modifier.testTag("shot").size(108.dp).background(backdrop), contentAlignment = Alignment.Center) {
                Icon(72.dp, CircleShape, drawing = R.drawable.ic_launcher_monochrome, background = background, tint = glyph)
            }
        }
        shot("shot", File(shots, "$name.png"))
    }

    /** The themed icon, as a device with a light and a dark theme tints it. */
    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun themedLight() = mono("icon-mono-light", Color(0xFFDCE3F9), Color(0xFF1A2233))

    @Test
    @Config(qualifiers = "w300dp-h300dp-xxhdpi")
    fun themedDark() = mono("icon-mono-dark", Color(0xFF2B3040), Color(0xFFC6D4FF))

    /**
     * The splash screen as it is drawn: the ground colour, the icon alone on a 288dp canvas in the middle. (The
     * system's own splash cannot run here; this is the same drawable on the same ground.)
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun splashDark() {
        compose.setContent {
            Box(Modifier.testTag("shot").fillMaxSize().background(colorResource(R.color.ic_launcher_background)), contentAlignment = Alignment.Center) {
                Image(ImageVectorOf(R.drawable.ic_splash_icon), contentDescription = null, modifier = Modifier.size(288.dp))
            }
        }
        shot("shot", File(shots, "splash-dark.png"))
    }

    // ---- The store images, at one pixel to the dp (mdpi). ----

    @Composable
    private fun StoreIcon(size: Dp, filter: ColorFilter?) {
        // The part a launcher shows (72 of the 108dp), up to the full square.
        Box(Modifier.testTag("shot").size(size).background(ground), contentAlignment = Alignment.Center) {
            Image(ImageVectorOf(R.drawable.ic_splash_icon), contentDescription = null, modifier = Modifier.requiredSize(size * 1.5f), colorFilter = filter)
        }
    }

    @Composable
    private fun FeatureGraphic(filter: ColorFilter?) {
        Box(Modifier.testTag("shot").size(width = 1024.dp, height = 500.dp).background(ground)) {
            Row(Modifier.fillMaxSize().padding(start = 70.dp), verticalAlignment = Alignment.CenterVertically) {
                // The drawing is about 330px tall; the canvas round it is transparent.
                Box(Modifier.size(300.dp).offset(y = 22.dp), contentAlignment = Alignment.Center) {
                    Image(ImageVectorOf(R.drawable.ic_splash_icon), contentDescription = null, modifier = Modifier.requiredSize(650.dp), colorFilter = filter)
                }
                Column(Modifier.padding(start = 50.dp)) {
                    Text(
                        "年間やりくり帳",
                        style = TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Medium, fontSize = 68.sp, letterSpacing = 0.04.em),
                        color = text,
                    )
                    Text(
                        "お金を袋分けして、1年の計画と実績を管理",
                        style = TextStyle(fontSize = 22.sp, letterSpacing = 0.04.em),
                        color = textSub,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w640dp-h640dp-mdpi")
    fun storeIcon() {
        compose.setContent { StoreIcon(512.dp, null) }
        shot("shot", File(store, "icon-512.png"))
    }

    @Test
    @Config(qualifiers = "w1100dp-h600dp-mdpi")
    fun featureGraphic() {
        compose.setContent { FeatureGraphic(null) }
        shot("shot", File(store, "feature-graphic.png"))
    }

    @Test
    @Config(qualifiers = "w640dp-h640dp-mdpi")
    fun storeIconIndigo() {
        assumeTrue(System.getenv("ICON_INDIGO") == "1")
        compose.setContent { StoreIcon(512.dp, recolour(indigo)) }
        shot("shot", File(store, "indigo/icon-512.png"))
    }

    @Test
    @Config(qualifiers = "w1100dp-h600dp-mdpi")
    fun featureGraphicIndigo() {
        assumeTrue(System.getenv("ICON_INDIGO") == "1")
        compose.setContent { FeatureGraphic(recolour(indigo)) }
        shot("shot", File(store, "indigo/feature-graphic.png"))
    }

    // ---- The white-ground trial (debug builds only; docs/デザイン.md, "アイコン"). ----

    private val white = Color(0xFFFFFFFF)

    @Composable
    private fun WhiteIcon(visible: Dp, shape: Shape) =
        Icon(visible, shape, drawing = R.drawable.ic_launcher_foreground_white, background = white)

    /** Dark and white side by side in the three launcher shapes, on a light and on a dark wallpaper, and at the home screen size. */
    @Test
    @Config(qualifiers = "w700dp-h400dp-xxhdpi")
    fun whiteCompare() {
        val shapes = listOf(CircleShape, squircle, teardrop)
        compose.setContent {
            Column(Modifier.testTag("shot").size(width = 700.dp, height = 330.dp)) {
                for (wall in listOf(backdrop, Color(0xFF22242A))) {
                    Row(Modifier.size(width = 700.dp, height = 140.dp).background(wall), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.padding(start = 14.dp)) { Row { shapes.forEach { Box(Modifier.padding(end = 14.dp)) { Icon(72.dp, it) } } } }
                        Box(Modifier.padding(start = 14.dp)) { Row { shapes.forEach { Box(Modifier.padding(end = 14.dp)) { WhiteIcon(72.dp, it) } } } }
                    }
                }
                Row(Modifier.size(width = 700.dp, height = 50.dp).background(backdrop), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.padding(start = 14.dp)) { Icon(48.dp, CircleShape) }
                    Box(Modifier.padding(start = 14.dp)) { WhiteIcon(48.dp, CircleShape) }
                }
            }
        }
        shot("shot", File(shots, "icon-white-compare.png"))
    }

    @Test
    @Config(qualifiers = "w640dp-h640dp-mdpi")
    fun storeIconWhite() {
        compose.setContent {
            Box(Modifier.testTag("shot").size(512.dp).background(white), contentAlignment = Alignment.Center) {
                Image(ImageVectorOf(R.drawable.ic_launcher_foreground_white), contentDescription = null, modifier = Modifier.requiredSize(768.dp))
            }
        }
        shot("shot", File(store, "icon-512-white.png"))
    }
}
