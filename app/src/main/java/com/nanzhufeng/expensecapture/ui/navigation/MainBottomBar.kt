package com.nanzhufeng.expensecapture.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.softCircleShadow
import com.nanzhufeng.expensecapture.ui.common.softLayerShadow
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.isCompactPhoneWidth
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

internal fun bottomBarHorizontalInsetFor(width: Dp): Dp = when {
    width < 360.dp -> 8.dp
    isCompactPhoneWidth(width) -> 12.dp
    width < 440.dp -> 18.dp
    else -> 44.dp
}

internal fun bottomBarItemHorizontalPaddingFor(width: Dp): Dp = when {
    width < 360.dp -> 8.dp
    isCompactPhoneWidth(width) -> 12.dp
    width < 440.dp -> 18.dp
    else -> 30.dp
}

@Composable
internal fun MainBottomBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    onCreate: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val createContentColor = accessibleContentColor(
        background = colors.navSelected,
        lightCandidate = colors.textOnHeavy,
        darkCandidate = colors.textPrimary
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(74.dp)
    ) {
        val horizontalInset = bottomBarHorizontalInsetFor(maxWidth)
        val itemHorizontalPadding = bottomBarItemHorizontalPaddingFor(maxWidth)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalInset, vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .softLayerShadow(RoundedCornerShape(25.dp), elevation = 7.dp, ambientAlpha = 0x0A, spotAlpha = 0x16)
                    .clip(RoundedCornerShape(25.dp))
                    .background(colors.navContainer)
                    .border(1.dp, colors.textOnHeavy.copy(alpha = 0.14f), RoundedCornerShape(25.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BottomItem(MainTab.HOME, selectedTab, onSelect, itemHorizontalPadding)
                BottomItem(MainTab.LEDGER, selectedTab, onSelect, itemHorizontalPadding)
                Box(modifier = Modifier.size(58.dp))
                BottomItem(MainTab.REPORTS, selectedTab, onSelect, itemHorizontalPadding)
                BottomItem(MainTab.SETTINGS, selectedTab, onSelect, itemHorizontalPadding)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-13).dp)
                    .clickable(onClick = onCreate),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .softCircleShadow(elevation = 9.dp, ambientAlpha = 0x0E, spotAlpha = 0x20)
                        .clip(CircleShape)
                        .background(colors.navSelected)
                        .border(1.dp, colors.textOnHeavy.copy(alpha = 0.34f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = createContentColor)
                }
            }
        }
    }
}

@Composable
private fun BottomItem(
    tab: MainTab,
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    itemHorizontalPadding: Dp
) {
    val colors = LocalAppSkinTokens.current
    val selected = selectedTab == tab
    val itemBackground = if (selected) colors.navSelected else Color.Transparent
    val itemContentColor = accessibleContentColor(
        background = if (selected) itemBackground else colors.navContainer,
        lightCandidate = colors.textOnHeavy,
        darkCandidate = colors.textPrimary
    )
    Text(
        text = tab.label,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(itemBackground)
            .clickable { onSelect(tab) }
            .padding(horizontal = itemHorizontalPadding, vertical = 9.dp),
        color = itemContentColor,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
    )
}
