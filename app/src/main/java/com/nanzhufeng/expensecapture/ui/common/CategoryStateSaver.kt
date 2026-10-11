package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.runtime.saveable.Saver
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** Save the stable key, then resolve the current registered category after recreation. */
internal val L1CategoryStateSaver: Saver<L1Category, Any> = Saver(
    save = { it.name },
    restore = { (it as? String)?.let { key -> runCatching { L1Category.valueOf(key) }.getOrNull() } }
)

internal val NullableL1CategoryStateSaver: Saver<L1Category?, String> = Saver(
    save = { it?.name.orEmpty() },
    restore = { it.takeIf(String::isNotBlank)?.let { key -> runCatching { L1Category.valueOf(key) }.getOrNull() } }
)
