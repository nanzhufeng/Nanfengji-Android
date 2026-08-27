package com.nanzhufeng.expensecapture.ui.common

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

/** 复用“记一笔 → 备注”的原生 EditText，稳定支持系统选区、复制与粘贴。 */
@Composable
fun NativeFormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SuishoujiColors.WarmOrange,
    placeholder: String = "可选",
    labelWidth: Dp = 72.dp,
    inputType: Int = InputType.TYPE_CLASS_TEXT,
    isError: Boolean = false,
    onFocusChange: (Boolean) -> Unit = {}
) {
    val colors = LocalAppSkinTokens.current
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> colors.error.copy(alpha = 0.78f)
        focused -> accent.copy(alpha = 0.78f)
        else -> colors.outline.copy(alpha = 0.82f)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.material3.Text(
            text = label,
            modifier = Modifier.width(labelWidth),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = if (focused) accent else colors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .softLayerShadow(RoundedCornerShape(14.dp), elevation = if (focused) 6.dp else 3.dp, ambientAlpha = 0x06, spotAlpha = 0x10)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.inputSurface)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp)),
            factory = { context ->
                EditText(context).apply {
                    background = null
                    setTextColor(colors.textPrimary.toArgb())
                    setHintTextColor(colors.textSecondary.toArgb())
                    textSize = 15f
                    setPadding(14.dpToPx(context), 0, 14.dpToPx(context), 0)
                    setInputType(inputType)
                    setSingleLine(true)
                    gravity = Gravity.CENTER_VERTICAL
                    hint = placeholder
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            currentOnValueChange.value(s?.toString().orEmpty())
                        }
                        override fun afterTextChanged(s: Editable?) = Unit
                    })
                    setOnFocusChangeListener { view, hasFocus ->
                        focused = hasFocus
                        onFocusChange(hasFocus)
                        if (hasFocus) {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                            view.post { imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT) }
                        }
                    }
                }
            },
            update = { editText ->
                editText.setTextColor(colors.textPrimary.toArgb())
                editText.setHintTextColor(colors.textSecondary.toArgb())
                if (editText.text.toString() != value) {
                    editText.setText(value)
                    editText.setSelection(editText.text.length)
                }
            }
        )
    }
}

private fun Int.dpToPx(context: Context): Int =
    (this * context.resources.displayMetrics.density).toInt()
