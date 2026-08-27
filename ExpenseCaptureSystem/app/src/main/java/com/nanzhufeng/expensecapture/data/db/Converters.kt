package com.nanzhufeng.expensecapture.data.db

import androidx.room.TypeConverter
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence

class Converters {
    @TypeConverter fun l1CategoryToString(value: L1Category): String = value.name
    @TypeConverter fun stringToL1Category(value: String): L1Category = L1Category.valueOf(value)

    @TypeConverter fun regionToString(value: Region): String = value.name
    @TypeConverter fun stringToRegion(value: String): Region = Region.valueOf(value)

    @TypeConverter fun sourceTypeToString(value: SourceType): String = value.name
    @TypeConverter fun stringToSourceType(value: String): SourceType = SourceType.valueOf(value)

    @TypeConverter fun subscriptionCadenceToString(value: SubscriptionCadence): String = value.name
    @TypeConverter fun stringToSubscriptionCadence(value: String): SubscriptionCadence = SubscriptionCadence.valueOf(value)

    @TypeConverter fun eventTypeToString(value: EventType): String = value.name
    @TypeConverter fun stringToEventType(value: String): EventType = EventType.valueOf(value)

    @TypeConverter fun notificationCaptureDecisionToString(value: NotificationCaptureDecision): String = value.name
    @TypeConverter fun stringToNotificationCaptureDecision(value: String): NotificationCaptureDecision =
        NotificationCaptureDecision.valueOf(value)

    @TypeConverter fun screenshotCaptureDecisionToString(value: ScreenshotCaptureDecision): String = value.name
    @TypeConverter fun stringToScreenshotCaptureDecision(value: String): ScreenshotCaptureDecision =
        ScreenshotCaptureDecision.valueOf(value)

    @TypeConverter fun evidenceAssetStatusToString(value: EvidenceAssetStatus): String = value.name
    @TypeConverter fun stringToEvidenceAssetStatus(value: String): EvidenceAssetStatus =
        EvidenceAssetStatus.valueOf(value)

    @TypeConverter fun evidenceAssetSourceToString(value: EvidenceAssetSource): String = value.name
    @TypeConverter fun stringToEvidenceAssetSource(value: String): EvidenceAssetSource =
        EvidenceAssetSource.valueOf(value)

    @TypeConverter fun captureReviewSourceKindToString(value: CaptureReviewSourceKind): String = value.name
    @TypeConverter fun stringToCaptureReviewSourceKind(value: String): CaptureReviewSourceKind =
        CaptureReviewSourceKind.valueOf(value)

    @TypeConverter fun captureReviewStateToString(value: CaptureReviewState): String = value.name
    @TypeConverter fun stringToCaptureReviewState(value: String): CaptureReviewState =
        CaptureReviewState.valueOf(value)

    @TypeConverter fun captureReviewIssueCodeToString(value: CaptureReviewIssueCode): String = value.name
    @TypeConverter fun stringToCaptureReviewIssueCode(value: String): CaptureReviewIssueCode =
        CaptureReviewIssueCode.valueOf(value)

    @TypeConverter fun rateStatusToString(value: RateStatus): String = value.name
    @TypeConverter fun stringToRateStatus(value: String): RateStatus = RateStatus.valueOf(value)

    @TypeConverter fun rateSourceToString(value: RateSource?): String? = value?.name
    @TypeConverter fun stringToRateSource(value: String?): RateSource? = value?.let(RateSource::valueOf)

    @TypeConverter fun rateCacheStatusToString(value: RateCacheStatus): String = value.name
    @TypeConverter fun stringToRateCacheStatus(value: String): RateCacheStatus = RateCacheStatus.valueOf(value)

    @TypeConverter fun screenshotAiProviderIdToString(value: ScreenshotAiProviderId): String = value.name
    @TypeConverter fun stringToScreenshotAiProviderId(value: String): ScreenshotAiProviderId =
        ScreenshotAiProviderId.valueOf(value)
}
