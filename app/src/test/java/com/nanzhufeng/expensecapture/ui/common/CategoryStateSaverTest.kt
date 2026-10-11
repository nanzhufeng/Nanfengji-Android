package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.runtime.saveable.SaverScope
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.*
import org.junit.Test

class CategoryStateSaverTest {
    @Test fun customCategorySurvivesSavedStateUsingStableIdentity() {
        val original = L1Category.custom("备用分类")
        val scope = SaverScope { it is String }
        val saved = with(L1CategoryStateSaver) { scope.save(original) }
        assertTrue("页面只能保存可放入 Bundle 的分类标识", saved is String)
        original.updateLabel("修改后分类")
        val restored = L1CategoryStateSaver.restore(requireNotNull(saved))
        assertSame(original, restored)
        assertEquals("修改后分类", restored?.label)
    }
}
