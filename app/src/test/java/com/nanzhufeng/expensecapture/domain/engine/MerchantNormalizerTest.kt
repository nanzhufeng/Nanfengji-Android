package com.nanzhufeng.expensecapture.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantNormalizerTest {

    @Test
    fun removesFlashGroceryServicePrefixBeforeLookingUpPersonalHistory() {
        assertEquals(
            "星马快送超市",
            MerchantNormalizer.normalize("闪购星马快送超市（相城店）")
        )
    }

    @Test
    fun mergesUnclosedBranchBracketAndSingleCharacterOcrErrorForTheSameFlashGroceryMerchant() {
        assertEquals(
            MerchantNormalizer.normalize("闪购星马快送超市(相城店 超市商品共 件"),
            MerchantNormalizer.normalize("闪购星马块送超市(相城店 金黄大香蕉等 件商品")
        )
        assertEquals(
            MerchantNormalizer.normalize("闪购星马快送超市(相城店 超市商品共 件"),
            MerchantNormalizer.normalize("闪购星马快迭超市(相城店 冰冰凉凉酸乌梅等 件商品")
        )
    }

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
