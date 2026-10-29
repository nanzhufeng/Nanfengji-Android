package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import android.net.Uri
import android.os.Process
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBinder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScreenshotPipelineAuditAccessTest {
    @Test fun unrelatedAppCannotQueryAnyAuditRouteBeforeApplicationOrDatabaseAccess() {
        val provider = ScreenshotPipelineAuditProvider()
        ShadowBinder.setCallingUid(Process.myUid() + 1)
        try {
            for (path in listOf("stage", "category-diagnosis/latest", "usage-diagnosis/latest",
                "http-diagnosis/recent", "model-config/current", "capture-service/recent", "capture-result/recent")) {
                assertThrows("External caller must be denied for $path", SecurityException::class.java) {
                    provider.query(Uri.parse("content://com.nanzhufeng.expensecapture.audit/$path"), null, null, null, null)
                }
            }
        } finally {
            ShadowBinder.reset()
        }
    }
}
