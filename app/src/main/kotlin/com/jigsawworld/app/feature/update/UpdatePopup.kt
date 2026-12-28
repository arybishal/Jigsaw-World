package com.jigsawworld.app.feature.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.ui.components.CandyProgress
import com.jigsawworld.app.ui.theme.JigsawColors
import kotlinx.coroutines.launch

/** Update popup CARD (not a toast): Later / Update now, with download progress. */
@Composable
fun UpdatePopupCard(
    info: UpdateInfo,
    onLater: () -> Unit,
    onDismissedVersion: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val soundManager = (context.applicationContext as JigsawApplication).container.soundManager
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = { if (!downloading) onLater() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(JigsawColors.CandyCream)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(104.dp),
            )
            Text(
                text = stringResource(R.string.update_available_title),
                color = JigsawColors.CandyInk,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(
                    R.string.update_available_version,
                    info.version,
                    UpdateChecker.currentVersion(context),
                ),
                color = JigsawColors.CandyPurpleDeep,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (info.notes.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    Text(text = info.notes, color = JigsawColors.TextPrimary, fontSize = 14.sp)
                }
            }
            if (downloading) {
                CandyProgress(
                    fraction = progress / 100f,
                    fill = JigsawColors.CandyGreen,
                )
                Text(
                    text = stringResource(R.string.update_downloading, progress),
                    color = JigsawColors.CandyPurpleDeep,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                )
            }
            val currentError = error
            if (currentError != null) {
                Text(text = currentError, color = JigsawColors.Error, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .clickable(enabled = !downloading) {
                            soundManager.playButton()
                            onDismissedVersion(info.version)
                            onLater()
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.update_later),
                        color = JigsawColors.CandyPurpleDeep,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(JigsawColors.CandyGreen)
                        .clickable(enabled = !downloading) {
                            soundManager.playButton()
                            if (info.apkUrl == null) {
                                // No APK asset on the release: open the release page.
                                if (info.releaseUrl.isNotEmpty()) {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)),
                                    )
                                }
                                onLater()
                            } else if (!UpdateChecker.canInstall(context)) {
                                error = context.getString(R.string.update_allow_install)
                                UpdateChecker.openInstallPermissionSettings(context)
                            } else {
                                downloading = true
                                error = null
                                progress = 0
                                scope.launch {
                                    val file = UpdateChecker.downloadApk(context, info) { value ->
                                        progress = value
                                    }
                                    downloading = false
                                    if (file != null) {
                                        UpdateChecker.installApk(context, file)
                                        onLater()
                                    } else {
                                        error = context.getString(R.string.update_download_failed)
                                    }
                                }
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.update_now),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
}
