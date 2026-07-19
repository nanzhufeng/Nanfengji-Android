package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionalTextFieldContractTest {
    @Test
    fun encodesUnsetBlankAndTextAsThreeDistinctStates() {
        assertEquals(EncodedOptionalText(isSet = false, value = ""), OptionalTextFieldContract.encode(null))
        assertEquals(EncodedOptionalText(isSet = true, value = ""), OptionalTextFieldContract.encode(""))
        assertEquals(EncodedOptionalText(isSet = true, value = "  最终备注  "), OptionalTextFieldContract.encode("  最终备注  "))
    }

    @Test
    fun decodesLegacyMissingFlagAndCurrentStatesWithoutTrimming() {
        assertEquals(OptionalTextDecode.Value(null), OptionalTextFieldContract.decode(null, "旧回退文本"))
        assertEquals(OptionalTextDecode.Value(null), OptionalTextFieldContract.decode("false", "旧回退文本"))
        assertEquals(OptionalTextDecode.Value(""), OptionalTextFieldContract.decode("true", ""))
        assertEquals(OptionalTextDecode.Value("  最终备注  "), OptionalTextFieldContract.decode("true", "  最终备注  "))
        assertTrue(OptionalTextFieldContract.decode("yes", "文本") is OptionalTextDecode.InvalidFlag)
    }
}
