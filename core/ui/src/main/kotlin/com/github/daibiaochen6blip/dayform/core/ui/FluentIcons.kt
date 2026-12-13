package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import ui.feice.mochi.theme.LocalContentColor

/**
 * Fluent UI System Icons（microsoft/fluentui-system-icons）图标表。
 *
 * 全部图标取自官方仓库 `android/library/src/main/res/drawable` 的 24px 矢量原件，
 * 原样放入本模块，没有经过重绘；因此图形与微软官方一致，且不依赖任何图标库。
 * 风格遵循 Fluent 惯例：未选中用 regular，选中/强调用 filled。
 */
private val regularIcons: Map<String, Int> = mapOf(
    IconKeys.TASKS to R.drawable.ic_fluent_task_list_square_ltr_24_regular,
    IconKeys.CALENDAR to R.drawable.ic_fluent_calendar_ltr_24_regular,
    IconKeys.GROWTH to R.drawable.ic_fluent_data_bar_vertical_24_regular,
    IconKeys.JOURNAL to R.drawable.ic_fluent_notebook_24_regular,
    IconKeys.SETTINGS to R.drawable.ic_fluent_settings_24_regular,
    IconKeys.ADD to R.drawable.ic_fluent_add_24_regular,
    IconKeys.SEARCH to R.drawable.ic_fluent_search_24_regular,
    IconKeys.DELETE to R.drawable.ic_fluent_delete_24_regular,
    IconKeys.CHECK to R.drawable.ic_fluent_checkmark_24_regular,
    IconKeys.STAR to R.drawable.ic_fluent_star_24_regular,
    IconKeys.CLOCK to R.drawable.ic_fluent_clock_24_regular,
    IconKeys.TIMER to R.drawable.ic_fluent_timer_24_regular,
    IconKeys.FLAG to R.drawable.ic_fluent_flag_24_regular,
    IconKeys.TAG to R.drawable.ic_fluent_tag_24_regular,
    IconKeys.EDIT to R.drawable.ic_fluent_edit_24_regular,
    IconKeys.MORE to R.drawable.ic_fluent_more_horizontal_24_regular,
    IconKeys.CHEVRON_LEFT to R.drawable.ic_fluent_chevron_left_24_regular,
    IconKeys.CHEVRON_RIGHT to R.drawable.ic_fluent_chevron_right_24_regular,
    IconKeys.CHEVRON_DOWN to R.drawable.ic_fluent_chevron_down_24_regular,
    IconKeys.PLAY to R.drawable.ic_fluent_play_24_regular,
    IconKeys.PAUSE to R.drawable.ic_fluent_pause_24_regular,
    IconKeys.STOP to R.drawable.ic_fluent_stop_24_regular,
    IconKeys.RESET to R.drawable.ic_fluent_arrow_clockwise_24_regular,
    IconKeys.TARGET to R.drawable.ic_fluent_target_arrow_24_regular,
    IconKeys.HEART to R.drawable.ic_fluent_heart_24_regular,
    IconKeys.ALERT to R.drawable.ic_fluent_alert_24_regular,
    IconKeys.FILTER to R.drawable.ic_fluent_filter_24_regular,
    IconKeys.SORT to R.drawable.ic_fluent_arrow_sort_24_regular,
    IconKeys.CIRCLE to R.drawable.ic_fluent_circle_24_regular,
    IconKeys.CHECK_CIRCLE to R.drawable.ic_fluent_checkmark_circle_24_regular,
    IconKeys.CALENDAR_ADD to R.drawable.ic_fluent_calendar_add_24_regular,
    IconKeys.LIST to R.drawable.ic_fluent_text_bullet_list_ltr_24_regular,
    IconKeys.PIN to R.drawable.ic_fluent_pin_24_regular,
    IconKeys.DISMISS to R.drawable.ic_fluent_dismiss_circle_24_regular,
)

private val filledIcons: Map<String, Int> = mapOf(
    IconKeys.TASKS to R.drawable.ic_fluent_task_list_square_ltr_24_filled,
    IconKeys.CALENDAR to R.drawable.ic_fluent_calendar_ltr_24_filled,
    IconKeys.GROWTH to R.drawable.ic_fluent_data_bar_vertical_24_filled,
    IconKeys.JOURNAL to R.drawable.ic_fluent_notebook_24_filled,
    IconKeys.SETTINGS to R.drawable.ic_fluent_settings_24_filled,
    IconKeys.ADD to R.drawable.ic_fluent_add_24_filled,
    IconKeys.SEARCH to R.drawable.ic_fluent_search_24_filled,
    IconKeys.DELETE to R.drawable.ic_fluent_delete_24_filled,
    IconKeys.CHECK to R.drawable.ic_fluent_checkmark_24_filled,
    IconKeys.STAR to R.drawable.ic_fluent_star_24_filled,
    IconKeys.CLOCK to R.drawable.ic_fluent_clock_24_filled,
    IconKeys.TIMER to R.drawable.ic_fluent_timer_24_filled,
    IconKeys.FLAG to R.drawable.ic_fluent_flag_24_filled,
    IconKeys.TAG to R.drawable.ic_fluent_tag_24_filled,
    IconKeys.EDIT to R.drawable.ic_fluent_edit_24_filled,
    IconKeys.MORE to R.drawable.ic_fluent_more_horizontal_24_filled,
    IconKeys.CHEVRON_LEFT to R.drawable.ic_fluent_chevron_left_24_filled,
    IconKeys.CHEVRON_RIGHT to R.drawable.ic_fluent_chevron_right_24_filled,
    IconKeys.CHEVRON_DOWN to R.drawable.ic_fluent_chevron_down_24_filled,
    IconKeys.PLAY to R.drawable.ic_fluent_play_24_filled,
    IconKeys.PAUSE to R.drawable.ic_fluent_pause_24_filled,
    IconKeys.STOP to R.drawable.ic_fluent_stop_24_filled,
    IconKeys.RESET to R.drawable.ic_fluent_arrow_clockwise_24_filled,
    IconKeys.TARGET to R.drawable.ic_fluent_target_arrow_24_filled,
    IconKeys.HEART to R.drawable.ic_fluent_heart_24_filled,
    IconKeys.ALERT to R.drawable.ic_fluent_alert_24_filled,
    IconKeys.FILTER to R.drawable.ic_fluent_filter_24_filled,
    IconKeys.SORT to R.drawable.ic_fluent_arrow_sort_24_filled,
    IconKeys.CIRCLE to R.drawable.ic_fluent_circle_24_filled,
    IconKeys.CHECK_CIRCLE to R.drawable.ic_fluent_checkmark_circle_24_filled,
    IconKeys.CALENDAR_ADD to R.drawable.ic_fluent_calendar_add_24_filled,
    IconKeys.LIST to R.drawable.ic_fluent_text_bullet_list_ltr_24_filled,
    IconKeys.PIN to R.drawable.ic_fluent_pin_24_filled,
    IconKeys.DISMISS to R.drawable.ic_fluent_dismiss_circle_24_filled,
)

/** 语义键 -> drawable；未知键退回圆点，保证不会崩。 */
fun fluentIconRes(key: String, filled: Boolean = false): Int =
    (if (filled) filledIcons[key] else regularIcons[key])
        ?: regularIcons[key]
        ?: R.drawable.ic_fluent_circle_24_regular

/**
 * 统一图标。默认跟随当前内容色，[filled] 用于选中态与强调。
 */
@Composable
fun DfIcon(
    key: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = 22.dp,
    tint: Color = LocalContentColor.current,
    filled: Boolean = false,
) {
    Image(
        painter = painterResource(id = fluentIconRes(key, filled)),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}
