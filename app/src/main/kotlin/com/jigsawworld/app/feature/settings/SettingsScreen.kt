package com.jigsawworld.app.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.feature.update.UpdateChecker
import com.jigsawworld.app.feature.update.UpdateInfo
import com.jigsawworld.app.feature.update.UpdatePopupCard
import com.jigsawworld.app.feature.update.UpdateResult
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.theme.JigsawColors
import kotlinx.coroutines.launch

/**
 * Single Settings screen (reached only from the Home gear):
 * version, Check for updates, What's new, Creator credits.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    val version = remember { UpdateChecker.currentVersion(context) }
    val soundManager = (context.applicationContext as JigsawApplication).container.soundManager
    val soundSettings by soundManager.settings.collectAsStateWithLifecycle()

    CandyBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable {
                            soundManager.playButton()
                            onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", color = JigsawColors.CandyPurpleDeep, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(JigsawColors.CandyYellow)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = JigsawColors.CandyInk,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.semantics { heading() },
                )
            }

            SettingsCard {
                Text(
                    text = stringResource(R.string.settings_sound_title),
                    color = JigsawColors.CandyInk,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                )
                SoundToggleRow(
                    label = stringResource(R.string.settings_music),
                    note = stringResource(R.string.settings_music_note),
                    checked = soundSettings.musicEnabled,
                    onCheckedChange = { enabled ->
                        soundManager.setMusicEnabled(enabled)
                        soundManager.playButton()
                    },
                )
                SoundToggleRow(
                    label = stringResource(R.string.settings_sfx),
                    note = stringResource(R.string.settings_sfx_note),
                    checked = soundSettings.sfxEnabled,
                    // Turning effects on plays a confirmation inside the
                    // manager; turning them off is silent.
                    onCheckedChange = { enabled -> soundManager.setSfxEnabled(enabled) },
                )
            }

            SettingsCard {
                Text(
                    text = stringResource(R.string.settings_version, version),
                    color = JigsawColors.CandyInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = stringResource(R.string.settings_version_note),
                    color = JigsawColors.TextSecondary,
                    fontSize = 14.sp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(JigsawColors.CandyGreen)
                        .clickable(enabled = !checking) {
                            soundManager.playButton()
                            checking = true
                            status = null
                            scope.launch {
                                when (val result = UpdateChecker.check(context)) {
                                    is UpdateResult.Available -> pendingUpdate = result.info
                                    UpdateResult.UpToDate -> status =
                                        context.getString(R.string.update_up_to_date, version)
                                    UpdateResult.NoReleaseYet -> status =
                                        context.getString(R.string.update_no_release, version)
                                    is UpdateResult.Failed -> status = result.message
                                }
                                checking = false
                            }
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (checking) {
                            stringResource(R.string.update_checking)
                        } else {
                            stringResource(R.string.update_check_button)
                        },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                val currentStatus = status
                if (currentStatus != null) {
                    Text(
                        text = currentStatus,
                        color = JigsawColors.CandyPurpleDeep,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            SettingsCard {
                Text(
                    text = stringResource(R.string.settings_whats_new_title),
                    color = JigsawColors.CandyInk,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_whats_new_body),
                        color = JigsawColors.TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
            }

            SettingsCard {
                Text(
                    text = stringResource(R.string.settings_creator_title),
                    color = JigsawColors.CandyInk,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = stringResource(R.string.settings_creator_body),
                    color = JigsawColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                CreatorLink("🌐  bishalaryal.com.np") {
                    soundManager.playButton()
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://bishalaryal.com.np")))
                }
                CreatorLink("✉️  mail@bishalaryal.com.np") {
                    soundManager.playButton()
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:mail@bishalaryal.com.np")))
                }
                CreatorLink("☕  Buy me a coffee / Help me grow this project") {
                    soundManager.playButton()
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://paypal.me/vishalaryal")))
                }
                CreatorLink("★  Star Jigsaw World on GitHub") {
                    soundManager.playButton()
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/arybishal/Jigsaw-World")),
                    )
                }
            }
        }
    }

    val update = pendingUpdate
    if (update != null) {
        UpdatePopupCard(
            info = update,
            onLater = { pendingUpdate = null },
            onDismissedVersion = { dismissed -> UpdateChecker.dismiss(context, dismissed) },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(JigsawColors.CandyCream)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
    }
}

@Composable
private fun CreatorLink(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(
            text = label,
            color = JigsawColors.CandyPurpleDeep,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun SoundToggleRow(
    label: String,
    note: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = JigsawColors.CandyInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = note,
                color = JigsawColors.TextSecondary,
                fontSize = 13.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = JigsawColors.CandyGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = JigsawColors.CandyPurpleDeep.copy(alpha = 0.35f),
            ),
        )
    }
}
