package com.jigsawworld.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jigsawworld.app.R
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawSpacing

/** Celebration card for completing every daily challenge in a month. */
@Composable
fun MonthlyRewardDialog(
    coins: Int,
    balance: Int,
    onDismiss: () -> Unit,
) {
    var dismissed by remember(coins, balance) { mutableStateOf(false) }
    if (dismissed) return
    Dialog(onDismissRequest = {
        dismissed = true
        onDismiss()
    }) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = JigsawColors.CandyCream),
        ) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_coin),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(76.dp),
                )
                Text(
                    text = stringResource(R.string.monthly_reward_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = JigsawColors.CandyInk,
                )
                Text(
                    text = stringResource(R.string.monthly_reward_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Text(
                    text = stringResource(R.string.monthly_reward_coins),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFB45309),
                )
                Text(
                    text = stringResource(R.string.coins_balance, balance),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = JigsawColors.CandyPurpleDeep,
                )
                Button(
                    onClick = {
                        dismissed = true
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.monthly_reward_ok))
                }
            }
        }
    }
}

