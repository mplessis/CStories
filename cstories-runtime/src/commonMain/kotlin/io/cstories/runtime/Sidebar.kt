package io.cstories.runtime

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.cstories.runtime.resources.Res
import io.cstories.runtime.resources.home_title
import io.cstories.runtime.resources.logo
import io.cstories.runtime.resources.promo_copied_button
import io.cstories.runtime.resources.promo_description
import io.cstories.runtime.resources.promo_title
import io.cstories.runtime.resources.promo_watch_button
import io.cstories.runtime.resources.sidebar_group_story_count_description
import io.cstories.runtime.resources.sidebar_library_version
import io.cstories.runtime.resources.sidebar_library_version_number
import io.cstories.runtime.resources.sidebar_open_changelog
import io.cstories.runtime.resources.sidebar_search_placeholder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun Sidebar(
    tree: List<TreeNode>,
    selectedPath: List<String>?,
    onSelect: (StoryEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    Sidebar(
        tree = filterTree(tree, query),
        selectedPath = selectedPath,
        onSelect = onSelect,
        query = query,
        onQueryChange = { query = it },
        isHomeSelected = false,
        onHomeClick = null,
        modifier = modifier,
    )
}

/**
 * Sidebar with its search query hoisted, so the caller can filter other views
 * (e.g. the home page) with the same query. [tree] is expected to be already
 * filtered. When [onHomeClick] is set, a "Home" entry is shown and the logo
 * navigates to it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Sidebar(
    tree: List<TreeNode>,
    selectedPath: List<String>?,
    onSelect: (StoryEntry) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    isHomeSelected: Boolean,
    onHomeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    libraryName: String? = null,
    libraryVersion: String? = null,
    showWatchModePromo: Boolean = true,
    onChangelogClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .background(CStoriesColors.surface)
            .padding(horizontal = 14.dp, vertical = 20.dp),
    ) {
        Brand(onClick = onHomeClick)
        val versionLabel = libraryVersionLabel(libraryName, libraryVersion)
        if (versionLabel != null || onChangelogClick != null) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                versionLabel?.let { label ->
                    Text(
                        text = label,
                        color = CStoriesColors.textMuted,
                        fontSize = 12.sp,
                    )
                }
                onChangelogClick?.let { ChangelogButton(onClick = it) }
            }
        }
        Spacer(Modifier.height(18.dp))
        SearchField(
            value = query,
            onValueChange = onQueryChange,
        )
        if (onHomeClick != null) {
            Spacer(Modifier.height(18.dp))
            HomeRow(isSelected = isHomeSelected, onClick = onHomeClick)
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            val forceExpanded = query.isNotBlank()
            tree.forEach { node ->
                TreeNodeItem(
                    node = node,
                    path = listOf(node.name),
                    selectedPath = selectedPath,
                    onSelect = onSelect,
                    forceExpanded = forceExpanded,
                    depth = 0,
                )
            }
        }
        if (showWatchModePromo && !isHotReloadActive()) {
            Spacer(Modifier.height(14.dp))
            PromoCard()
        }
    }
}

@Composable
private fun ChangelogButton(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(CStoriesColors.primary.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.NewReleases,
            contentDescription = null,
            tint = CStoriesColors.primary,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = stringResource(Res.string.sidebar_open_changelog),
            color = CStoriesColors.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun libraryVersionLabel(libraryName: String?, libraryVersion: String?): AnnotatedString? {
    if (libraryName.isNullOrBlank() || libraryVersion.isNullOrBlank()) return null
    val version =
        stringResource(Res.string.sidebar_library_version_number, libraryVersion.removePrefix("v"))
    val label = stringResource(Res.string.sidebar_library_version, libraryName, version)
    val versionStart = label.lastIndexOf(version)
    return buildAnnotatedString {
        append(label)
        if (versionStart >= 0) {
            addStyle(
                SpanStyle(color = CStoriesColors.primary, fontWeight = FontWeight.Bold),
                versionStart,
                versionStart + version.length
            )
        }
    }
}

internal fun filterTree(tree: List<TreeNode>, query: String): List<TreeNode> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return tree

    fun filter(nodes: List<TreeNode>): List<TreeNode> = nodes.mapNotNull { node ->
        when (node) {
            is TreeNode.Leaf -> node.takeIf { it.name.lowercase().contains(needle) }
            is TreeNode.Group -> {
                if (node.name.lowercase().contains(needle)) {
                    node
                } else {
                    val filteredChildren = filter(node.children)
                    node.takeIf { filteredChildren.isNotEmpty() }
                        ?.copy(children = filteredChildren)
                }
            }
        }
    }

    return filter(tree)
}

@Composable
private fun Brand(onClick: (() -> Unit)?) {
    val clickModifier = if (onClick != null) {
        Modifier.clip(RoundedCornerShape(CStoriesRadii.sm)).clickable(onClick = onClick)
    } else {
        Modifier
    }
    Image(
        painter = painterResource(Res.drawable.logo),
        contentDescription = null,
        alignment = Alignment.CenterStart,
        modifier = Modifier
            .size(72.dp)
            .then(clickModifier),
    )
}

@Composable
private fun HomeRow(isSelected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.sm))
            .background(if (isSelected) CStoriesColors.primarySoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Home,
            contentDescription = null,
            tint = if (isSelected) CStoriesColors.primary else CStoriesColors.textFaint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(Res.string.home_title),
            color = if (isSelected) CStoriesColors.primary else CStoriesColors.textMuted,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    val textStyle = TextStyle(
        color = CStoriesColors.text,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.sm))
            .background(CStoriesColors.surfaceMuted)
            .border(1.dp, CStoriesColors.border, RoundedCornerShape(CStoriesRadii.sm))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(Res.string.sidebar_search_placeholder),
                style = textStyle.copy(color = CStoriesColors.textFaint),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle,
            cursorBrush = SolidColor(CStoriesColors.text),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}

@Composable
private fun TreeNodeItem(
    node: TreeNode,
    path: List<String>,
    selectedPath: List<String>?,
    onSelect: (StoryEntry) -> Unit,
    forceExpanded: Boolean,
    depth: Int,
) {
    when (node) {
        is TreeNode.Group -> {
            var userExpanded by remember(path) { mutableStateOf(!node.hasDirectStories) }
            LaunchedEffect(path, selectedPath) {
                if (isAncestorPath(path, selectedPath)) userExpanded = true
            }
            val expanded = userExpanded || forceExpanded
            val onToggle = { userExpanded = !expanded }
            val storyCount = node.storyCount()
            if (depth == 0) {
                CollectionHeaderRow(
                    name = node.name,
                    expanded = expanded,
                    onToggle = onToggle,
                    storyCount = storyCount,
                )
            } else {
                GroupHeaderRow(
                    name = node.name,
                    expanded = expanded,
                    onToggle = onToggle,
                    depth = depth,
                    storyCount = storyCount,
                )
            }
            if (expanded) {
                Row(
                    modifier = Modifier
                        .padding(start = 10.dp, bottom = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(CStoriesColors.borderSoft),
                    )
                    Column(
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        node.children.forEach { child ->
                            TreeNodeItem(
                                node = child,
                                path = path + child.name,
                                selectedPath = selectedPath,
                                onSelect = onSelect,
                                forceExpanded = forceExpanded,
                                depth = depth + 1,
                            )
                        }
                    }
                }
            }
        }

        is TreeNode.Leaf -> {
            val isSelected = node.entry.path == selectedPath
            LeafRow(
                name = node.name,
                isSelected = isSelected,
                onClick = { onSelect(node.entry) },
            )
        }
    }
}

@Composable
private fun CollectionHeaderRow(
    name: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    storyCount: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.sm))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        ChevronIcon(expanded = expanded, tint = CStoriesColors.textFaint)
        CollectionIcon(tint = CStoriesColors.textFaint)
        Text(
            text = name,
            color = CStoriesColors.textFaint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            modifier = Modifier.weight(1f),
        )
        StoryCountBadge(storyCount)
    }
}

@Composable
private fun GroupHeaderRow(
    name: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    depth: Int,
    storyCount: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.sm))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        val levelColors = CStoriesColors.groupLevelColors
        val tint = levelColors[(depth - 1) % levelColors.size]
        ChevronIcon(expanded = expanded, tint = CStoriesColors.textFaint)
        GroupIcon(tint = tint)
        Text(
            text = name,
            color = CStoriesColors.textMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        StoryCountBadge(storyCount)
    }
}

@Composable
private fun StoryCountBadge(count: Int) {
    val description =
        pluralStringResource(Res.plurals.sidebar_group_story_count_description, count, count)
    Text(
        text = count.toString(),
        color = CStoriesColors.textFaint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clearAndSetSemantics { contentDescription = description }
            .background(CStoriesColors.surfaceMuted, RoundedCornerShape(percent = 50))
            .padding(horizontal = 7.dp, vertical = 1.dp),
    )
}

@Composable
private fun LeafRow(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.sm))
            .background(if (isSelected) CStoriesColors.primarySoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (isSelected) CStoriesColors.primary else CStoriesColors.border),
        )
        Text(
            text = name,
            color = if (isSelected) CStoriesColors.primary else CStoriesColors.textMuted,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun PromoCard() {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val command = hotReloadCommand

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CStoriesRadii.md))
            .background(CStoriesColors.dark)
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.promo_title),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(Res.string.promo_description, command),
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                copied = true
                scope.launch {
                    clipboard.setPlainText(command)
                    delay(1500)
                    copied = false
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = CStoriesColors.primary),
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(vertical = 9.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (copied) stringResource(Res.string.promo_copied_button) else stringResource(
                    Res.string.promo_watch_button
                ),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
