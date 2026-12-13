package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.appearance.SurfaceStyle
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/* ---------------------------------------------------------------------------------------------
 * 统一设计系统：所有页面只从这里取组件，间距 / 圆角 / 字体 / 图标规范集中在本文档。
 * 外观差异（麻薯纯色 / 液态玻璃）在这里吸收，页面不写分支。
 * ------------------------------------------------------------------------------------------- */

private val CardPadding = 16.dp
private val RowMinHeight = 52.dp

/**
 * 设置入口：由内核在根部注入，页面不需要知道设置页存在。
 * 为空表示当前不在主页面（例如已经在设置页里）。
 */
val LocalSettingsAction = staticCompositionLocalOf<(() -> Unit)?> { null }

/** 页面骨架：统一顶栏、标题、滚动与底部栏留白。 */
@Composable
fun DfPage(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val settingsAction = LocalSettingsAction.current
    MochiLazyCompactTitleScaffold(
        title = title,
        subtitle = subtitle,
        navigationIcon = onBack?.let { back -> { MochiBackButton(onClick = back) } },
        actions = {
            actions()
            if (settingsAction != null && onBack == null) {
                DfIconButton(
                    key = IconKeys.SETTINGS,
                    contentDescription = "设置",
                    onClick = settingsAction,
                    tint = LocalContentColor.current,
                )
            }
        },
        content = content,
    )
}

/** 卡片：麻薯风格是实心分组容器，液态玻璃风格是带高光与细边的半透明玻璃面。 */
@Composable
fun DfCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val glass = LocalSurfaceStyle.current == SurfaceStyle.LIQUID_GLASS
    val shape = MochiTheme.shapes.large

    val fill = if (glass) {
        scheme.surfaceContainerLow.copy(alpha = if (scheme.isDark) 0.55f else 0.62f)
    } else {
        MochiDefaults.groupedContainer()
    }
    val edge = if (glass) {
        Color.White.copy(alpha = if (scheme.isDark) 0.16f else 0.55f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .then(
                if (glass) {
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (scheme.isDark) 0.10f else 0.34f),
                                Color.Transparent,
                            ),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .border(1.dp, edge, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** 分组标题 + 内容。 */
@Composable
fun DfSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null || actionLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (actionLabel != null && onAction != null) {
                    Text(
                        text = actionLabel,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onAction() },
                    )
                }
            }
        }
        content()
    }
}

/** 单行：图标 + 标题/副标题 + 值 + 箭头。 */
@Composable
fun DfRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    leadingKey: String? = null,
    leadingTint: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MochiTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .heightIn(min = RowMinHeight)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingKey != null) {
            DfIcon(
                key = leadingKey,
                size = 20.dp,
                tint = leadingTint ?: scheme.primary,
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MochiTheme.textStyles.body,
                color = if (destructive) scheme.error else LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                style = MochiTheme.textStyles.subhead,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
        }
        trailing?.invoke()
        if (chevron) {
            DfIcon(key = IconKeys.CHEVRON_RIGHT, size = 14.dp, tint = scheme.onSurfaceVariant)
        }
    }
}

/** 行间分隔线，左侧留出与文字对齐的缩进。 */
@Composable
fun DfDivider(startInset: Dp = 16.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(1.dp)
            .background(MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
    )
}

/** 分段控件：2~5 个互斥选项。 */
@Composable
fun DfSegmented(
    items: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    if (items.isEmpty()) return
    MochiSegmentedControl(
        selectedIndex = selectedIndex.coerceIn(0, items.lastIndex),
        onSelect = onSelect,
        items = remember(items) { persistentListOf(*items.toTypedArray()) },
        modifier = modifier.fillMaxWidth(),
    )
}

/** 横向滚动的筛选胶囊行。 */
@Composable
fun DfChipRow(
    items: List<String>,
    selected: String?,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            MochiChip(
                label = item,
                selected = item == selected,
                onClick = { onSelect(item) },
                showCheck = false,
            )
        }
    }
}

/** 唯一输入框。 */
@Composable
fun DfTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = 1,
) {
    MochiTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = placeholder,
        singleLine = singleLine,
        maxLines = maxLines,
    )
}

/** 主操作按钮。 */
@Composable
fun DfPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    MochiButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = MochiButtonStyle.Filled,
    ) {
        Text(text = text, style = MochiTheme.textStyles.body)
    }
}

/** 次要操作按钮。 */
@Composable
fun DfTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    MochiButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = MochiButtonStyle.Tonal,
    ) {
        Text(text = text, style = MochiTheme.textStyles.body)
    }
}

/** 纯文字按钮（危险操作用红色）。 */
@Composable
fun DfTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    MochiButton(
        onClick = onClick,
        modifier = modifier,
        style = MochiButtonStyle.Text,
        colors = if (destructive) {
            MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                content = MochiTheme.colorScheme.error,
            )
        } else {
            MochiButtonDefaults.colors(MochiButtonStyle.Text)
        },
    ) {
        Text(text = text, style = MochiTheme.textStyles.body)
    }
}

/** 图标按钮：44dp 触控区，语义键走 Fluent 图标表。 */
@Composable
fun DfIconButton(
    key: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    MochiIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = MochiButtonStyle.Tonal,
        size = 44.dp,
    ) {
        DfIcon(
            key = key,
            contentDescription = contentDescription,
            size = 20.dp,
            tint = tint ?: LocalContentColor.current,
            filled = filled,
        )
    }
}

/** 空状态。 */
@Composable
fun DfEmpty(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    iconKey: String = IconKeys.LIST,
    action: (@Composable () -> Unit)? = null,
) {
    MochiEmptyState(
        title = title,
        modifier = modifier.fillMaxWidth().padding(vertical = 28.dp),
        message = message,
        icon = { DfIcon(key = iconKey, size = 34.dp, tint = MochiTheme.colorScheme.onSurfaceVariant) },
        action = action,
    )
}

/** 主指标块：大数字 + 单位 + 说明。 */
@Composable
fun DfStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    accent: Color = MochiTheme.colorScheme.primary,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = value, style = MochiTheme.textStyles.largeTitle, color = accent)
        if (caption != null) {
            Text(
                text = caption,
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 细进度条。 */
@Composable
fun DfProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    color: Color = MochiTheme.colorScheme.primary,
) {
    val track = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(MochiTheme.shapes.full)
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(p.coerceAtLeast(0.001f))
                .height(height)
                .clip(MochiTheme.shapes.full)
                .background(color),
        )
    }
}

/** 带标签的进度行：标签 + 右侧数值 + 进度条。 */
@Composable
fun DfProgressRow(
    label: String,
    valueText: String,
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MochiTheme.colorScheme.primary,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MochiTheme.textStyles.subhead,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = valueText,
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        DfProgressBar(progress = progress, color = color)
    }
}

/**
 * 柱状图：不引第三方图表库，用 Canvas 画，颜色全部取自主题，
 * 因此明暗切换与自定义主色都会自动跟随。
 */
@Composable
fun DfBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
    highlightIndex: Int = values.lastIndex,
) {
    val scheme = MochiTheme.colorScheme
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val barColor = scheme.primary
    val dimColor = scheme.primary.copy(alpha = 0.28f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            if (values.isEmpty()) return@Canvas
            val gap = size.width / (values.size * 4f)
            val barWidth = (size.width - gap * (values.size - 1)) / values.size
            val radius = CornerRadius(barWidth / 3f, barWidth / 3f)
            values.forEachIndexed { index, value ->
                val ratio = (value / max).coerceIn(0f, 1f)
                val barHeight = (size.height - 6f) * ratio
                val left = index * (barWidth + gap)
                val top = size.height - barHeight
                drawRoundRect(
                    color = if (index == highlightIndex) barColor else dimColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight.coerceAtLeast(2f)),
                    cornerRadius = radius,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    // mochi 的 Text 不接收 textAlign（对齐要写进 TextStyle）
                    style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
                    color = if (index == highlightIndex) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
        }
    }
}

/** 开关行。 */
@Composable
fun DfSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MochiTheme.textStyles.body)
            if (description != null) {
                Text(
                    text = description,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** 小徽标：优先级、标签数等。 */
@Composable
fun DfBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MochiTheme.colorScheme.primary,
) {
    Box(
        modifier = modifier
            .clip(MochiTheme.shapes.full)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MochiTheme.textStyles.footnote,
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * 统一底部面板。页面只传可见性，内部状态机与外观由组件库处理，
 * 液态玻璃开关打开时面板自动是玻璃材质。
 */
@Composable
fun DfSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 面板的进出都由 MochiSheetState 驱动：这里只管跟随 visible 调 show/hide。
    // 不要在不可见时提前 return —— MochiSheet 内部靠 leaving 状态播放收起动画，
    // 提前把它移出组合会让面板直接消失。
    val state = rememberMochiSheetState()
    LaunchedEffect(visible) {
        if (visible) state.show() else state.hide()
    }
    MochiSheet(state = state, modifier = modifier, onDismiss = onDismiss) {
        if (title != null) {
            Text(
                text = title,
                style = MochiTheme.textStyles.navTitle,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
        }
        content()
    }
}

/** 全屏占位（插件未就绪时用）。 */
@Composable
fun DfPlaceholder(title: String, message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        DfEmpty(title = title, message = message)
    }
}

/** 小圆点：列表里的状态指示。 */
@Composable
fun DfDot(color: Color, size: Dp = 8.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(MochiTheme.shapes.full)
            .background(color),
    )
}
