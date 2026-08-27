package com.nanzhufeng.expensecapture.data.importexport

data class EncodedOptionalText(
    val isSet: Boolean,
    val value: String
)

sealed interface OptionalTextDecode {
    data class Value(val value: String?) : OptionalTextDecode
    data class InvalidFlag(val marker: String) : OptionalTextDecode
}

/** 文件协议对“未设置 / 明确清空 / 真实文本”的唯一编码规则。 */
object OptionalTextFieldContract {
    fun encode(value: String?): EncodedOptionalText = EncodedOptionalText(
        isSet = value != null,
        value = value.orEmpty()
    )

    fun decode(setMarker: String?, value: String): OptionalTextDecode = when (setMarker) {
        null -> OptionalTextDecode.Value(null)
        "true" -> OptionalTextDecode.Value(value)
        "false" -> OptionalTextDecode.Value(null)
        else -> OptionalTextDecode.InvalidFlag(setMarker)
    }
}
