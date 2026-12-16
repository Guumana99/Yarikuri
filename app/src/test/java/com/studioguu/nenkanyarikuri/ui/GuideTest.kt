package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.ui.guide.GUIDE_PAGER_TAG
import com.studioguu.nenkanyarikuri.ui.guide.GUIDE_THEMES
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The guide: where it opens from, its list and its pages. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class GuideTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val settings = SettingsRepository(db)

    private fun start() {
        val registry = RegistryRepository(db)
        val testData = TestData(context, db)
        val app = AppViewModel(settings)
        val viewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, AmountRepository(db))
        compose.setContent { YarikuriTheme { AppRoot(app, viewModel, ledger, testData.viewModel) } }
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun back() = compose.onNodeWithContentDescription("戻る").performClick()

    @Test
    fun theImagesAreNamedApartAndEveryThemeHasTwoToFourPages() {
        assertEquals(7, GUIDE_THEMES.size)
        assertTrue(GUIDE_THEMES.all { it.pages.size in 2..4 })
        val names = GUIDE_THEMES.flatMap { theme -> theme.pages.map { it.image } }
        assertEquals(names.size, names.distinct().size)
    }

    @Test
    fun theFirstSetupLeadsToTheGuideAndBack() {
        start()
        // The way in is the text button at the top of the first setup.
        waitFor("使い方")
        compose.onNodeWithText("使い方").performClick()
        waitFor("1. このアプリの考え方")
        back()
        waitFor("初回の設定")
    }

    @Test
    fun theHomeButtonOpensTheListAndAThemeTurnsToItsLastPage() {
        runBlocking { settings.setOnboardingDone() }
        start()
        waitFor("カテゴリごと")
        compose.onNodeWithContentDescription("使い方").performClick()
        waitFor("1. このアプリの考え方")
        compose.onNodeWithText("1. このアプリの考え方").performClick()
        // The picture of the page (its description is the name of the screen).
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("画像：ホームの画面").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("2ページ中の1ページ目").assertExists()
        compose.onNodeWithTag(GUIDE_PAGER_TAG).performScrollToIndex(1)
        waitFor("一覧に戻る")
        compose.onNodeWithContentDescription("2ページ中の2ページ目").assertExists()
        compose.onNodeWithText("一覧に戻る").performScrollTo().performClick()
        waitFor("7. Excel と CSV")
        back()
        waitFor("カテゴリごと")
    }

    @Test
    fun theSettingsSupportGroupOpensTheGuide() {
        runBlocking { settings.setOnboardingDone() }
        start()
        waitFor("カテゴリごと")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("サポート")
        compose.onNodeWithText("使い方").performScrollTo().performClick()
        waitFor("1. このアプリの考え方")
        back()
        waitFor("サポート")
    }

    /** Every page has its picture in assets/guide: a WebP file of a sensible size. */
    @Test
    fun everyPageHasItsPicture() {
        GUIDE_THEMES.flatMap { it.pages }.forEach { page ->
            val bytes = context.assets.open("guide/${page.image}").use { it.readBytes() }
            assertTrue("${page.image} is not a WebP file", String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WEBP")
            assertTrue("${page.image} is too big (${bytes.size} bytes)", bytes.size < 120_000)
        }
    }
}
