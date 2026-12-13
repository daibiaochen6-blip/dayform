package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSectionScope
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/* ---------------------------------------------------------------------------------------------
 * 统一设计系统：页面只从这里取组件，间距 / 圆角 / 字体 / 图标规范集中在本文档。
 *
 * 三条硬规矩：
 * 1. 卡片一律用 mochi 自己的分组列表（MochiListSection / mochiListSection），本模块不另画卡片。
 * 2. 按钮一律用库的玻璃样式（Glass / ProminentGlass）。主题里没有玻璃材质时库会自己退回
 *    色调 / 填充纯色，所以这里不需要 if (glass) 分支，切风格时所有按钮一起变。
 * 3. 正文不再承载业务表单，编辑一律整页（DfFormPage），底部面板只留给极轻量的确认。
 * ------------------------------------------------------------------------------------------- */

/**
 * 设置入口：由内核在根部注入，页面不需要知道设置页存在。
 * 为空表示当前不在主页面（例如已经在设置页里）。
 */
val LocalSettingsAction = staticCompositionLocalOf<(() -> Unit)?> { null }

/** 主页面骨架（底栏里的四页之一）：↓ 折叠标题 + 懒加载列表 + 右上角设置入口。 */
@Composable
fun DfPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    searchBar: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val settingsAction = LocalSettingsAction.current
    MochiLazyCompactTitleScaffold(
        title = title,
        modifier = modifier,
        navigationIcon = onBack?.let { back -> { MochiBackButton(onClick = back) } },
        searchBar = searchBar,
        actions = {
            actions?.invoke(this)
            if (settingsAction != null && onBack == null) {
                DfIconButton(
                    key = IconKeys.SETTINGS,
                    contentDescription = "设置",
                    onClick = settingsAction,
                )
            }
        },
        content = content,
    )
}

/**
 * 编辑页骨架：整页表单，主操作放顶栏右侧。
 *
 * 不用底部面板承载多字段表单 —— 面板里再弹日期选择器、下面还压着键盘，
 * 是桌面对话框硬塞进手机的做法。
 */
@Composable
fun DfFormPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSave: (() -> Unit)? = null,
    saveLabel: String = "保存",
    saveEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    MochiLazyCompactTitleScaffold(
        title = title,
        modifier = modifier,
        navigationIcon = { MochiBackButton(onClick = onBack) },
        actions = {
            if (onSave != null) {
                MochiButton(
                    onClick = onSave,
                    enabled = saveEnabled,
                    style = MochiButtonStyle.ProminentGlass,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = saveLabel, style = MochiTheme.textStyles.body)
                }
            }
        },
        content = content,
    )
}

/**
 * 把一段界面包成可空的组合槽。
 * 直接在 `if` / `let` 里写 lambda 时编译器推不出 `@Composable`，会报
 * "Composable invocations can only happen from the context of a @Composable function"。
 */
fun dfSlot(block: @Composable () -> Unit): @Composable () -> Unit = block

/**
 * 懒加载分组卡片。行用 [MochiListSectionScope.row]，分隔线与圆角由库统一画。
 * 不要在 LazyColumn 里一行套一张卡片 —— 那是一串小卡片，不是分组。
 */
fun LazyListScope.dfSection(
    key: Any,
    header: String? = null,
    footer: String? = null,
    content: MochiListSectionScope.() -> Unit,
) {
    mochiListSection(key = key, header = header, footer = footer, content = content)
}

/**
 * 核心读数：直接排在页面底色上，不套卡片。
 * 一屏只该有一个视觉重心，读数就是它。
 */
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

/** 一行并列的读数。 */
@Composable
fun DfStatStrip(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Bottom,
        content = content,
    )
}

/** 单行：走库的列表行，图标 / 副标题 / 值 / 箭头 / 返回键高亮都是它的默认行为。 */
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
    checked: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    MochiListRow(
        title = title,
        modifier = modifier,
        onClick = onClick,
        subtitle = subtitle,
        value = value,
        leading = if (leadingKey == null) null else dfLeading(leadingKey, leadingTint),
        trailing = trailing,
        chevron = chevron,
        checked = checked,
        enabled = enabled,
        destructive = destructive,
        leadingStyle = MochiListLeadingStyle.Symbol,
        colors = MochiListDefaults.colors(),
    )
}

/** 列表行行首图标的槽。@Composable 返回组合 lambda，类型推导才成立。 */
@Composable
private fun dfLeading(key: String, tint: Color?): @Composable () -> Unit {
    val color = tint ?: MochiTheme.colorScheme.primary
    return dfSlot { DfIcon(key = key, size = 18.dp, tint = color) }
}

/** 开关行。 */
@Composable
fun DfSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    DfRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        enabled = enabled,
        trailing = { MochiSwitch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}

/** 分段控件：同一范围 2~4 个短选项。 */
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
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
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

/** 多选胶囊（标签选择）：点一下切换选中，不改动顺序。 */
@Composable
fun DfMultiChipRow(
    items: List<String>,
    selected: Set<String>,
    modifier: Modifier = Modifier,
    onToggle: (String) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            MochiChip(
                label = item,
                selected = item in selected,
                onClick = { onToggle(item) },
                showCheck = true,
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

/**
 * 主操作：库的强调玻璃。
 * 主题没开玻璃时 ProminentGlass 自动按 Filled 画，所以这里不需要判断风格。
 */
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
        style = MochiButtonStyle.ProminentGlass,
    ) {
        Text(text = text, style = MochiTheme.textStyles.body)
    }
}

/** 次操作：库的普通玻璃（无玻璃材质时按 Tonal 画）。 */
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
        style = MochiButtonStyle.Glass,
    ) {
        Text(text = text, style = MochiTheme.textStyles.body)
    }
}

/** 纯文字按钮（危险操作写清后果并转红色）。 */
@Composable
fun DfTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    MochiButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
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

/** 图标按钮：44dp 触控区，玻璃样式，语义键走 Fluent 图标表。 */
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
        style = MochiButtonStyle.Glass,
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

/** 空状态：说明发生了什么 + 给一个能继续的动作。 */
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
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        message = message,
        icon = { DfIcon(key = iconKey, size = 34.dp, tint = MochiTheme.colorScheme.onSurfaceVariant) },
        action = action,
    )
}

/** 整页占位（插件未就绪、页面加载失败）。文案写给用户看，不出现日志之类的开发者词汇。 */
@Composable
fun DfPlaceholder(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        DfEmpty(
            title = title,
            message = message,
            iconKey = IconKeys.ALERT,
            action = if (actionLabel != null && onAction != null) {
                dfSlot { DfTonalButton(text = actionLabel, onClick = onAction) }
            } else {
                null
            },
        )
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
 * 因此明暗切换与自定义主色都会自动跟随。库当前版本没有图表组件。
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

/** 小圆点：打卡 / 状态指示。 */
@Composable
fun DfDot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(MochiTheme.shapes.full)
            .background(color),
    )
}

/** 可点的 mid 级操作文字（分组小标题右侧的「管理」之类）。 */
@Composable
fun DfInlineAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MochiTheme.textStyles.subhead,
        color = MochiTheme.colorScheme.primary,
        modifier = modifier.clickable { onClick() },
    )
}

/** 一段说明文字，排在分组之间。 */
@Composable
fun DfNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MochiTheme.textStyles.footnote,
        color = MochiTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

/** 破坏性确认：写清后果，动作文字带上对象。 */
@Composable
fun DfConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    MochiConfirmationDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        actions = remember(message, confirmLabel) {
            persistentListOf(
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel, onClick = onDismiss),
                MochiDialogAction(label = confirmLabel, role = MochiDialogActionRole.Destructive, onClick = onConfirm),
            )
        },
    )
}

/** 图标尺寸的标准入口，页面不要自己写 size。 */
@Composable
fun DfSmallIcon(key: String, tint: Color, contentDescription: String? = null) {
    DfIcon(key = key, size = 16.dp, tint = tint, contentDescription = contentDescription)
}
