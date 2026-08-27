package com.nanzhufeng.expensecapture.data.cloud

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupabaseCloudIdentityProfileTest {
    @Test
    fun readsGoogleDisplayNameAndAvatarFromVerifiedUserMetadata() {
        val user = Json.parseToJsonElement(
            """{"user_metadata":{"full_name":"Nan Zhu Feng","avatar_url":"https://example.com/avatar.png"}}"""
        ).jsonObject

        assertEquals(
            CloudIdentityProfile("Nan Zhu Feng", "https://example.com/avatar.png"),
            user.cloudIdentityProfile()
        )
    }

    @Test
    fun supportsGoogleMetadataAliasesAndRejectsBlankValues() {
        val aliasUser = Json.parseToJsonElement(
            """{"user_metadata":{"name":"Nan","picture":"https://example.com/picture.png"}}"""
        ).jsonObject
        assertEquals(
            CloudIdentityProfile("Nan", "https://example.com/picture.png"),
            aliasUser.cloudIdentityProfile()
        )

        val blankUser = Json.parseToJsonElement(
            """{"user_metadata":{"full_name":" ","avatar_url":""}}"""
        ).jsonObject
        assertNull(blankUser.cloudIdentityProfile().displayName)
        assertNull(blankUser.cloudIdentityProfile().avatarUrl)
    }
}
