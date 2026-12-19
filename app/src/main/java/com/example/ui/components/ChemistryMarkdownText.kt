package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.LatexChemistryFormatter
import com.example.domain.LatexChemistryFormatter.MathElement
import com.example.domain.LatexChemistryFormatter.MdBlock
import com.example.domain.LatexChemistryFormatter.RichRun
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCardElevated
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle

/**
 * Native Jetpack Compose renderer for Markdown, LaTeX math/chemistry equations,
 * visual stacked fractions, real subscript/superscript spans, lists, code blocks, and GFM tables.
 */
@Composable
fun ChemistryMarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    baseStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    textColor: Color = LabTextPrimary
) {
    val blocks = remember(markdown) { LatexChemistryFormatter.parseMarkdownBlocks(markdown) }

    SelectionContainer(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            blocks.forEach { block ->
                when (block) {
                    is MdBlock.Heading -> HeadingBlock(block, textColor)
                    is MdBlock.Paragraph -> {
                        val annotated = remember(block.text, baseStyle, textColor) {
                            buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(block.text), baseStyle, textColor)
                        }
                        Text(
                            text = annotated,
                            style = baseStyle.copy(color = textColor, lineHeight = (baseStyle.fontSize.value * 1.48f).sp)
                        )
                    }
                    is MdBlock.BulletItem -> BulletItemBlock(block, baseStyle, textColor)
                    is MdBlock.NumberedItem -> NumberedItemBlock(block, baseStyle, textColor)
                    is MdBlock.MathBlock -> MathEquationCard(block.latex, textColor)
                    is MdBlock.CodeBlock -> CodeBlockCard(block.language, block.code)
                    is MdBlock.Blockquote -> BlockquoteCard(block.text, baseStyle)
                    is MdBlock.Table -> MarkdownTableBlock(block, baseStyle, textColor)
                    MdBlock.Divider -> HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        thickness = 1.dp,
                        color = LabBorder
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadingBlock(block: MdBlock.Heading, defaultColor: Color) {
    val style = when (block.level) {
        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    }
    val color = if (block.level <= 2) LabCyan else defaultColor
    val annotated = remember(block.text, style, color) {
        buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(block.text), style, color)
    }
    Text(
        text = annotated,
        style = style.copy(color = color),
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun BulletItemBlock(block: MdBlock.BulletItem, baseStyle: TextStyle, textColor: Color) {
    val annotated = remember(block.text, baseStyle, textColor) {
        buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(block.text), baseStyle, textColor)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (block.indent * 14).dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = if (block.indent == 0) "•" else "◦",
            style = baseStyle.copy(color = LabCyan, fontWeight = FontWeight.Bold),
            modifier = Modifier.width(14.dp)
        )
        Text(
            text = annotated,
            style = baseStyle.copy(color = textColor, lineHeight = (baseStyle.fontSize.value * 1.45f).sp),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NumberedItemBlock(block: MdBlock.NumberedItem, baseStyle: TextStyle, textColor: Color) {
    val annotated = remember(block.text, baseStyle, textColor) {
        buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(block.text), baseStyle, textColor)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (block.indent * 14).dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = block.number,
            style = MonoTextStyle.copy(color = LabCyan, fontWeight = FontWeight.SemiBold, fontSize = baseStyle.fontSize),
            modifier = Modifier.widthIn(min = 22.dp).padding(end = 4.dp)
        )
        Text(
            text = annotated,
            style = baseStyle.copy(color = textColor, lineHeight = (baseStyle.fontSize.value * 1.45f).sp),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MathEquationCard(latex: String, textColor: Color) {
    val elements = remember(latex) { LatexChemistryFormatter.parseDisplayMath(latex) }
    val mathStyle = MonoTextStyle.copy(fontSize = 14.sp, color = textColor)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LabBgDeep.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            elements.forEach { el ->
                when (el) {
                    is MathElement.TextRun -> {
                        val annotated = remember(el.runs, mathStyle) {
                            buildChemistryAnnotated(el.runs, mathStyle, textColor)
                        }
                        Text(text = annotated, style = mathStyle)
                    }
                    is MathElement.Fraction -> {
                        val numText = remember(el.numerator, mathStyle) {
                            buildChemistryAnnotated(el.numerator, mathStyle.copy(fontSize = 12.5.sp), LabCyan)
                        }
                        val denText = remember(el.denominator, mathStyle) {
                            buildChemistryAnnotated(el.denominator, mathStyle.copy(fontSize = 12.5.sp), textColor)
                        }
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(IntrinsicSize.Max),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = numText,
                                style = mathStyle.copy(fontSize = 12.5.sp),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(LabCyan.copy(alpha = 0.85f))
                            )
                            Text(
                                text = denText,
                                style = mathStyle.copy(fontSize = 12.5.sp),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LabBgDeep,
        border = BorderStroke(1.dp, LabBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (language.isNotBlank()) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabTextMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Text(
                text = code,
                style = MonoTextStyle.copy(fontSize = 12.sp, color = LabCyan),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
private fun BlockquoteCard(text: String, baseStyle: TextStyle) {
    val annotated = remember(text, baseStyle) {
        buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(text), baseStyle, LabTextSecondary)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .background(LabBgDeep.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(LabCyan)
        )
        Text(
            text = annotated,
            style = baseStyle.copy(color = LabTextSecondary, lineHeight = (baseStyle.fontSize.value * 1.45f).sp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun MarkdownTableBlock(table: MdBlock.Table, baseStyle: TextStyle, textColor: Color) {
    val cellStyle = baseStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, LabBorder, RoundedCornerShape(10.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        // Header row
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(LabCyanContainer)) {
            table.headers.forEachIndexed { idx, header ->
                val annotated = remember(header, cellStyle) {
                    buildChemistryAnnotated(
                        LatexChemistryFormatter.parseInlineRuns(header),
                        cellStyle.copy(fontWeight = FontWeight.Bold),
                        LabCyan
                    )
                }
                Box(
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 200.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(text = annotated, style = cellStyle.copy(color = LabCyan, fontWeight = FontWeight.Bold))
                }
                if (idx < table.headers.lastIndex) {
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(LabBorder))
                }
            }
        }
        // Data rows
        table.rows.forEachIndexed { rIdx, row ->
            HorizontalDivider(thickness = 1.dp, color = LabBorder)
            val rowBg = if (rIdx % 2 == 0) LabBgDeep.copy(alpha = 0.65f) else LabCardElevated.copy(alpha = 0.45f)
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(rowBg)) {
                row.forEachIndexed { cIdx, cell ->
                    val annotated = remember(cell, cellStyle, textColor) {
                        buildChemistryAnnotated(LatexChemistryFormatter.parseInlineRuns(cell), cellStyle, textColor)
                    }
                    Box(
                        modifier = Modifier
                            .widthIn(min = 84.dp, max = 200.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(text = annotated, style = cellStyle.copy(color = textColor))
                    }
                    if (cIdx < row.lastIndex) {
                        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(LabBorder))
                    }
                }
            }
        }
    }
}

private fun buildChemistryAnnotated(
    runs: List<RichRun>,
    baseStyle: TextStyle,
    defaultColor: Color
): AnnotatedString = buildAnnotatedString {
    val scriptSize = (baseStyle.fontSize.value * 0.72f).coerceAtLeast(8.5f).sp
    val codeSize = (baseStyle.fontSize.value * 0.90f).coerceAtLeast(10f).sp

    for (run in runs) {
        val style = SpanStyle(
            color = when {
                run.code -> LabCyan
                else -> defaultColor
            },
            fontWeight = if (run.bold) FontWeight.Bold else baseStyle.fontWeight,
            fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
            fontFamily = if (run.code || run.math) JetBrainsMonoFont else baseStyle.fontFamily,
            fontSize = when {
                run.subscript || run.superscript -> scriptSize
                run.code -> codeSize
                else -> baseStyle.fontSize
            },
            baselineShift = when {
                run.subscript -> BaselineShift.Subscript
                run.superscript -> BaselineShift.Superscript
                else -> BaselineShift.None
            },
            background = if (run.code) LabBgDeep.copy(alpha = 0.85f) else Color.Transparent
        )
        pushStyle(style)
        append(run.text)
        pop()
    }
}
