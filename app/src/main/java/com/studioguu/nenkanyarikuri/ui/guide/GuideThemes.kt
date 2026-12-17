package com.studioguu.nenkanyarikuri.ui.guide

import androidx.annotation.StringRes
import com.studioguu.nenkanyarikuri.R

/**
 * One page of the guide.
 *
 * @param image the file under assets/guide that is shown once it is put there; until then a grey
 *   frame saying which screen it is to be.
 * @param screen the name of that screen, for the frame.
 */
data class GuidePage(val image: String, @param:StringRes val screen: Int, @param:StringRes val text: Int)

data class GuideTheme(
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    val pages: List<GuidePage>,
)

/** The themes in the order of the list. docs/guide/画像の一覧.md says what each image is to show. */
val GUIDE_THEMES: List<GuideTheme> = listOf(
    GuideTheme(
        R.string.guide_concept,
        R.string.guide_concept_summary,
        listOf(
            GuidePage("01_concept_1.webp", R.string.guide_screen_home, R.string.guide_concept_1),
            GuidePage("01_concept_2.webp", R.string.guide_screen_home, R.string.guide_concept_2),
        ),
    ),
    GuideTheme(
        R.string.guide_start,
        R.string.guide_start_summary,
        listOf(
            GuidePage("02_start_1.webp", R.string.guide_screen_period, R.string.guide_start_1),
            GuidePage("02_start_2.webp", R.string.guide_screen_accounts, R.string.guide_start_2),
            GuidePage("02_start_3.webp", R.string.guide_screen_item_add, R.string.guide_start_3),
        ),
    ),
    GuideTheme(
        R.string.guide_plan,
        R.string.guide_plan_summary,
        listOf(
            GuidePage("03_plan_1.webp", R.string.guide_screen_year, R.string.guide_plan_1),
            GuidePage("03_plan_2.webp", R.string.guide_screen_plan_edit, R.string.guide_plan_2),
            GuidePage("03_plan_3.webp", R.string.guide_screen_item_add, R.string.guide_plan_3),
            GuidePage("03_plan_4.webp", R.string.guide_screen_copy, R.string.guide_plan_4),
        ),
    ),
    GuideTheme(
        R.string.guide_actual,
        R.string.guide_actual_summary,
        listOf(
            GuidePage("04_actual_1.webp", R.string.guide_screen_actual, R.string.guide_actual_1),
            GuidePage("04_actual_2.webp", R.string.guide_screen_actual, R.string.guide_actual_2),
            GuidePage("04_actual_3.webp", R.string.guide_screen_actual, R.string.guide_actual_3),
        ),
    ),
    GuideTheme(
        R.string.guide_compare,
        R.string.guide_compare_summary,
        listOf(
            GuidePage("05_compare_1.webp", R.string.guide_screen_compare, R.string.guide_compare_1),
            GuidePage("05_compare_2.webp", R.string.guide_screen_compare, R.string.guide_compare_2),
            GuidePage("05_compare_3.webp", R.string.guide_screen_compare, R.string.guide_compare_3),
        ),
    ),
    GuideTheme(
        R.string.guide_card,
        R.string.guide_card_summary,
        listOf(
            GuidePage("06_card_1.webp", R.string.guide_screen_settings, R.string.guide_card_1),
            GuidePage("06_card_2.webp", R.string.guide_screen_item_edit, R.string.guide_card_2),
            GuidePage("06_card_3.webp", R.string.guide_screen_home, R.string.guide_card_3),
        ),
    ),
    GuideTheme(
        R.string.guide_csv,
        R.string.guide_csv_summary,
        listOf(
            GuidePage("07_csv_1.webp", R.string.guide_screen_export, R.string.guide_csv_1),
            GuidePage("07_csv_2.webp", R.string.guide_screen_import, R.string.guide_csv_2),
            GuidePage("07_csv_3.webp", R.string.guide_screen_settings, R.string.guide_csv_3),
        ),
    ),
)
