package dev.graphite.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.graphite.launcher.AppEntry
import dev.graphite.launcher.Category
import dev.graphite.launcher.HomeLayout

/** Ranks matches: label starts with the query, then a word starts with it, then anywhere, then package name. */
fun searchApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return apps.mapNotNull { app ->
        val label = app.label.lowercase()
        val rank = when {
            label.startsWith(q) -> 0
            label.split(' ', '-', '_', '.').any { it.startsWith(q) } -> 1
            q in label -> 2
            q in app.packageName.lowercase() -> 3
            else -> return@mapNotNull null
        }
        rank to app
    }.sortedWith(compareBy<Pair<Int, AppEntry>> { it.first }.thenBy { it.second.label.lowercase() })
        .map { it.second }
}

@Composable
fun Drawer(
    apps: List<AppEntry>,
    badges: Set<String>,
    query: String,
    onQuery: (String) -> Unit,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    focusRequester: FocusRequester,
    actions: AppActions,
    onWebSearch: (String) -> Unit,
    onSettings: () -> Unit,
    onToggleGrouping: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettings.current
    val columns = settings.columns
    val iconSize = HomeLayout.iconDp(settings.iconSize, columns).dp
    val gridState = rememberLazyGridState()

    val grouped = remember(apps) {
        Category.entries.mapNotNull { c -> apps.filter { it.category == c }.takeIf { it.isNotEmpty() }?.let { c to it } }
    }
    val results = remember(apps, query) { searchApps(apps, query) }
    val searching = query.isNotBlank()

    LaunchedEffect(selected, searching, settings.groupDrawer) { gridState.scrollToItem(0) }

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        Box(
            Modifier
                .padding(top = 10.dp, bottom = 12.dp)
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .background(G.TextFaint.copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            SearchField(
                query = query,
                onQuery = onQuery,
                focusRequester = focusRequester,
                onGo = { results.firstOrNull()?.let { actions.launch(it, null) } ?: onWebSearch(query) },
                modifier = Modifier.weight(1f),
            )
            RoundButton(onClick = onSettings, label = "Launcher settings") {
                Icon(Icons.Outlined.Settings, null, tint = G.TextDim, modifier = Modifier.size(20.dp))
            }
        }

        if (!searching) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            ) {
                item(key = "all") { Chip("All", selected == null, { onSelect(null) }) }
                items(grouped, key = { it.first.name }) { (category, list) ->
                    Chip("${category.title}  ${list.size}", selected == category, { onSelect(category) })
                }
            }
        }

        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottom),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                searching -> {
                    items(results, key = { it.key }) { app ->
                        AppCell(app, iconSize, true, app.packageName in badges, actions)
                    }
                    item(key = "web", span = { GridItemSpan(maxLineSpan) }) {
                        WebSearchRow(query.trim(), results.isEmpty()) { onWebSearch(query.trim()) }
                    }
                }

                selected != null -> {
                    val list = grouped.firstOrNull { it.first == selected }?.second.orEmpty()
                    items(list, key = { it.key }) { app ->
                        AppCell(app, iconSize, true, app.packageName in badges, actions)
                    }
                }

                settings.groupDrawer -> grouped.forEach { (category, list) ->
                    item(key = "h:${category.name}", span = { GridItemSpan(maxLineSpan) }) {
                        SectionLabel(
                            text = category.title,
                            trailing = list.size.toString(),
                            modifier = Modifier.padding(start = 10.dp, top = 18.dp, bottom = 4.dp),
                        )
                    }
                    items(list, key = { category.name + it.key }) { app ->
                        AppCell(app, iconSize, true, app.packageName in badges, actions)
                    }
                }

                else -> items(apps, key = { it.key }) { app ->
                    AppCell(app, iconSize, true, app.packageName in badges, actions)
                }
            }
            if (!searching && selected == null) {
                item(key = "mode", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = if (settings.groupDrawer) "Show as A–Z list" else "Group by category",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleGrouping)
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    focusRequester: FocusRequester,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    val accent = MaterialTheme.colorScheme.primary
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = TextStyle(color = G.Text, fontSize = 16.sp),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(onSearch = { onGo() }),
        modifier = modifier.focusRequester(focusRequester),
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(shape)
                    .background(G.Glass)
                    .border(1.dp, G.Outline, shape)
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Outlined.Search, null, tint = accent, modifier = Modifier.size(20.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    if (query.isEmpty()) Text("Search apps", color = G.TextDim, fontSize = 16.sp)
                    inner()
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        "Clear search",
                        tint = G.TextDim,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onQuery("") }
                            .padding(4.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun RoundButton(onClick: () -> Unit, label: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(G.Glass)
            .border(1.dp, G.Outline, shape)
            .clickable(onClickLabel = label, onClick = onClick),
    ) { content() }
}

@Composable
private fun WebSearchRow(query: String, noMatches: Boolean, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
        if (noMatches) {
            Text(
                "No apps match \"$query\"",
                color = G.TextDim,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 10.dp, bottom = 10.dp),
            )
        }
        val shape = RoundedCornerShape(16.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(G.Glass)
                .border(1.dp, G.Outline, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(
                "Search the web for \"$query\"",
                color = G.Text,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
