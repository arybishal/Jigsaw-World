package com.jigsawworld.app.feature.daily

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.feature.gameplay.formatElapsed
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing

@Composable
fun DailyChallengeScreen(
    onBack: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: DailyChallengeViewModel = viewModel(
        factory = viewModelFactory { initializer { DailyChallengeViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = JigsawSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Lg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = JigsawSpacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = JigsawColors.TextPrimary,
                )
            }
            Text(
                text = stringResource(R.string.daily_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        if (state.loading) {
            Text(
                text = stringResource(R.string.common_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = JigsawColors.TextSecondary,
            )
            return@Column
        }

        val error = state.error
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            return@Column
        }

        Text(
            text = state.dateLabel,
            style = MaterialTheme.typography.titleMedium,
            color = JigsawColors.TextPrimary,
        )

        val image = rememberAssetImage(state.imagePath, targetWidth = 720)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(JigsawRadii.Panel))
                .background(JigsawColors.Divider),
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = stringResource(
                        R.string.daily_image_description,
                        state.collectionTitle,
                    ),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
            Text(
                text = stringResource(
                    R.string.daily_summary,
                    state.collectionTitle,
                    state.levelLabel,
                    state.pieceCount,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = JigsawColors.TextPrimary,
            )
            Text(
                text = stringResource(R.string.daily_same_all_day),
                style = MaterialTheme.typography.bodyMedium,
                color = JigsawColors.TextSecondary,
            )
            Text(
                text = pluralStringResource(R.plurals.daily_streak, state.streak, state.streak),
                style = MaterialTheme.typography.labelLarge,
                color = JigsawColors.Secondary,
            )
        }

        if (state.done) {
            Text(
                text = stringResource(R.string.daily_completed_time, formatElapsed(state.elapsedMillis)),
                style = MaterialTheme.typography.titleMedium,
                color = JigsawColors.Success,
            )
        }
        Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(
                    if (state.done) R.string.daily_play_again else R.string.daily_play
                ),
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = JigsawColors.Surface),
        ) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.daily_week_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = JigsawColors.TextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (day in state.week) {
                        WeekDay(day = day)
                    }
                }
            }
        }

        Box(modifier = Modifier.size(JigsawSpacing.Xxl))
    }
}

@Composable
private fun WeekDay(day: DailyDay) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
    ) {
        Text(
            text = day.letter,
            style = MaterialTheme.typography.labelMedium,
            color = JigsawColors.TextSecondary,
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (day.completed) JigsawColors.Success else JigsawColors.Divider),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (day.completed) "\u2713" else "",
                style = MaterialTheme.typography.labelLarge,
                color = JigsawColors.Surface,
            )
        }
        Text(
            text = if (day.isToday) stringResource(R.string.daily_today) else "",
            style = MaterialTheme.typography.labelSmall,
            color = JigsawColors.Primary,
        )
    }
}
