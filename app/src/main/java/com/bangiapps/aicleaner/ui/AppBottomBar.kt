package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bangiapps.aicleaner.ads.BannerAd
import com.bangiapps.aicleaner.ads.rememberBannerHolder
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.PageBg

/**
 * Bottom of the app shell: on the tabs, the banner (when allowed) above the
 * black tab bar; on detail screens, only the banner. At least 24 dp separate
 * the banner from any action.
 */
@Composable
internal fun AppBottomBar(
    detailScreenOpen: Boolean,
    bannerAllowed: Boolean,
    cardNavigationArea: Boolean = false,
    selectedTabIndex: Int,
    onSelectTab: (Int) -> Unit,
) {
    val banner = rememberBannerHolder()
    if (!detailScreenOpen) {
        // Faz 5: black bottom menu; the selected tab is a dark pill with Accent.
        Column {
            // The gap is page colour, so no empty black strip shows above the banner.
            if (bannerAllowed) Spacer(Modifier.fillMaxWidth().height(24.dp).background(PageBg))
            Column(
                modifier = Modifier
                    .background(CardBg)
                    .navigationBarsPadding(),
            ) {
                if (bannerAllowed) BannerAd(banner)
                NavigationBar(containerColor = CardBg, contentColor = OnCard, tonalElevation = 0.dp) {
                    AppTab.entries.forEachIndexed { index, tab ->
                        val title = stringResource(tab.titleRes)
                        NavigationBarItem(
                            selected = selectedTabIndex == index,
                            onClick = { onSelectTab(index) },
                            icon = { Icon(tab.icon, contentDescription = title) },
                            label = { Text(title, fontWeight = AppWeights.Strong) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                unselectedIconColor = OnCardSoft,
                                unselectedTextColor = OnCardSoft,
                                indicatorColor = CardChip,
                            ),
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .background(if (cardNavigationArea) CardBg else PageBg)
                .navigationBarsPadding(),
        ) {
            if (bannerAllowed) {
                Spacer(Modifier.height(24.dp))
                BannerAd(banner)
            }
        }
    }
}
