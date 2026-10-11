package com.nanzhufeng.expensecapture.domain.model

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Stable storage identity; renaming never changes ledger associations. */
@Serializable(with = L1CategorySerializer::class)
class L1Category private constructor(val name: String, val defaultLabel: String) {
    @Volatile private var displayLabel = defaultLabel
    val label: String get() = displayLabel
    internal fun updateLabel(label: String) { displayLabel = label }
    override fun equals(other: Any?): Boolean = other is L1Category && name == other.name
    override fun hashCode(): Int = name.hashCode()
    override fun toString(): String = name

    companion object {
        private val registry = ConcurrentHashMap<String, L1Category>()
        private fun builtIn(name: String, label: String) = L1Category(name, label).also { registry[name] = it }
        val FOOD = builtIn("FOOD", "饮食消费")
        val TRANSPORT = builtIn("TRANSPORT", "出行交通")
        val LIVING = builtIn("LIVING", "居住生活")
        val SHOPPING = builtIn("SHOPPING", "购物消费")
        val MEMBERSHIP = builtIn("MEMBERSHIP", "会员订阅")
        val ENTERTAINMENT = builtIn("ENTERTAINMENT", "娱乐休闲")
        val LEARNING = builtIn("LEARNING", "学习成长")
        val SOCIAL = builtIn("SOCIAL", "人情社交")
        val HEALTH = builtIn("HEALTH", "医疗健康")
        val DIGITAL_SERVICE = builtIn("DIGITAL_SERVICE", "通信网络")
        val DONATION = builtIn("DONATION", "捐赠支出")
        val FINANCE = builtIn("FINANCE", "金融保险")
        val INCOME = builtIn("INCOME", "收入")
        val OTHER_ABNORMAL = builtIn("OTHER_ABNORMAL", "其他")
        val entries = listOf(FOOD, TRANSPORT, LIVING, SHOPPING, MEMBERSHIP, ENTERTAINMENT,
            LEARNING, SOCIAL, HEALTH, DIGITAL_SERVICE, DONATION, FINANCE, INCOME, OTHER_ABNORMAL)

        fun custom(label: String): L1Category = valueOf("CUSTOM:${UUID.randomUUID()}:$label")
        fun valueOf(name: String): L1Category = registry[name] ?: run {
            val parts = name.split(':', limit = 3)
            require(parts.size == 3 && parts[0] == "CUSTOM" && parts[2].isNotBlank()) { "未知一级分类：$name" }
            UUID.fromString(parts[1])
            registry.computeIfAbsent(name) { L1Category(name, parts[2]) }
        }

        fun fromLabel(label: String): L1Category = if (label.startsWith("CUSTOM:")) valueOf(label) else registry[label] ?: registry.values.firstOrNull { it.label == label || it.defaultLabel == label }
            ?: when (label) {
                "通讯数字服务" -> DIGITAL_SERVICE
                "收入（独立）" -> INCOME
                "其他/异常" -> OTHER_ABNORMAL
                else -> OTHER_ABNORMAL
            }
    }
}

object L1CategorySerializer : KSerializer<L1Category> {
    override val descriptor = PrimitiveSerialDescriptor("L1Category", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: L1Category) = encoder.encodeString(value.name)
    override fun deserialize(decoder: Decoder): L1Category = L1Category.valueOf(decoder.decodeString())
}
