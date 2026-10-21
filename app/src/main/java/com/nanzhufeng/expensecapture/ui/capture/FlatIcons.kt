package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.rounded.Diversity1
import androidx.compose.material.icons.rounded.TempleBuddhist
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.RealEstateAgent
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.WineBar
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.CurrencyYen
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PedalBike
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Sanitizer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.nanzhufeng.expensecapture.ui.theme.LocalAppIconScale

enum class FlatIconKind {
    INCOME_EMPLOYMENT, INCOME_OTHER,
    BONUS, BROADBAND, CHARITY, CHECKUP, CLOTHING, COMMUNITY_SUPPORT, DIGITAL_CONTENT, FINANCE, FINE, GIFT_INCOME, HEALTH_SUPPLIES, HOSPITAL, INCOME, INVESTMENT_LOSS, LEARNING, LEISURE, LIVING_BILLS, LOAN, LOSS, MEMBER_CARD, NETWORK, NETWORK_SERVICE, ORGANIZATION, OTHER_EXPENSE, PARTY, PHONE, RED_ENVELOPE, RENT, SHOPPING_CART, SOCIAL_EXCHANGE, TAX, TEMPLE, WINDFALL,
    FOOD,
    BREAKFAST,
    MEAL,
    DRINK,
    FRUIT,
    GROUP_MEAL,
    TRANSPORT,
    CAR,
    TRAIN,
    PLANE,
    FUEL,
    BIKE,
    HOME,
    WATER,
    REPAIR,
    SOFA,
    SHOPPING_BAG,
    DEVICE,
    BOTTLE,
    BOX,
    MEMBERSHIP,
    AI_KNOT,
    CHATGPT,
    OPENROUTER,
    KUGOU,
    KNOWLEDGE_PLANET,
    CLAUDE,
    APPLE,
    MUSIC,
    PLANET,
    JD_BAG,
    ENTERTAINMENT,
    GAME,
    MOVIE,
    TRAVEL,
    BOOK,
    COURSE,
    CERTIFICATE,
    REFERENCE,
    STUDY_TOOL,
    TOOL,
    FREELANCE_INCOME,
    SOCIAL,
    GIFT,
    HEALTH,
    MEDICINE,
    SHIELD,
    DONATION,
    INCOME_WORK,
    INCOME_INVEST,
    INCOME_INTEREST,
    LUCK,
    MANUAL_PEN,
    WECHAT,
    ALIPAY,
    BANK_CARD,
    CREDIT_CARD,
    MEITUAN,
    TAOBAO,
    PINDUODUO,
    TABLE_FILE,
    CURRENCY_CNY,
    CURRENCY_USD,
    CURRENCY_HKD,
    CALENDAR,
    DATE_TODAY, DATE_YESTERDAY, DATE_DAY_BEFORE, DATE_MONTH_START,
    STATS_ALL,
    STATS_TODAY,
    STATS_WEEK,
    STATS_YEAR,
    OTHER,
    FONT, ACCOUNT, CATEGORIES, EXPORT, BACKUP, FOLDER, VISIBILITY, CLEANUP, INFO, OCR, MODEL_SETTINGS, HISTORY, IMAGE_IMPORT
}

/** Shared, tray-free Material glyphs. Category/source identities and their palette remain stable. */
internal fun flatIconImage(kind: FlatIconKind): ImageVector? = when (kind) {
    FlatIconKind.INCOME_EMPLOYMENT -> Icons.Rounded.BusinessCenter
    FlatIconKind.INCOME_OTHER -> Icons.Rounded.AccountBalance
    FlatIconKind.INCOME -> Icons.Rounded.Payments
    FlatIconKind.FINANCE -> null
    FlatIconKind.NETWORK -> null
    FlatIconKind.LEARNING -> Icons.Rounded.AutoStories
    FlatIconKind.WINDFALL -> Icons.Rounded.Paid
    FlatIconKind.GIFT_INCOME -> Icons.Rounded.MarkEmailRead
    FlatIconKind.BONUS -> Icons.Rounded.EmojiEvents
    FlatIconKind.LOSS -> Icons.Rounded.ReportProblem
    FlatIconKind.OTHER_EXPENSE -> null
    FlatIconKind.LOAN -> Icons.Rounded.CreditScore
    FlatIconKind.TAX -> Icons.Rounded.RequestQuote
    FlatIconKind.FINE -> Icons.Rounded.Gavel
    FlatIconKind.INVESTMENT_LOSS -> Icons.AutoMirrored.Rounded.TrendingDown
    FlatIconKind.COMMUNITY_SUPPORT -> Icons.Rounded.Diversity1
    FlatIconKind.TEMPLE -> Icons.Rounded.TempleBuddhist
    FlatIconKind.CHARITY -> Icons.Rounded.Favorite
    FlatIconKind.NETWORK_SERVICE -> Icons.Rounded.CloudQueue
    FlatIconKind.BROADBAND -> Icons.Rounded.Router
    FlatIconKind.PHONE -> Icons.Rounded.PhoneIphone
    FlatIconKind.HEALTH_SUPPLIES -> Icons.Rounded.MedicalServices
    FlatIconKind.CHECKUP -> Icons.Rounded.MonitorHeart
    FlatIconKind.HOSPITAL -> Icons.Rounded.LocalHospital
    FlatIconKind.SOCIAL_EXCHANGE -> null
    FlatIconKind.ORGANIZATION -> null
    FlatIconKind.PARTY -> null
    FlatIconKind.RED_ENVELOPE -> null
    FlatIconKind.DIGITAL_CONTENT -> Icons.Rounded.VideoLibrary
    FlatIconKind.LEISURE -> null
    FlatIconKind.MEMBER_CARD -> MemberVipIcon
    FlatIconKind.SHOPPING_CART -> Icons.Rounded.ShoppingCart
    FlatIconKind.CLOTHING -> Icons.Rounded.Checkroom
    FlatIconKind.LIVING_BILLS -> Icons.Rounded.ReceiptLong
    FlatIconKind.RENT -> Icons.Rounded.RealEstateAgent
    FlatIconKind.OPENROUTER, FlatIconKind.KUGOU, FlatIconKind.KNOWLEDGE_PLANET -> null
    FlatIconKind.FOOD -> Icons.Rounded.Restaurant
    FlatIconKind.BREAKFAST -> Icons.Rounded.BakeryDining
    FlatIconKind.MEAL -> null
    FlatIconKind.DRINK -> Icons.Rounded.WineBar
    FlatIconKind.FRUIT -> null
    FlatIconKind.GROUP_MEAL -> null
    FlatIconKind.TRANSPORT -> Icons.Rounded.DirectionsBus
    FlatIconKind.CAR -> Icons.Rounded.DirectionsCar
    FlatIconKind.TRAIN -> Icons.Rounded.Train
    FlatIconKind.PLANE -> Icons.Rounded.Flight
    FlatIconKind.FUEL -> Icons.Rounded.EvStation
    FlatIconKind.BIKE -> Icons.Rounded.PedalBike
    FlatIconKind.HOME -> Icons.Rounded.Home
    FlatIconKind.WATER -> Icons.Rounded.WaterDrop
    FlatIconKind.REPAIR -> Icons.Rounded.Handyman
    FlatIconKind.SOFA -> Icons.Rounded.Weekend
    FlatIconKind.SHOPPING_BAG -> Icons.Rounded.ShoppingBag
    FlatIconKind.DEVICE -> Icons.Rounded.Devices
    FlatIconKind.BOTTLE -> Icons.Rounded.Sanitizer
    FlatIconKind.BOX -> Icons.Rounded.Inventory2
    FlatIconKind.MEMBERSHIP -> MembershipCrownIcon
    FlatIconKind.AI_KNOT -> Icons.Rounded.AutoAwesome
    FlatIconKind.CHATGPT -> null
    FlatIconKind.CLAUDE -> null
    FlatIconKind.APPLE -> null
    FlatIconKind.MUSIC -> Icons.Rounded.MusicNote
    FlatIconKind.PLANET -> Icons.Rounded.Public
    FlatIconKind.JD_BAG -> null
    FlatIconKind.ENTERTAINMENT -> null
    FlatIconKind.GAME -> Icons.Rounded.SportsEsports
    FlatIconKind.MOVIE -> Icons.Rounded.Theaters
    FlatIconKind.TRAVEL -> Icons.Rounded.Luggage
    FlatIconKind.BOOK -> Icons.AutoMirrored.Rounded.MenuBook
    FlatIconKind.COURSE -> Icons.Rounded.School
    FlatIconKind.CERTIFICATE -> null
    FlatIconKind.REFERENCE -> null
    FlatIconKind.STUDY_TOOL -> Icons.Rounded.DesignServices
    FlatIconKind.TOOL -> Icons.Rounded.Construction
    FlatIconKind.FREELANCE_INCOME -> null
    FlatIconKind.SOCIAL -> Icons.Rounded.Groups
    FlatIconKind.GIFT -> Icons.Rounded.Redeem
    FlatIconKind.HEALTH -> Icons.Rounded.HealthAndSafety
    FlatIconKind.MEDICINE -> Icons.Rounded.Medication
    FlatIconKind.SHIELD -> Icons.Rounded.VerifiedUser
    FlatIconKind.DONATION -> Icons.Rounded.VolunteerActivism
    FlatIconKind.INCOME_WORK -> Icons.Rounded.Work
    FlatIconKind.INCOME_INVEST -> Icons.AutoMirrored.Rounded.TrendingUp
    FlatIconKind.INCOME_INTEREST -> Icons.Rounded.Percent
    FlatIconKind.LUCK -> Icons.Rounded.Casino
    FlatIconKind.MANUAL_PEN -> Icons.Rounded.EditNote
    FlatIconKind.WECHAT -> null
    FlatIconKind.ALIPAY -> null
    FlatIconKind.BANK_CARD -> Icons.Rounded.AccountBalance
    FlatIconKind.CREDIT_CARD -> Icons.Rounded.CreditCard
    FlatIconKind.MEITUAN -> null
    FlatIconKind.TAOBAO -> null
    FlatIconKind.PINDUODUO -> null
    FlatIconKind.TABLE_FILE -> Icons.Rounded.TableChart
    FlatIconKind.CURRENCY_CNY -> Icons.Rounded.CurrencyYen
    FlatIconKind.CURRENCY_USD -> Icons.Rounded.AttachMoney
    FlatIconKind.CURRENCY_HKD -> Icons.Rounded.CurrencyExchange
    FlatIconKind.CALENDAR -> Icons.Rounded.CalendarMonth
    FlatIconKind.DATE_TODAY -> Icons.Rounded.Today
    FlatIconKind.DATE_YESTERDAY -> Icons.AutoMirrored.Rounded.ArrowBack
    FlatIconKind.DATE_DAY_BEFORE -> Icons.Rounded.KeyboardDoubleArrowLeft
    FlatIconKind.DATE_MONTH_START -> Icons.Rounded.FirstPage
    FlatIconKind.STATS_ALL -> Icons.AutoMirrored.Rounded.ViewList
    FlatIconKind.STATS_TODAY -> Icons.Rounded.Schedule
    FlatIconKind.STATS_WEEK -> Icons.Rounded.BarChart
    FlatIconKind.STATS_YEAR -> Icons.Rounded.DonutLarge
    FlatIconKind.OTHER -> Icons.Rounded.Category
    FlatIconKind.FONT -> Icons.Rounded.TextFields
    FlatIconKind.ACCOUNT -> Icons.Rounded.SwapVert
    FlatIconKind.CATEGORIES -> Icons.Rounded.Category
    FlatIconKind.EXPORT -> Icons.Rounded.IosShare
    FlatIconKind.BACKUP -> Icons.Rounded.RestorePage
    FlatIconKind.FOLDER -> Icons.Rounded.FolderOpen
    FlatIconKind.VISIBILITY -> Icons.Rounded.Visibility
    FlatIconKind.CLEANUP -> Icons.Rounded.CleaningServices
    FlatIconKind.INFO -> Icons.Rounded.Info
    FlatIconKind.OCR -> Icons.Rounded.DocumentScanner
    FlatIconKind.MODEL_SETTINGS -> Icons.Rounded.Tune
    FlatIconKind.HISTORY -> Icons.Rounded.History
    FlatIconKind.IMAGE_IMPORT -> Icons.Rounded.AddPhotoAlternate
}

/** Permanent category artwork: a crown for membership, a gold VIP badge for other memberships. */
private val MembershipCrownIcon by lazy {
    ImageVector.Builder("MembershipCrown", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 7f); lineTo(7.5f, 10.5f); lineTo(12f, 4f)
            lineTo(16.5f, 10.5f); lineTo(21f, 7f); lineTo(19f, 17f)
            lineTo(5f, 17f); close()
            moveTo(5.5f, 19f); lineTo(18.5f, 19f)
            quadTo(19f, 19f, 19f, 19.5f); lineTo(19f, 20.5f)
            quadTo(19f, 21f, 18.5f, 21f); lineTo(5.5f, 21f)
            quadTo(5f, 21f, 5f, 20.5f); lineTo(5f, 19.5f)
            quadTo(5f, 19f, 5.5f, 19f); close()
        }
    }.build()
}

private val MemberVipIcon by lazy {
    // User reference: dark circular badge, angular V, smaller IP at the lower right.
    // Letter outlines are fixed artwork so system fonts cannot change the mark.
    ImageVector.Builder("MemberGoldVip", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color(0xFF272635))) {
            moveTo(23f, 12f)
            arcTo(11f, 11f, 0f, true, true, 1f, 12f)
            arcTo(11f, 11f, 0f, true, true, 23f, 12f); close()
        }
        path(fill = SolidColor(Color(0xFFFFD54F))) {
            moveTo(5.5f, 6f); lineTo(9.375f, 6f); lineTo(9.375f, 10.875f)
            lineTo(14.375f, 6f); lineTo(18.5f, 6f); lineTo(6.5f, 18f)
            lineTo(6.5f, 7.25f); lineTo(5.5f, 7.25f); close()
            moveTo(12.5f, 12.875f); lineTo(13.625f, 12.875f)
            lineTo(13.625f, 18f); lineTo(12.5f, 18f); close()
        }
        path(fill = SolidColor(Color(0xFFFFD54F)), pathFillType = PathFillType.EvenOdd) {
            moveTo(14.5f, 12.875f); lineTo(17.1f, 12.875f)
            curveTo(19.7f, 12.875f, 19.7f, 16.2f, 17.1f, 16.2f)
            lineTo(15.625f, 16.2f); lineTo(15.625f, 18f); lineTo(14.5f, 18f); close()
            moveTo(15.625f, 13.875f); lineTo(17f, 13.875f)
            curveTo(18.15f, 13.875f, 18.15f, 15.2f, 17f, 15.2f)
            lineTo(15.625f, 15.2f); close()
        }
    }.build()
}

/** Authentic brand assets keep their colors; monochrome marks use their black/white variant. */
internal fun brandIconResource(kind: FlatIconKind, dark: Boolean = false): Int? = when (kind) {
    FlatIconKind.WECHAT -> com.nanzhufeng.expensecapture.R.drawable.brand_wechat
    FlatIconKind.ALIPAY -> com.nanzhufeng.expensecapture.R.drawable.brand_alipay
    FlatIconKind.TAOBAO -> com.nanzhufeng.expensecapture.R.drawable.brand_taobao
    FlatIconKind.MEITUAN -> com.nanzhufeng.expensecapture.R.drawable.brand_meituan
    FlatIconKind.PINDUODUO -> com.nanzhufeng.expensecapture.R.drawable.brand_pinduoduo
    FlatIconKind.JD_BAG -> com.nanzhufeng.expensecapture.R.drawable.brand_jd
    FlatIconKind.CHATGPT -> com.nanzhufeng.expensecapture.R.drawable.brand_openai
    FlatIconKind.CLAUDE -> com.nanzhufeng.expensecapture.R.drawable.brand_claude
    FlatIconKind.APPLE -> com.nanzhufeng.expensecapture.R.drawable.brand_apple
    FlatIconKind.OPENROUTER -> if (dark) com.nanzhufeng.expensecapture.R.drawable.brand_openrouter_dark
        else com.nanzhufeng.expensecapture.R.drawable.brand_openrouter
    FlatIconKind.KUGOU -> com.nanzhufeng.expensecapture.R.drawable.brand_kugou
    FlatIconKind.KNOWLEDGE_PLANET -> com.nanzhufeng.expensecapture.R.drawable.brand_knowledge_planet
    else -> null
}

/** Shared category artwork for grids, editors, ledger rows and summaries. */
internal fun categoryIconResource(kind: FlatIconKind): Int? = when (kind) {
    FlatIconKind.GROUP_MEAL -> com.nanzhufeng.expensecapture.R.drawable.category_takeaway_bag
    FlatIconKind.FRUIT -> com.nanzhufeng.expensecapture.R.drawable.category_snack_fruit
    FlatIconKind.MEAL -> com.nanzhufeng.expensecapture.R.drawable.category_daily_meal
    FlatIconKind.ENTERTAINMENT -> com.nanzhufeng.expensecapture.R.drawable.category_entertainment
    FlatIconKind.NETWORK -> com.nanzhufeng.expensecapture.R.drawable.category_communication
    FlatIconKind.FINANCE -> com.nanzhufeng.expensecapture.R.drawable.category_finance_insurance
    FlatIconKind.LEISURE -> com.nanzhufeng.expensecapture.R.drawable.category_leisure
    FlatIconKind.CERTIFICATE -> com.nanzhufeng.expensecapture.R.drawable.category_exam_certificate
    FlatIconKind.REFERENCE -> com.nanzhufeng.expensecapture.R.drawable.category_professional_reference
    FlatIconKind.RED_ENVELOPE -> com.nanzhufeng.expensecapture.R.drawable.category_red_packet
    FlatIconKind.PARTY -> com.nanzhufeng.expensecapture.R.drawable.category_gathering
    FlatIconKind.ORGANIZATION -> com.nanzhufeng.expensecapture.R.drawable.category_membership_dues
    FlatIconKind.SOCIAL_EXCHANGE -> com.nanzhufeng.expensecapture.R.drawable.category_social_exchange
    FlatIconKind.OTHER_EXPENSE -> com.nanzhufeng.expensecapture.R.drawable.category_misc_expense
    FlatIconKind.FREELANCE_INCOME -> com.nanzhufeng.expensecapture.R.drawable.category_freelance_income
    else -> null
}

// Solid square brand tiles share one corner recipe across every FlatIcon consumer.
private val brandTileShape = RoundedCornerShape(percent = 20)
private fun FlatIconKind.hasSquareBrandTile(): Boolean = when (this) {
    FlatIconKind.KUGOU, FlatIconKind.PINDUODUO, FlatIconKind.KNOWLEDGE_PLANET -> true
    else -> false
}

@Composable
fun FlatIcon(
    kind: FlatIconKind,
    color: Color,
    modifier: Modifier = Modifier,
    useIntrinsicPalette: Boolean = true
) {
    val iconScale = LocalAppIconScale.current * when (kind) {
        FlatIconKind.CURRENCY_CNY, FlatIconKind.CURRENCY_USD, FlatIconKind.CURRENCY_HKD -> 0.70f
        else -> 1f
    }
    val brand = brandIconResource(kind, com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens.current.isDark)
    if (brand != null) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(brand), contentDescription = null,
            modifier = modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                .then(if (kind.hasSquareBrandTile()) Modifier.clip(brandTileShape) else Modifier),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            // App skin can differ from Android's night configuration. Keep official
            // monochrome marks readable in either case without applying the accent.
            colorFilter = if (kind == FlatIconKind.APPLE || kind == FlatIconKind.CHATGPT) {
                androidx.compose.ui.graphics.ColorFilter.tint(
                    if (com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens.current.isDark) Color.White else Color.Black
                )
            } else null
        )
        return
    }
    val categoryArtwork = categoryIconResource(kind)
    if (categoryArtwork != null) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(categoryArtwork),
            contentDescription = null,
            tint = when {
                !useIntrinsicPalette -> color
                kind == FlatIconKind.FRUIT || kind == FlatIconKind.RED_ENVELOPE -> Color.Unspecified // Preserve semantic two-tone artwork.
                else -> iconPrimaryColor(kind, color)
            },
            modifier = modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
        )
        return
    }
    Icon(
        imageVector = checkNotNull(flatIconImage(kind)),
        contentDescription = null,
        tint = if (kind == FlatIconKind.MEMBER_CARD) Color.Unspecified
            else if (useIntrinsicPalette) iconPrimaryColor(kind, color) else color,
        modifier = modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
    )
}

internal fun iconPrimaryColor(kind: FlatIconKind, fallback: Color): Color = when (kind) {
    FlatIconKind.RED_ENVELOPE -> Color(0xFFE39745)
    FlatIconKind.PARTY -> Color(0xFFE39745)
    FlatIconKind.ORGANIZATION -> Color(0xFFE39745)
    FlatIconKind.SOCIAL_EXCHANGE -> Color(0xFFE39745)
    FlatIconKind.BONUS -> Color(0xFFE39745)
    FlatIconKind.HOSPITAL -> Color(0xFF587B79)
    FlatIconKind.CHECKUP -> Color(0xFF587B79)
    FlatIconKind.HEALTH_SUPPLIES -> Color(0xFF587B79)
    FlatIconKind.FINANCE -> Color(0xFF587B79)
    FlatIconKind.INVESTMENT_LOSS -> Color(0xFF587B79)
    FlatIconKind.FINE -> Color(0xFF587B79)
    FlatIconKind.TAX -> Color(0xFF587B79)
    FlatIconKind.LOAN -> Color(0xFF587B79)
    FlatIconKind.PHONE -> Color(0xFF526FC2)
    FlatIconKind.BROADBAND -> Color(0xFF526FC2)
    FlatIconKind.NETWORK_SERVICE -> Color(0xFF526FC2)
    FlatIconKind.NETWORK -> Color(0xFF526FC2)
    FlatIconKind.CHARITY -> Color(0xFFC47D4C)
    FlatIconKind.TEMPLE -> Color(0xFFC47D4C)
    FlatIconKind.COMMUNITY_SUPPORT -> Color(0xFFC47D4C)
    FlatIconKind.RENT -> Color(0xFF6C8270)
    FlatIconKind.LIVING_BILLS -> Color(0xFF8B7468)
    FlatIconKind.CLOTHING -> Color(0xFFD95F82)
    FlatIconKind.SHOPPING_CART -> Color(0xFFE08B3E)
    FlatIconKind.MEMBER_CARD -> Color(0xFFFFD54F)
    FlatIconKind.LEISURE -> Color(0xFF7E6BE8)
    FlatIconKind.DIGITAL_CONTENT -> Color(0xFF8C58E8)
    FlatIconKind.LEARNING -> Color(0xFF5C78DB)
    FlatIconKind.OTHER_EXPENSE -> Color(0xFF798487)
    FlatIconKind.LOSS -> Color(0xFFB46B64)
    FlatIconKind.INCOME -> Color(0xFF637E79)
    FlatIconKind.GIFT_INCOME -> Color(0xFF637E79)
    FlatIconKind.WINDFALL -> Color(0xFF637E79)

    FlatIconKind.OPENROUTER, FlatIconKind.KUGOU, FlatIconKind.KNOWLEDGE_PLANET -> fallback
    FlatIconKind.FOOD -> Color(0xFFE47A42)
    FlatIconKind.BREAKFAST -> Color(0xFFD99A32)
    FlatIconKind.MEAL -> Color(0xFFC55F46)
    FlatIconKind.DRINK -> Color(0xFF587B79)
    FlatIconKind.FRUIT -> Color(0xFF7A8366)
    FlatIconKind.GROUP_MEAL -> Color(0xFFB56B52)
    FlatIconKind.TRANSPORT -> Color(0xFF4F8FD8)
    FlatIconKind.CAR -> Color(0xFF3D78B8)
    FlatIconKind.TRAIN -> Color(0xFF6879C7)
    FlatIconKind.PLANE -> Color(0xFF4C9CB7)
    FlatIconKind.FUEL -> Color(0xFFC17847)
    FlatIconKind.BIKE -> Color(0xFF637E79)
    FlatIconKind.HOME -> Color(0xFF6C8270)
    FlatIconKind.WATER -> Color(0xFF3B9DBB)
    FlatIconKind.REPAIR -> Color(0xFFC58545)
    FlatIconKind.SOFA -> Color(0xFF8B7468)
    FlatIconKind.SHOPPING_BAG -> Color(0xFFD95F82)
    FlatIconKind.JD_BAG -> Color(0xFFC8525A)
    FlatIconKind.DEVICE -> Color(0xFF526FC2)
    FlatIconKind.BOTTLE -> Color(0xFF9A6BC0)
    FlatIconKind.BOX -> Color(0xFFC77A43)
    FlatIconKind.MEMBERSHIP -> Color(0xFFE0A51B)
    FlatIconKind.AI_KNOT -> Color(0xFFF28C28)
    FlatIconKind.CHATGPT -> Color(0xFF587B70)
    FlatIconKind.CLAUDE -> Color(0xFFE06B3C)
    FlatIconKind.APPLE -> Color(0xFF4A5362)
    FlatIconKind.MUSIC -> Color(0xFF8C58E8)
    FlatIconKind.PLANET -> Color(0xFF6B63D9)
    FlatIconKind.ENTERTAINMENT, FlatIconKind.GAME, FlatIconKind.MOVIE, FlatIconKind.TRAVEL -> Color(0xFF7E6BE8)
    FlatIconKind.BOOK -> Color(0xFF5C78DB)
    FlatIconKind.COURSE -> Color(0xFF428FC8)
    FlatIconKind.CERTIFICATE -> Color(0xFFB06AC9)
    FlatIconKind.REFERENCE -> Color(0xFF587B79)
    FlatIconKind.STUDY_TOOL, FlatIconKind.TOOL, FlatIconKind.FREELANCE_INCOME -> Color(0xFFE18B45)
    FlatIconKind.SOCIAL, FlatIconKind.GIFT -> Color(0xFFE39745)
    FlatIconKind.HEALTH, FlatIconKind.MEDICINE, FlatIconKind.SHIELD -> Color(0xFF587B79)
    FlatIconKind.DONATION -> Color(0xFFC47D4C)
    FlatIconKind.INCOME_WORK, FlatIconKind.INCOME_INVEST, FlatIconKind.INCOME_INTEREST, FlatIconKind.LUCK -> Color(0xFF637E79)
    FlatIconKind.MANUAL_PEN -> Color(0xFF67878A)
    FlatIconKind.WECHAT -> Color(0xFF658271)
    FlatIconKind.ALIPAY -> Color(0xFF3D8FEA)
    FlatIconKind.BANK_CARD -> Color(0xFF6D67D8)
    FlatIconKind.CREDIT_CARD -> Color(0xFFE65B71)
    FlatIconKind.MEITUAN -> Color(0xFFE5A13F)
    FlatIconKind.TAOBAO -> Color(0xFFE98234)
    FlatIconKind.PINDUODUO -> Color(0xFFE45865)
    FlatIconKind.TABLE_FILE -> Color(0xFFE08B3E)
    FlatIconKind.CURRENCY_CNY -> Color(0xFFE16C45)
    FlatIconKind.CURRENCY_USD -> Color(0xFF637E79)
    FlatIconKind.CURRENCY_HKD -> Color(0xFFD55C95)
    FlatIconKind.CALENDAR, FlatIconKind.DATE_TODAY, FlatIconKind.DATE_YESTERDAY,
    FlatIconKind.DATE_DAY_BEFORE, FlatIconKind.DATE_MONTH_START -> Color(0xFF4F93DF)
    FlatIconKind.STATS_ALL -> Color(0xFF5B87D8)
    FlatIconKind.STATS_TODAY -> Color(0xFFE06A65)
    FlatIconKind.STATS_WEEK -> Color(0xFFE0953E)
    FlatIconKind.STATS_YEAR -> Color(0xFF637E79)
    else -> fallback
}
