package com.jigsawworld.app.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.feature.gameplay.formatElapsed
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing
import com.jigsawworld.app.ui.theme.JigsawWorldTheme

@Composable
fun HomeScreen(
    onResumeLevel: (String) -> Unit,
    onBrowseCollections: () -> Unit,
    onOpenDaily: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory { initializer { HomeViewModel(application) } },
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
            .padding(horizontal = JigsawSpacing.Xl, vertical = JigsawSpacing.Xxl),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xl),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_3d_mascot),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Image(
            painter = painterResource(R.drawable.ic_3d_hero),
            contentDescription = stringResource(R.string.home_hero_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(760f / 434f)
                .clip(RoundedCornerShape(JigsawRadii.Panel)),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
            ) {
                Text(
                    text = stringResource(R.string.home_continue_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val levelId = state.continueLevelId
                if (levelId != null) {
                    Text(
                        text = stringResource(R.string.home_continue_in_progress, state.continueTitle, state.continuePieces),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { onResumeLevel(levelId) }, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.home_continue_resume))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.home_continue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onBrowseCollections) {
                        Text(text = stringResource(R.string.home_continue_browse))
                    }
                }
                Text(
                    text = stringResource(R.string.home_levels_completed, state.completedLevels),
                    style = MaterialTheme.typography.labelSmall,
                    color = JigsawColors.TextSecondary,
                )
            }
        }

        Card(
            onClick = onOpenDaily,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.daily_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.dailyDone) {
                        Text(
                            text = stringResource(R.string.daily_done_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = JigsawColors.Success,
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.daily_home_summary,
                        state.dailyCollection,
                        state.dailyPieces,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (state.dailyDone) {
                        stringResource(R.string.daily_completed_time, formatElapsed(state.dailyElapsedMillis))
                    } else {
                        pluralStringResource(R.plurals.daily_streak, state.dailyStreak, state.dailyStreak)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = JigsawColors.TextSecondary,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    JigsawWorldTheme {
        HomeScreen(onResumeLevel = {}, onBrowseCollections = {}, onOpenDaily = {})
    }
}
