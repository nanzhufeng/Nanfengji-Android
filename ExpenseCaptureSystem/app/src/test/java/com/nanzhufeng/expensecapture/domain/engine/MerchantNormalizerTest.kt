package com.nanzhufeng.expensecapture.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantNormalizerTest {
    @Test
    fun normalizesStarbucksBranchesToCoreMerchant() {
        assertEquals("星巴克", MerchantNormalizer.normalize("星巴克北京国贸店"))
        assertEquals("星巴克", MerchantNormalizer.normalize("星巴克 上海静安店"))
    }

    @Test
    fun removesWeakShopWords() {
        assertEquals("京东", MerchantNormalizer.normalize("京东官方旗舰店"))
        assertEquals("美团", MerchantNormalizer.normalize("美团外卖订单"))
    }

    @Test
    fun trimsBracketsAndSpaces() {
        assertEquals("Apple", MerchantNormalizer.normalize(" Apple（中国） "))
    }
}
