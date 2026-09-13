package com.nanzhufeng.expensecapture.domain.model

import java.security.MessageDigest

/**
 * 当前设备实际启用的分类目录。
 *
 * 自动识别、模型提示、待核对和最终写账必须消费同一个快照；静态 [CategoryCatalog]
 * 只负责提供首次安装的默认定义与旧名称兼容，不能覆盖用户改名、停用或自建分类。
 */
internal data class CategoryRuntimeOption(
    val stableKey: String,
    val choice: CategoryChoice,
    val aliases: Set<String> = emptySet()
)

class CategoryRuntimeCatalog private constructor(
    private val options: List<CategoryRuntimeOption>
) {
    val fingerprint: String = options
        .sortedBy(CategoryRuntimeOption::stableKey)
        .joinToString("\n") { option ->
            "${option.stableKey}|${option.choice.l1.name}|${option.choice.l2}|${option.aliases.sorted().joinToString(",")}"
        }
        .sha256()

    fun promptSchema(): String = options
        .filterNot { it.choice.l1 == L1Category.OTHER_ABNORMAL }
        .groupBy { it.choice.l1 }
        .entries
        .joinToString("；") { (l1, entries) ->
            "${l1.label}：${entries.joinToString("、") { it.choice.l2 }}"
        }

    fun enabledL1Categories(): List<L1Category> = options
        .map { it.choice.l1 }
        .distinct()

    fun l2OptionsFor(l1: L1Category): List<String> = options
        .filter { it.choice.l1 == l1 }
        .map { it.choice.l2 }
        .distinct()

    fun defaultL2(l1: L1Category): String = options.firstOrNull {
        it.choice.l1 == l1 && (it.choice.l2 == CategoryCatalog.defaultL2(l1) || CategoryCatalog.defaultL2(l1) in it.aliases)
    }?.choice?.l2 ?: l2OptionsFor(l1).firstOrNull().orEmpty()

    /** 精确接受当前名称，也兼容被用户改名的内建分类旧名称。 */
    fun resolveLabel(label: String): CategoryChoice? {
        val normalized = label.normalizedCategoryLabel()
        if (normalized.isBlank()) return null
        val l1Hint = L1Category.entries.firstOrNull { l1 ->
            normalized.startsWith(l1.label.normalizedCategoryLabel() + "/") ||
                normalized.startsWith(l1.name.normalizedCategoryLabel() + "/")
        }
        val l2Only = normalized.substringAfterLast('/')
        return options.firstOrNull { option ->
            (l1Hint == null || option.choice.l1 == l1Hint) &&
                (option.choice.l2.normalizedCategoryLabel() == l2Only ||
                    option.aliases.any { it.normalizedCategoryLabel() == l2Only })
        }?.choice
    }

    /** 自动裁决不允许把“其他消费”当作具体答案。 */
    fun canonicalAutomaticChoice(choice: CategoryChoice?): CategoryChoice? {
        if (choice == null || choice.l1 == L1Category.OTHER_ABNORMAL) return null
        return options.firstOrNull { option ->
            option.choice.l1 == choice.l1 &&
                (option.choice.l2.normalizedCategoryLabel() == choice.l2.normalizedCategoryLabel() ||
                    option.aliases.any { it.normalizedCategoryLabel() == choice.l2.normalizedCategoryLabel() })
        }?.choice
    }

    companion object {
        internal fun from(options: List<CategoryRuntimeOption>): CategoryRuntimeCatalog =
            CategoryRuntimeCatalog(options.distinctBy(CategoryRuntimeOption::stableKey))

        fun defaults(): CategoryRuntimeCatalog = from(
            CategoryCatalog.expenseL1Categories.flatMap { l1 ->
                CategoryCatalog.l2OptionsFor(l1).mapIndexed { index, l2 ->
                    CategoryRuntimeOption(
                        stableKey = "default:${l1.name}:$index",
                        choice = CategoryChoice(l1, l2)
                    )
                }
            }
        )
    }
}

private fun String.normalizedCategoryLabel(): String =
    trim().replace('／', '/').replace(Regex("\\s+"), "")

private fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }
