package io.cstories.runtime

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.cstories.runtime.resources.Res
import io.cstories.runtime.resources.changelog_close
import io.cstories.runtime.resources.changelog_current
import io.cstories.runtime.resources.changelog_title
import org.jetbrains.compose.resources.stringResource

private val ChangelogDialogWidth = 720.dp
private const val ChangelogDialogMaxHeightRatio = 0.85f

/** One version of a `CHANGELOG.md`: its level-1 heading [title] and the Markdown below it. */
internal data class ChangelogRelease(
    val title: String,
    val markdown: String,
)

/** A parsed `CHANGELOG.md`: the optional text before the first version, then every version in file order. */
internal data class ChangelogDocument(
    val introduction: String?,
    val releases: List<ChangelogRelease>,
)

/**
 * Splits [markdown] on its level-1 headings (`# 1.2.0`), each one starting a
 * new release. Headings inside fenced code blocks are ignored.
 */
internal fun parseChangelog(markdown: String): ChangelogDocument {
    val introduction = mutableListOf<String>()
    val releases = mutableListOf<Pair<String, MutableList<String>>>()
    var inCodeFence = false

    markdown.lines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            inCodeFence = !inCodeFence
        }
        val title = if (!inCodeFence) releaseTitle(line) else null
        when {
            title != null -> releases += title to mutableListOf()
            releases.isEmpty() -> introduction += line
            else -> releases.last().second += line
        }
    }

    return ChangelogDocument(
        introduction = introduction.joinToString("\n").trim().ifEmpty { null },
        releases = releases.map { (title, lines) -> ChangelogRelease(title, lines.joinToString("\n").trim()) },
    )
}

private fun releaseTitle(line: String): String? {
    if (!line.startsWith("# ")) return null
    return line.removePrefix("# ").trim().ifEmpty { null }
}

/**
 * Whether the release [title] designates [libraryVersion]. The first word of
 * the title is compared, ignoring a `v` prefix and Keep a Changelog brackets,
 * so that `# [v1.2.0] - 2026-01-01` matches version `1.2.0`.
 */
internal fun isCurrentRelease(title: String, libraryVersion: String?): Boolean {
    if (libraryVersion.isNullOrBlank()) return false
    val titleVersion = title.trim().substringBefore(' ').trim('[', ']').removePrefix("v")
    return titleVersion == libraryVersion.trim().removePrefix("v")
}

@Composable
internal fun ChangelogDialog(
    changelogMarkdown: String,
    libraryVersion: String?,
    onDismiss: () -> Unit,
) {
    val document = remember(changelogMarkdown) { parseChangelog(changelogMarkdown) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints {
            Column(
                modifier = Modifier
                    .width(ChangelogDialogWidth)
                    .heightIn(max = maxHeight * ChangelogDialogMaxHeightRatio)
                    .clip(RoundedCornerShape(CStoriesRadii.lg))
                    .background(CStoriesColors.surfaceMuted),
            ) {
                ChangelogHeader(onDismiss = onDismiss)
                val scrollState = rememberScrollState()
                Box {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        document.introduction?.let { introduction ->
                            MarkdownText(markdown = introduction, modifier = Modifier.fillMaxWidth())
                        }
                        document.releases.forEach { release ->
                            ChangelogReleaseCard(
                                release = release,
                                isCurrent = isCurrentRelease(release.title, libraryVersion),
                            )
                        }
                    }
                    if (scrollState.maxValue > 0) {
                        VerticalScrollbar(
                            adapter = rememberScrollbarAdapter(scrollState),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(end = 4.dp, bottom = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogHeader(onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Text(
            text = stringResource(Res.string.changelog_title),
            color = CStoriesColors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(Res.string.changelog_close),
            tint = CStoriesColors.textMuted,
            modifier = Modifier
                .clip(RoundedCornerShape(CStoriesRadii.sm))
                .clickable(onClick = onDismiss)
                .padding(8.dp)
                .size(18.dp),
        )
    }
}

@Composable
private fun ChangelogReleaseCard(release: ChangelogRelease, isCurrent: Boolean) {
    val shape = RoundedCornerShape(CStoriesRadii.md)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CStoriesColors.surface)
            .border(1.dp, if (isCurrent) CStoriesColors.primary else CStoriesColors.border, shape)
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = release.title,
                color = CStoriesColors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            if (isCurrent) {
                Text(
                    text = stringResource(Res.string.changelog_current),
                    color = CStoriesColors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CStoriesColors.primary.copy(alpha = 0.1f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (release.markdown.isNotEmpty()) {
            MarkdownText(markdown = release.markdown, modifier = Modifier.fillMaxWidth())
        }
    }
}
