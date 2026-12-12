package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.ui.theme.scaled

/**
 * 自绘数字键盘，金额输入的唯一入口（表单与预算编辑共用）。
 *
 * 用自绘键盘而不是系统输入法：金额输入永远可用，不受输入法弹收、
 * 遮挡与不同机型键盘高度差异影响；两处输入规则也保持同一套 [AmountInput]。
 *
 * @param innerModifier 作用在按键区外面，表单用它加 `navigationBarsPadding()`；
 *        对话框里不需要避让导航栏，保持默认即可。
 */
@Composable
fun AmountKeypad(
    onKey: (KeypadKey) -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: Dp = KEYPAD_KEY_HEIGHT,
    innerModifier: Modifier = Modifier,
    onSave: (() -> Unit)? = null,
    canSave: Boolean = false,
) {
    val rows = listOf(
        listOf(KeypadKey.ONE, KeypadKey.TWO, KeypadKey.THREE),
        listOf(KeypadKey.FOUR, KeypadKey.FIVE, KeypadKey.SIX),
        listOf(KeypadKey.SEVEN, KeypadKey.EIGHT, KeypadKey.NINE),
        listOf(KeypadKey.DOT, KeypadKey.ZERO, KeypadKey.BACKSPACE),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        HorizontalDivider()
        Column(
            modifier = innerModifier.padding(horizontal = 8.dp.scaled()),
        ) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight.scaled())
                                .padding(3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onKey(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = key.label,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            if (onSave != null) {
                androidx.compose.material3.Button(onClick = onSave, enabled = canSave,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
                    Text("保存")
                }
            }
        }
    }
}

private val KEYPAD_KEY_HEIGHT = 52.dp
