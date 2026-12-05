package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZeitKontoColors

private data class GuideSection(
    val titleRes: Int,
    val icon: ImageVector,
    val stepsRes: List<Int>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppGuideSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sections = remember {
        listOf(
            GuideSection(
                titleRes = R.string.guide_section_clock_title,
                icon = Icons.Outlined.Schedule,
                stepsRes = listOf(
                    R.string.guide_section_clock_step1,
                    R.string.guide_section_clock_step2,
                    R.string.guide_section_clock_step3
                )
            ),
            GuideSection(
                titleRes = R.string.guide_section_widget_title,
                icon = Icons.Outlined.Widgets,
                stepsRes = listOf(
                    R.string.guide_section_widget_step1,
                    R.string.guide_section_widget_step2
                )
            ),
            GuideSection(
                titleRes = R.string.guide_section_entries_title,
                icon = Icons.Outlined.EditCalendar,
                stepsRes = listOf(
                    R.string.guide_section_entries_step1,
                    R.string.guide_section_entries_step2,
                    R.string.guide_section_entries_step3
                )
            ),
            GuideSection(
                titleRes = R.string.guide_section_reports_title,
                icon = Icons.Outlined.PictureAsPdf,
                stepsRes = listOf(
                    R.string.guide_section_reports_step1,
                    R.string.guide_section_reports_step2,
                    R.string.guide_section_reports_step3
                )
            ),
            GuideSection(
                titleRes = R.string.guide_section_backup_title,
                icon = Icons.Outlined.Backup,
                stepsRes = listOf(
                    R.string.guide_section_backup_step1,
                    R.string.guide_section_backup_step2
                )
            ),
            GuideSection(
                titleRes = R.string.guide_section_updates_title,
                icon = Icons.Outlined.SystemUpdate,
                stepsRes = listOf(
                    R.string.guide_section_updates_step1
                )
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("app_guide_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.about_guide_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.about_guide_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("app_guide_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                sections.forEach { section ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(section.titleRes),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            section.stepsRes.forEach { stepRes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = stringResource(stepRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadmeViewerSheet(
    onDismiss: () -> Unit,
    onOpenOnGitHub: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val readmeRaw = remember(context) {
        runCatching {
            context.assets.open("README.md").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
    val blocks = remember(readmeRaw) { parseReadmeBlocks(readmeRaw) }
    val extended = LocalZeitKontoColors.current
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val codeFg = MaterialTheme.colorScheme.onSurface
    val linkColor = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("readme_viewer_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.about_readme_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.about_readme_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onOpenOnGitHub,
                    modifier = Modifier.testTag("readme_open_github_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.about_open_github_action),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("readme_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 500.dp)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    blocks.forEach { block ->
                        when (block) {
                            is ReadmeBlock.Heading1 -> {
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            is ReadmeBlock.Heading2 -> {
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            is ReadmeBlock.Heading3 -> {
                                Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            is ReadmeBlock.Divider -> {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }

                            is ReadmeBlock.Quote -> {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = extended.workContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, extended.workAccent.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = extended.workAccent,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            block.paragraphs.forEach { line ->
                                                Text(
                                                    text = formatReadmeInline(line, codeBg, codeFg, linkColor),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            is ReadmeBlock.BulletItem -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = formatReadmeInline(block.text, codeBg, codeFg, linkColor),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            is ReadmeBlock.NumberedItem -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${block.number}.",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = formatReadmeInline(block.text, codeBg, codeFg, linkColor),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            is ReadmeBlock.Paragraph -> {
                                Text(
                                    text = formatReadmeInline(block.text, codeBg, codeFg, linkColor),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal sealed class ReadmeBlock {
    data class Heading1(val text: String) : ReadmeBlock()
    data class Heading2(val text: String) : ReadmeBlock()
    data class Heading3(val text: String) : ReadmeBlock()
    data object Divider : ReadmeBlock()
    data class Quote(val paragraphs: List<String>) : ReadmeBlock()
    data class BulletItem(val text: String) : ReadmeBlock()
    data class NumberedItem(val number: Int, val text: String) : ReadmeBlock()
    data class Paragraph(val text: String) : ReadmeBlock()
}

private val NUMBERED_ITEM_REGEX = Regex("""^(\d+)\.\s+(.*)$""")

internal fun parseReadmeBlocks(markdown: String): List<ReadmeBlock> {
    val result = mutableListOf<ReadmeBlock>()
    val lines = markdown.replace("\r\n", "\n").lines()
    var i = 0

    while (i < lines.size) {
        val trimmed = lines[i].trim()
        when {
            trimmed.isEmpty() -> {
                i++
            }

            trimmed == "---" || trimmed == "***" -> {
                result.add(ReadmeBlock.Divider)
                i++
            }

            trimmed.startsWith("### ") -> {
                result.add(ReadmeBlock.Heading3(trimmed.removePrefix("### ").trim()))
                i++
            }

            trimmed.startsWith("## ") -> {
                result.add(ReadmeBlock.Heading2(trimmed.removePrefix("## ").trim()))
                i++
            }

            trimmed.startsWith("# ") -> {
                result.add(ReadmeBlock.Heading1(trimmed.removePrefix("# ").trim()))
                i++
            }

            trimmed.startsWith(">") -> {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    val content = lines[i].trim().removePrefix(">").trim()
                    if (content.isNotEmpty()) {
                        quoteLines.add(content)
                    }
                    i++
                }
                if (quoteLines.isNotEmpty()) {
                    result.add(ReadmeBlock.Quote(quoteLines))
                }
            }

            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                result.add(ReadmeBlock.BulletItem(trimmed.drop(2).trim()))
                i++
            }

            NUMBERED_ITEM_REGEX.matches(trimmed) -> {
                val match = NUMBERED_ITEM_REGEX.matchEntire(trimmed)
                if (match != null) {
                    val num = match.groupValues[1].toIntOrNull() ?: 1
                    val text = match.groupValues[2].trim()
                    result.add(ReadmeBlock.NumberedItem(num, text))
                }
                i++
            }

            else -> {
                val paragraphParts = mutableListOf<String>()
                while (i < lines.size) {
                    val current = lines[i].trim()
                    if (current.isEmpty() ||
                        current == "---" ||
                        current.startsWith("#") ||
                        current.startsWith(">") ||
                        current.startsWith("- ") ||
                        current.startsWith("* ") ||
                        NUMBERED_ITEM_REGEX.matches(current)
                    ) {
                        break
                    }
                    paragraphParts.add(current)
                    i++
                }
                if (paragraphParts.isNotEmpty()) {
                    result.add(ReadmeBlock.Paragraph(paragraphParts.joinToString(" ")))
                }
            }
        }
    }

    return result
}

private val README_INLINE_REGEX = Regex(
    """\*\*\[(.+?)]\([^)]+\)\*\*|\*\*(.+?)\*\*|\[(.+?)]\([^)]+\)|`([^`]+)`|\*([^*]+)\*"""
)

private fun formatReadmeInline(
    text: String,
    codeBackground: Color,
    codeColor: Color,
    linkColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        for (match in README_INLINE_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            val boldLink = match.groups[1]?.value
            val boldText = match.groups[2]?.value
            val plainLink = match.groups[3]?.value
            val codeText = match.groups[4]?.value
            val italicText = match.groups[5]?.value
            when {
                boldLink != null -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = linkColor)) {
                        append(boldLink)
                    }
                }

                boldText != null -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(boldText)
                    }
                }

                plainLink != null -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = linkColor)) {
                        append(plainLink)
                    }
                }

                codeText != null -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            background = codeBackground,
                            color = codeColor
                        )
                    ) {
                        append(" $codeText ")
                    }
                }

                italicText != null -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(italicText)
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}
