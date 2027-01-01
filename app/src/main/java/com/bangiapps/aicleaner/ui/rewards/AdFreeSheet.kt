package com.bangiapps.aicleaner.ui.rewards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.billing.AdFreeState
import com.bangiapps.aicleaner.billing.PurchaseNote
import com.bangiapps.aicleaner.ui.common.AppSheet
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SheetBody
import com.bangiapps.aicleaner.ui.common.SheetTitle
import com.bangiapps.aicleaner.ui.theme.OnCard

/** The one purchase of the app. The price is always the one Google Play gives; nothing opens by itself. */
@Composable
internal fun AdFreeSheet(state: AdFreeState, onBuy: () -> Unit, onRestore: () -> Unit, onDismiss: () -> Unit) {
    AppSheet(onDismiss = onDismiss) {
        Column(Modifier.testTag("ad-free-sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle(stringResource(if (state.owned) R.string.buy_owned else R.string.buy_title))
            if (!state.owned) {
                SheetBody(stringResource(R.string.buy_body))
                when {
                    state.pending -> SheetBody(stringResource(R.string.buy_pending), soft = true)
                    state.note == PurchaseNote.UNAVAILABLE -> SheetBody(stringResource(R.string.buy_unavailable), soft = true)
                    state.note == PurchaseNote.NOTHING_FOUND -> SheetBody(stringResource(R.string.buy_none), soft = true)
                }
                if (!state.pending) {
                    val price = state.price
                    PillButton(
                        text = if (price == null) stringResource(R.string.buy_title) else stringResource(R.string.buy_action, price),
                        onClick = onBuy,
                        style = PillStyle.PRIMARY,
                        enabled = price != null,
                        busy = state.busy,
                    )
                }
                LinkButton(stringResource(R.string.buy_restore), onClick = onRestore, color = OnCard, modifier = Modifier.fillMaxWidth())
                LinkButton(stringResource(R.string.action_not_now), onClick = onDismiss, color = OnCard, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
