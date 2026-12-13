package ua.kinoteka.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.WatchTargetMode
import ua.kinoteka.app.data.remote.StreamingSearchResult
import ua.kinoteka.app.util.CloudStreamLauncher
import ua.kinoteka.app.util.ResolvedWatchTarget

/**
 * ModalBottomSheet for «Де подивитись»: concurrently searches 4 Ukrainian streaming sites
 * and routes CloudStream playback/search dynamically between local on-device CloudStream
 * and remote Android TV CloudStream based on [watchTargetMode].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhereToWatchBottomSheet(
    film: FilmEntity,
    onSearch: suspend (titleUk: String, originalTitle: String?, year: Int?) -> List<StreamingSearchResult>,
    onDismiss: () -> Unit,
    watchTargetMode: WatchTargetMode = WatchTargetMode.AUTO,
    onOpenOnTv: (suspend (directUrl: String, providerName: String) -> Result<Unit>)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val resolvedTarget = remember(context, watchTargetMode, onOpenOnTv != null) {
        CloudStreamLauncher.resolveTarget(
            context = context,
            mode = watchTargetMode,
            isTvPaired = onOpenOnTv != null
        )
    }

    var isLoading by remember(film.id) { mutableStateOf(true) }
    var results by remember(film.id) { mutableStateOf<List<StreamingSearchResult>>(emptyList()) }
    var retryCounter by remember(film.id) { mutableIntStateOf(0) }
    var sendingService by remember(film.id) { mutableStateOf<String?>(null) }
    var sentService by remember(film.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(film.id, retryCounter) {
        isLoading = true
        results = onSearch(film.titleUk, film.originalTitle.takeIf { it.isNotBlank() }, film.year)
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TravelExplore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Де подивитись",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = film.titleUk + (film.year?.let { " ($it)" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { if (!isLoading) retryCounter++ },
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Оновити пошук",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Dynamic CloudStream target launch button (local on-device vs remote TV)
            when (resolvedTarget) {
                is ResolvedWatchTarget.Local -> {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val launchRes = CloudStreamLauncher.launchLocal(
                                context = context,
                                titleUk = film.titleUk,
                                originalTitle = film.originalTitle
                            )
                            launchRes.fold(
                                onSuccess = { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "CloudStream не встановлено на цьому пристрої",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Відкрити в CloudStream (цей пристрій)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ResolvedWatchTarget.Tv -> {
                    if (onOpenOnTv != null) {
                        val primaryDirect = results.firstOrNull { it.isDirectLink } ?: results.firstOrNull()
                        val isSendingQuick = sendingService == "__quick_tv__"
                        Button(
                            onClick = {
                                if (sendingService != null) return@Button
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                sendingService = "__quick_tv__"
                                scope.launch {
                                    val res = onOpenOnTv(
                                        primaryDirect?.url.orEmpty(),
                                        primaryDirect?.serviceName ?: "CloudStream"
                                    )
                                    sendingService = null
                                    res.fold(
                                        onSuccess = {
                                            Toast.makeText(context, "Відправлено на ТБ: ${film.titleUk}", Toast.LENGTH_SHORT).show()
                                        },
                                        onFailure = { err ->
                                            Toast.makeText(context, err.message ?: "Помилка відправки на ТБ", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            },
                            enabled = sendingService == null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSendingQuick) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Надсилання на ТБ...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Відкрити в CloudStream (ТБ)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                ResolvedWatchTarget.None -> Unit
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Пошук на українських онлайн-кінотеатрах...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    results.forEach { item ->
                        val rowShape = RoundedCornerShape(14.dp)
                        Surface(
                            shape = rowShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (item.isDirectLink) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = item.serviceName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (item.isDirectLink) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        ) {
                                            Text(
                                                text = if (item.isDirectLink) "Пряме посилання" else "Пошук на сайті",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (item.isDirectLink) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.matchedTitle?.takeIf { item.isDirectLink } ?: item.domain,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.width(8.dp))

                                if (resolvedTarget is ResolvedWatchTarget.Tv && onOpenOnTv != null) {
                                    val isSendingThis = sendingService == item.serviceName
                                    val isSentThis = sentService == item.serviceName
                                    val tvBtnShape = RoundedCornerShape(10.dp)
                                    Surface(
                                        shape = tvBtnShape,
                                        color = if (isSentThis) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSentThis) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        ),
                                        tonalElevation = 0.dp,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(tvBtnShape)
                                            .clickable(enabled = sendingService == null) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                sendingService = item.serviceName
                                                sentService = null
                                                scope.launch {
                                                    val res = onOpenOnTv(item.url, item.serviceName)
                                                    sendingService = null
                                                    res.fold(
                                                        onSuccess = {
                                                            sentService = item.serviceName
                                                            Toast.makeText(
                                                                context,
                                                                "Відправлено на TV: ${item.serviceName}",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                            delay(2200)
                                                            if (sentService == item.serviceName) {
                                                                sentService = null
                                                            }
                                                        },
                                                        onFailure = { err ->
                                                            Toast.makeText(
                                                                context,
                                                                err.message ?: "Помилка відправки на TV",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    )
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when {
                                                isSendingThis -> CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                isSentThis -> Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Відправлено на TV",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                else -> Icon(
                                                    imageVector = Icons.Rounded.Tv,
                                                    contentDescription = "Відкрити на TV (${item.serviceName})",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }

                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Відкрити у браузері",
                                        tint = if (item.isDirectLink) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
