package ua.kinoteka.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.TitleBrowseMode
import ua.kinoteka.app.data.model.TitleBrowseRequest
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleBrowseBottomSheet(
    request: TitleBrowseRequest,
    personalFilmsById: Map<String, FilmEntity> = emptyMap(),
    sharedFilmIds: Set<String> = emptySet(),
    peerFilmIds: Set<String> = emptySet(),
    onLoad: suspend (TitleBrowseRequest) -> Result<List<TmdbSearchResult>>,
    onOpenTitle: (tmdbId: Int, mediaType: String) -> Unit,
    onQuickAdd: (suspend (TmdbSearchResult) -> Result<Unit>)? = null,
    onToggleFavorite: ((FilmEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isLoading by remember(request) { mutableStateOf(true) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }
    var items by remember(request) { mutableStateOf<List<TmdbSearchResult>>(emptyList()) }
    var retryToken by remember(request) { mutableIntStateOf(0) }
    var addingIds by remember(request) { mutableStateOf<Set<String>>(emptySet()) }
    var locallyAddedIds by remember(request) { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(request, retryToken) {
        isLoading = true
        errorMessage = null
        val res = onLoad(request)
        isLoading = false
        res.fold(
            onSuccess = { list -> items = list },
            onFailure = { err -> errorMessage = err.message ?: "Не вдалося завантажити список" }
        )
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val dividerAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 0.55f else 0f,
        animationSpec = tween(180),
        label = "browseHeaderDivider"
    )
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val subtitle = when (request.mode) {
        TitleBrowseMode.PERSON -> "Фільмографія"
        TitleBrowseMode.NETWORK -> "Серіали платформи"
        TitleBrowseMode.STUDIO -> "Фільми студії"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        contentWindowInsets = { WindowInsets(0) }
    ) {
        SyncDialogWindowSystemBars()
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sticky opaque header matching app screens with scroll-triggered divider
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = request.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (isScrolled) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha),
                thickness = 1.dp
            )

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 28.dp + bottomInset),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Завантаження...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                !errorMessage.isNullOrBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp + bottomInset),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { retryToken++ },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Спробувати ще")
                        }
                    }
                }

                items.isEmpty() -> {
                    Text(
                        text = "Нічого не знайдено",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 20.dp,
                            bottom = 24.dp + bottomInset
                        )
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 16.dp + bottomInset
                        )
                    ) {
                        items(
                            items = items,
                            key = { it.compositeId }
                        ) { item ->
                            val existingFilm = personalFilmsById[item.compositeId]
                            val isAdded = existingFilm != null || item.compositeId in locallyAddedIds
                            val isAdding = item.compositeId in addingIds
                            val isShared = item.compositeId in sharedFilmIds ||
                                (item.tmdbId > 0 && item.tmdbId.toString() in sharedFilmIds) ||
                                item.compositeId in peerFilmIds ||
                                (item.tmdbId > 0 && item.tmdbId.toString() in peerFilmIds)
                            val cardShape = RoundedCornerShape(12.dp)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .clickable {
                                        onDismiss()
                                        onOpenTitle(item.tmdbId, item.mediaType)
                                    },
                                shape = cardShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PosterImage(
                                        posterUrl = item.posterUrl,
                                        title = item.title,
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.category.labelUk,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            item.year?.let { y ->
                                                Text(
                                                    text = "· $y",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Formatters.formatImdbRating(item.voteAverage)?.let { r ->
                                                ImdbRatingInline(ratingText = r, labelSuffix = "")
                                            }
                                        }
                                        if (isShared || isAdded) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isShared) {
                                                    SharedBadge()
                                                }
                                                if (existingFilm != null) {
                                                    val statusLabel = when {
                                                        existingFilm.isWatched -> "Переглянуто"
                                                        existingFilm.inWatchlist -> "У «Подивитись»"
                                                        existingFilm.customLists.isNotEmpty() -> existingFilm.customLists.first()
                                                        else -> "У бібліотеці"
                                                    }
                                                    Text(
                                                        text = statusLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                } else if (isAdded) {
                                                    Text(
                                                        text = "У бібліотеці",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.width(4.dp))
                                    if (existingFilm != null && onToggleFavorite != null) {
                                        FavoriteFlameButton(
                                            isFavorite = existingFilm.isFavorite,
                                            onToggle = { onToggleFavorite(existingFilm) }
                                        )
                                    }
                                    if (isAdded) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "У бібліотеці",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp)
                                                .size(20.dp)
                                        )
                                    } else if (onQuickAdd != null) {
                                        val addShape = RoundedCornerShape(10.dp)
                                        Surface(
                                            shape = addShape,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(addShape)
                                                .clickable(enabled = !isAdding) {
                                                    scope.launch {
                                                        addingIds = addingIds + item.compositeId
                                                        val res = onQuickAdd(item)
                                                        addingIds = addingIds - item.compositeId
                                                        if (res.isSuccess) {
                                                            locallyAddedIds = locallyAddedIds + item.compositeId
                                                        }
                                                    }
                                                }
                                        ) {
                                            androidx.compose.foundation.layout.Box(
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isAdding) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Додати",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
