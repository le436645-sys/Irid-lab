package com.example.domain

/**
 * Pure-Kotlin Markdown, LaTeX, and chemical formula parser/formatter.
 * Produces structured blocks and rich inline spans so Android Compose can render
 * crisp headings, lists, GFM tables, stacked fractions, true subscripts/superscripts,
 * ion charges, and reaction equations with ZERO raw `\text{}` or `$` leakage.
 */
object LatexChemistryFormatter {

    // All valid chemical element symbols (1-2 chars)
    private val ELEMENTS: Set<String> = setOf(
        "H", "He", "Li", "Be", "B", "C", "N", "O", "F", "Ne",
        "Na", "Mg", "Al", "Si", "P", "S", "Cl", "Ar", "K", "Ca",
        "Sc", "Ti", "V", "Cr", "Mn", "Fe", "Co", "Ni", "Cu", "Zn",
        "Ga", "Ge", "As", "Se", "Br", "Kr", "Rb", "Sr", "Y", "Zr",
        "Nb", "Mo", "Tc", "Ru", "Rh", "Pd", "Ag", "Cd", "In", "Sn",
        "Sb", "Te", "I", "Xe", "Cs", "Ba", "La", "Ce", "Pr", "Nd",
        "Pm", "Sm", "Eu", "Gd", "Tb", "Dy", "Ho", "Er", "Tm", "Yb",
        "Lu", "Hf", "Ta", "W", "Re", "Os", "Ir", "Pt", "Au", "Hg",
        "Tl", "Pb", "Bi", "Po", "At", "Rn", "Fr", "Ra", "Ac", "Th",
        "Pa", "U", "Np", "Pu", "Am", "Cm", "Bk", "Cf", "Es", "Fm",
        "Md", "No", "Lr", "Rf", "Db", "Sg", "Bh", "Hs", "Mt", "Ds",
        "Rg", "Cn", "Nh", "Fl", "Mc", "Lv", "Ts", "Og"
    )

    private val LATEX_COMMANDS: Map<String, String> = mapOf(
        "rightarrow" to "→",
        "longrightarrow" to "⟶",
        "to" to "→",
        "leftarrow" to "←",
        "longleftarrow" to "⟵",
        "leftrightarrow" to "↔",
        "rightleftharpoons" to "⇌",
        "leftrightharpoons" to "⇌",
        "Rightarrow" to "⇒",
        "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔",
        "uparrow" to "↑",
        "downarrow" to "↓",
        "Delta" to "Δ",
        "delta" to "δ",
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "Gamma" to "Γ",
        "epsilon" to "ε",
        "varepsilon" to "ε",
        "zeta" to "ζ",
        "eta" to "η",
        "theta" to "θ",
        "Theta" to "Θ",
        "kappa" to "κ",
        "lambda" to "λ",
        "Lambda" to "Λ",
        "mu" to "μ",
        "nu" to "ν",
        "xi" to "ξ",
        "pi" to "π",
        "Pi" to "Π",
        "rho" to "ρ",
        "sigma" to "σ",
        "Sigma" to "Σ",
        "tau" to "τ",
        "phi" to "φ",
        "varphi" to "φ",
        "Phi" to "Φ",
        "chi" to "χ",
        "psi" to "ψ",
        "Psi" to "Ψ",
        "omega" to "ω",
        "Omega" to "Ω",
        "times" to "×",
        "cdot" to "·",
        "bullet" to "•",
        "div" to "÷",
        "pm" to "±",
        "mp" to "∓",
        "approx" to "≈",
        "simeq" to "≃",
        "cong" to "≅",
        "equiv" to "≡",
        "neq" to "≠",
        "ne" to "≠",
        "leq" to "≤",
        "le" to "≤",
        "geq" to "≥",
        "ge" to "≥",
        "ll" to "≪",
        "gg" to "≫",
        "infty" to "∞",
        "propto" to "∝",
        "degree" to "°",
        "circ" to "°",
        "sum" to "∑",
        "prod" to "∏",
        "int" to "∫",
        "partial" to "∂",
        "nabla" to "∇",
        "in" to "∈",
        "notin" to "∉",
        "subset" to "⊂",
        "subseteq" to "⊆",
        "forall" to "∀",
        "exists" to "∃",
        "therefore" to "∴",
        "because" to "∵",
        "AA" to "Å",
        "angstrom" to "Å",
        "dots" to "…",
        "cdots" to "⋯",
        "ldots" to "…",
        "log" to "log",
        "ln" to "ln",
        "exp" to "exp",
        "sin" to "sin",
        "cos" to "cos",
        "tan" to "tan",
        "lim" to "lim",
        "max" to "max",
        "min" to "min",
        "quad" to "  ",
        "qquad" to "    ",
        "left" to "",
        "right" to "",
        "big" to "",
        "Big" to "",
        "bigg" to "",
        "Bigg" to ""
    )

    private val TEXT_WRAPPERS = setOf(
        "text", "mathrm", "textrm", "textbf", "mathbf", "textit", "mathit",
        "emph", "ce", "pu", "operatorname", "mathsf", "mathtt", "mbox"
    )

    private val SUBSCRIPT_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '−' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'h' to 'ₕ', 'i' to 'ᵢ', 'j' to 'ⱼ', 'k' to 'ₖ',
        'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ', 'p' to 'ₚ', 'r' to 'ᵣ',
        's' to 'ₛ', 't' to 'ₜ', 'u' to 'ᵤ', 'v' to 'ᵥ', 'x' to 'ₓ'
    )

    private val SUPERSCRIPT_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ'
    )

    // Structured Markdown blocks
    sealed interface MdBlock {
        data class Heading(val level: Int, val text: String) : MdBlock
        data class Paragraph(val text: String) : MdBlock
        data class BulletItem(val text: String, val indent: Int = 0) : MdBlock
        data class NumberedItem(val number: String, val text: String, val indent: Int = 0) : MdBlock
        data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
        data class MathBlock(val latex: String) : MdBlock
        data class CodeBlock(val language: String, val code: String) : MdBlock
        data class Blockquote(val text: String) : MdBlock
        data object Divider : MdBlock
    }

    // Styled inline span for Compose AnnotatedString rendering
    data class RichRun(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val subscript: Boolean = false,
        val superscript: Boolean = false,
        val math: Boolean = false
    )

    // Display equation elements (supports real stacked fractions in Compose)
    sealed interface MathElement {
        data class TextRun(val runs: List<RichRun>) : MathElement
        data class Fraction(val numerator: List<RichRun>, val denominator: List<RichRun>) : MathElement
    }

    private val TABLE_SEP_REGEX = Regex("^\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?\\s*$")
    private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
    private val BULLET_REGEX = Regex("^(\\s*)[-*+•]\\s+(.+)$")
    private val NUMBERED_REGEX = Regex("^(\\s*)(\\d+[.)])\\s+(.+)$")
    private val HR_REGEX = Regex("^\\s*([-*_]){3,}\\s*$")

    // Unit/exponent patterns like cm^-1, mol^-1, L^-1, s^-1, m^-1, m^2, m^3, 10^-3, x^2
    private val POWER_UNIT_REGEX = Regex("(?<![A-Za-z0-9])(cm|dm|mm|nm|pm|μm|mol|kg|mg|m|L|s|K|Pa|atm|bar|Å|10|e|[a-zA-Z])\\^\\{?([+−-]?\\d+|\\+|-)\\}?(?![A-Za-z0-9])")

    // Simple chemical ion/unit shorthand without caret, e.g., cm-1, mol-1, L-1, s-1
    private val UNIT_NEG_REGEX = Regex("\\b(cm|dm|mm|nm|mol|L|s|K)-(\\d)\\b")

    // Plain chemical formula token candidate (also allows stoichiometric prefix like 2H2O)
    private val CHEM_CANDIDATE_REGEX = Regex("(?<![A-Za-z/._-])([A-Z][a-zA-Z0-9()·⋅]*?(?:\\d|\\^[+−\\-\\d]|[²³⁴⁵⁶⁷⁸⁹⁰⁺⁻]|[+−-](?![A-Za-z0-9]))[A-Za-z0-9()·⋅^+−²³⁴⁵⁶⁷⁸⁹⁰⁺⁻\\-]*)(?![A-Za-z0-9])")

    fun parseMarkdownBlocks(raw: String): List<MdBlock> {
        val text = raw.replace("\r\n", "\n").replace("\r", "\n")
        val lines = text.split("\n")
        val blocks = mutableListOf<MdBlock>()
        var i = 0
        val paragraphBuf = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuf.isNotEmpty()) {
                val joined = paragraphBuf.joinToString("\n").trim()
                if (joined.isNotEmpty()) blocks.add(MdBlock.Paragraph(joined))
                paragraphBuf.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Blank line
            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            // Fenced code block ```
            if (trimmed.startsWith("```")) {
                flushParagraph()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // consume closing fence
                blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                continue
            }

            // Block math $$ ... $$ or \[ ... \]
            if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
                flushParagraph()
                val isDollar = trimmed.startsWith("$$")
                val openDelim = if (isDollar) "$$" else "\\["
                val closeDelim = if (isDollar) "$$" else "\\]"
                val afterOpen = trimmed.removePrefix(openDelim)
                val closeIdx = afterOpen.indexOf(closeDelim)
                if (closeIdx >= 0) {
                    val mathBody = afterOpen.substring(0, closeIdx).trim()
                    if (mathBody.isNotEmpty()) blocks.add(MdBlock.MathBlock(mathBody))
                    val remainder = afterOpen.substring(closeIdx + closeDelim.length).trim()
                    if (remainder.isNotEmpty()) blocks.add(MdBlock.Paragraph(remainder))
                    i++
                } else {
                    val mathLines = mutableListOf<String>()
                    if (afterOpen.isNotBlank()) mathLines.add(afterOpen.trim())
                    i++
                    while (i < lines.size) {
                        val l = lines[i]
                        val cIdx = l.indexOf(closeDelim)
                        if (cIdx >= 0) {
                            val before = l.substring(0, cIdx).trim()
                            if (before.isNotEmpty()) mathLines.add(before)
                            i++
                            break
                        } else {
                            mathLines.add(l.trim())
                            i++
                        }
                    }
                    val body = mathLines.joinToString(" ").trim()
                    if (body.isNotEmpty()) blocks.add(MdBlock.MathBlock(body))
                }
                continue
            }

            // Horizontal rule
            if (HR_REGEX.matches(trimmed)) {
                flushParagraph()
                blocks.add(MdBlock.Divider)
                i++
                continue
            }

            // Heading
            HEADING_REGEX.matchEntire(trimmed)?.let { m ->
                flushParagraph()
                val level = m.groupValues[1].length
                val content = m.groupValues[2].trim()
                blocks.add(MdBlock.Heading(level, content))
                i++
                return@let
            }?.also { continue }

            // GFM Table
            if (trimmed.contains("|") && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1].trim())) {
                flushParagraph()
                val headers = splitTableRow(trimmed)
                val rows = mutableListOf<List<String>>()
                i += 2
                while (i < lines.size) {
                    val rl = lines[i].trim()
                    if (rl.isEmpty() || !rl.contains("|")) break
                    rows.add(splitTableRow(rl, expectedCols = headers.size))
                    i++
                }
                if (headers.isNotEmpty()) blocks.add(MdBlock.Table(headers, rows))
                continue
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                flushParagraph()
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                blocks.add(MdBlock.Blockquote(quoteLines.joinToString("\n")))
                continue
            }

            // Bullet list item
            BULLET_REGEX.matchEntire(line)?.let { m ->
                flushParagraph()
                val indent = (m.groupValues[1].length / 2).coerceIn(0, 3)
                blocks.add(MdBlock.BulletItem(m.groupValues[2].trim(), indent))
                i++
                return@let
            }?.also { continue }

            // Numbered list item
            NUMBERED_REGEX.matchEntire(line)?.let { m ->
                flushParagraph()
                val indent = (m.groupValues[1].length / 2).coerceIn(0, 3)
                blocks.add(MdBlock.NumberedItem(m.groupValues[2], m.groupValues[3].trim(), indent))
                i++
                return@let
            }?.also { continue }

            // Regular text line
            paragraphBuf.add(line.trimEnd())
            i++
        }

        flushParagraph()
        return blocks
    }

    private fun splitTableRow(row: String, expectedCols: Int = 0): List<String> {
        var r = row.trim()
        if (r.startsWith("|")) r = r.substring(1)
        if (r.endsWith("|")) r = r.dropLast(1)
        val cells = r.split("|").map { it.trim() }
        return if (expectedCols > 0 && cells.size < expectedCols) {
            cells + List(expectedCols - cells.size) { "" }
        } else {
            cells
        }
    }

    /**
     * Parses a display math block (`$$...$$`) into elements where top-level `\frac{a}{b}`
     * becomes a visual stacked [MathElement.Fraction].
     */
    fun parseDisplayMath(latex: String): List<MathElement> {
        val cleaned = latex.trim()
            .removePrefix("$$").removeSuffix("$$")
            .removePrefix("\\[").removeSuffix("\\]")
            .trim()
        val elements = mutableListOf<MathElement>()
        val buf = StringBuilder()
        var i = 0

        fun flushBuf() {
            if (buf.isNotEmpty()) {
                val runs = parseLatexRuns(buf.toString())
                if (runs.isNotEmpty()) elements.add(MathElement.TextRun(runs))
                buf.clear()
            }
        }

        while (i < cleaned.length) {
            val rest = cleaned.substring(i)
            val fracCmd = when {
                rest.startsWith("\\dfrac") -> "\\dfrac"
                rest.startsWith("\\tfrac") -> "\\tfrac"
                rest.startsWith("\\frac") -> "\\frac"
                else -> null
            }
            if (fracCmd != null) {
                var pos = i + fracCmd.length
                pos = skipSpaces(cleaned, pos)
                val numArg = readBracedOrSingle(cleaned, pos)
                if (numArg != null) {
                    pos = skipSpaces(cleaned, numArg.second)
                    val denArg = readBracedOrSingle(cleaned, pos)
                    if (denArg != null) {
                        flushBuf()
                        val numRuns = parseLatexRuns(numArg.first)
                        val denRuns = parseLatexRuns(denArg.first)
                        elements.add(MathElement.Fraction(numRuns, denRuns))
                        i = denArg.second
                        continue
                    }
                }
            }
            buf.append(cleaned[i])
            i++
        }
        flushBuf()
        return elements
    }

    /**
     * Parses inline Markdown + inline LaTeX (`$...$`, `\(...\)`) + plain chemical formulas
     * (`H2SO4`, `SO4^2-`, `IO3-`, `Ca(OH)2`, `Fe3+`) into flat styled [RichRun] spans.
     */
    fun parseInlineRuns(input: String): List<RichRun> {
        val out = mutableListOf<RichRun>()
        parseMarkdownInline(input, bold = false, italic = false, out = out)
        return mergeAdjacentRuns(out)
    }

    private fun parseMarkdownInline(
        text: String,
        bold: Boolean,
        italic: Boolean,
        out: MutableList<RichRun>
    ) {
        val plainBuf = StringBuilder()
        var i = 0

        fun flushPlain() {
            if (plainBuf.isNotEmpty()) {
                parsePlainWithChemistry(plainBuf.toString(), bold, italic, out)
                plainBuf.clear()
            }
        }

        while (i < text.length) {
            val ch = text[i]

            // Inline code `...`
            if (ch == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    flushPlain()
                    out.add(RichRun(text.substring(i + 1, end), bold = bold, italic = italic, code = true))
                    i = end + 1
                    continue
                }
            }

            // Inline LaTeX \( ... \)
            if (ch == '\\' && i + 1 < text.length && text[i + 1] == '(') {
                val end = text.indexOf("\\)", i + 2)
                if (end >= i + 2) {
                    flushPlain()
                    val inner = text.substring(i + 2, end)
                    out.addAll(parseLatexRuns(inner, bold = bold, italic = italic))
                    i = end + 2
                    continue
                }
            }

            // Inline LaTeX $ ... $ (avoid matching currency like "$5 and $10")
            if (ch == '$' && (i == 0 || text[i - 1] != '\\')) {
                val isDouble = i + 1 < text.length && text[i + 1] == '$'
                val start = if (isDouble) i + 2 else i + 1
                val closeDelim = if (isDouble) "$$" else "$"
                val end = findClosingDollar(text, start, closeDelim)
                if (end > start) {
                    val inner = text.substring(start, end)
                    val looksLikeMath = isDouble ||
                        inner.contains('\\') ||
                        inner.contains('^') ||
                        inner.contains('_') ||
                        inner.contains('=') ||
                        inner.contains('+') ||
                        inner.contains('→') ||
                        inner.contains('⇌') ||
                        Regex("[A-Za-z]").containsMatchIn(inner)
                    if (looksLikeMath && !inner.startsWith(" ")) {
                        flushPlain()
                        out.addAll(parseLatexRuns(inner, bold = bold, italic = italic))
                        i = end + closeDelim.length
                        continue
                    }
                }
            }

            // Bold-italic ***...***
            if (text.startsWith("***", i)) {
                val end = text.indexOf("***", i + 3)
                if (end > i + 3) {
                    flushPlain()
                    parseMarkdownInline(text.substring(i + 3, end), bold = true, italic = true, out = out)
                    i = end + 3
                    continue
                }
            }

            // Bold **...**
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    flushPlain()
                    parseMarkdownInline(text.substring(i + 2, end), bold = true, italic = italic, out = out)
                    i = end + 2
                    continue
                }
            }

            // Italic *...* (single asterisk not followed by space)
            if (ch == '*' && i + 1 < text.length && text[i + 1] != ' ' && text[i + 1] != '*') {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1 && text[end - 1] != ' ') {
                    flushPlain()
                    parseMarkdownInline(text.substring(i + 1, end), bold = bold, italic = true, out = out)
                    i = end + 1
                    continue
                }
            }

            // Raw LaTeX command appearing outside $...$ (e.g. \text{H}_2\text{SO}_4 or \rightarrow)
            if (ch == '\\' && i + 1 < text.length && text[i + 1].isLetter()) {
                val cmdEnd = findCommandEnd(text, i + 1)
                val cmd = text.substring(i + 1, cmdEnd)
                if (cmd in TEXT_WRAPPERS || cmd in LATEX_COMMANDS || cmd == "frac" || cmd == "dfrac" || cmd == "tfrac" || cmd == "sqrt" || cmd == "xrightarrow") {
                    flushPlain()
                    val (consumed, runs) = consumeSingleLatexCommand(text, i, bold = bold, italic = italic)
                    out.addAll(runs)
                    i = consumed
                    // Also consume trailing subscript/superscript attached directly to the command
                    while (i < text.length && (text[i] == '_' || text[i] == '^')) {
                        val isSub = text[i] == '_'
                        val arg = readBracedOrSingle(text, i + 1) ?: break
                        val content = if (!isSub) {
                            arg.first.replace("\\circ", "°").replace("\\degree", "°")
                        } else {
                            arg.first
                        }
                        if (!isSub && content == "°") {
                            out.add(RichRun("°", bold = bold, italic = italic, math = true))
                        } else {
                            out.addAll(
                                parseLatexRuns(
                                    if (isSub) content else content.replace('-', '−'),
                                    bold = bold,
                                    italic = italic,
                                    subscript = isSub,
                                    superscript = !isSub
                                )
                            )
                        }
                        i = arg.second
                    }
                    continue
                }
            }

            plainBuf.append(ch)
            i++
        }
        flushPlain()
    }

    private fun findClosingDollar(text: String, start: Int, delim: String): Int {
        var idx = start
        while (idx < text.length) {
            val found = text.indexOf(delim, idx)
            if (found < 0) return -1
            if (found > 0 && text[found - 1] == '\\') {
                idx = found + delim.length
                continue
            }
            if (delim == "$" && found + 1 < text.length && text[found + 1] == '$') {
                idx = found + 2
                continue
            }
            return found
        }
        return -1
    }

    private fun parseLatexRuns(
        latex: String,
        bold: Boolean = false,
        italic: Boolean = false,
        subscript: Boolean = false,
        superscript: Boolean = false
    ): List<RichRun> {
        val runs = mutableListOf<RichRun>()
        val buf = StringBuilder()
        var i = 0

        fun flush() {
            if (buf.isNotEmpty()) {
                runs.add(
                    RichRun(
                        text = buf.toString(),
                        bold = bold,
                        italic = italic,
                        subscript = subscript,
                        superscript = superscript,
                        math = true
                    )
                )
                buf.clear()
            }
        }

        while (i < latex.length) {
            val ch = latex[i]
            when {
                ch == '\\' -> {
                    flush()
                    if (i + 1 >= latex.length) {
                        i++
                    } else {
                        val next = latex[i + 1]
                        when (next) {
                            ',', ';', ':', ' ' -> {
                                buf.append(" ")
                                i += 2
                            }
                            '!' -> i += 2
                            '%' -> {
                                buf.append('%')
                                i += 2
                            }
                            '{', '}' -> {
                                buf.append(next)
                                i += 2
                            }
                            '\\' -> {
                                buf.append('\n')
                                i += 2
                            }
                            else -> {
                                val (consumed, cmdRuns) = consumeSingleLatexCommand(
                                    latex, i, bold = bold, italic = italic, subscript = subscript, superscript = superscript
                                )
                                runs.addAll(cmdRuns)
                                i = consumed
                            }
                        }
                    }
                }

                ch == '_' -> {
                    flush()
                    val arg = readBracedOrSingle(latex, i + 1)
                    if (arg != null) {
                        runs.addAll(
                            parseLatexRuns(
                                arg.first,
                                bold = bold,
                                italic = italic,
                                subscript = true,
                                superscript = false
                            )
                        )
                        i = arg.second
                    } else {
                        i++
                    }
                }

                ch == '^' -> {
                    flush()
                    val arg = readBracedOrSingle(latex, i + 1)
                    if (arg != null) {
                        val content = arg.first.replace("\\circ", "°").replace("\\degree", "°")
                        if (content == "°") {
                            runs.add(RichRun("°", bold = bold, italic = italic, math = true))
                        } else {
                            runs.addAll(
                                parseLatexRuns(
                                    content.replace('-', '−'),
                                    bold = bold,
                                    italic = italic,
                                    subscript = false,
                                    superscript = true
                                )
                            )
                        }
                        i = arg.second
                    } else {
                        i++
                    }
                }

                ch == '{' || ch == '}' -> {
                    // Strip stray LaTeX grouping braces
                    i++
                }

                ch == '~' -> {
                    buf.append(' ')
                    i++
                }

                ch == '$' -> {
                    i++
                }

                else -> {
                    buf.append(ch)
                    i++
                }
            }
        }
        flush()
        return mergeAdjacentRuns(runs)
    }

    private fun consumeSingleLatexCommand(
        text: String,
        slashIdx: Int,
        bold: Boolean = false,
        italic: Boolean = false,
        subscript: Boolean = false,
        superscript: Boolean = false
    ): Pair<Int, List<RichRun>> {
        val cmdEnd = findCommandEnd(text, slashIdx + 1)
        val cmd = text.substring(slashIdx + 1, cmdEnd)
        val afterCmd = skipSpaces(text, cmdEnd)

        return when {
            cmd in TEXT_WRAPPERS -> {
                val arg = readBracedOrSingle(text, afterCmd)
                if (arg != null) {
                    val isBold = bold || cmd == "textbf" || cmd == "mathbf"
                    val isItalic = italic || cmd == "textit" || cmd == "mathit" || cmd == "emph"
                    if (cmd == "ce") {
                        val innerRuns = mutableListOf<RichRun>()
                        parsePlainWithChemistry(
                            arg.first.replace("->", "→").replace("<=>", "⇌").replace("<->", "↔"),
                            isBold,
                            isItalic,
                            innerRuns
                        )
                        arg.second to innerRuns.map {
                            it.copy(
                                subscript = it.subscript || subscript,
                                superscript = it.superscript || superscript,
                                math = true
                            )
                        }
                    } else {
                        val runs = parseLatexRuns(
                            arg.first,
                            bold = isBold,
                            italic = isItalic,
                            subscript = subscript,
                            superscript = superscript
                        )
                        arg.second to runs
                    }
                } else {
                    cmdEnd to emptyList()
                }
            }

            cmd == "frac" || cmd == "dfrac" || cmd == "tfrac" -> {
                val num = readBracedOrSingle(text, afterCmd)
                if (num != null) {
                    val denStart = skipSpaces(text, num.second)
                    val den = readBracedOrSingle(text, denStart)
                    if (den != null) {
                        val runs = mutableListOf<RichRun>()
                        runs.add(RichRun("(", bold = bold, math = true))
                        runs.addAll(parseLatexRuns(num.first, bold = bold, italic = italic))
                        runs.add(RichRun(") / (", bold = bold, math = true))
                        runs.addAll(parseLatexRuns(den.first, bold = bold, italic = italic))
                        runs.add(RichRun(")", bold = bold, math = true))
                        return den.second to runs
                    }
                }
                cmdEnd to listOf(RichRun("/"))
            }

            cmd == "sqrt" -> {
                val arg = readBracedOrSingle(text, afterCmd)
                if (arg != null) {
                    val inner = arg.first.trim()
                    val runs = mutableListOf<RichRun>()
                    runs.add(RichRun("√", bold = bold, math = true))
                    val wrap = inner.length > 2 && !(inner.startsWith("(") && inner.endsWith(")"))
                    if (wrap) runs.add(RichRun("(", bold = bold, math = true))
                    runs.addAll(parseLatexRuns(inner, bold = bold, italic = italic))
                    if (wrap) runs.add(RichRun(")", bold = bold, math = true))
                    arg.second to runs
                } else {
                    cmdEnd to listOf(RichRun("√", bold = bold, math = true))
                }
            }

            cmd == "xrightarrow" || cmd == "xleftarrow" -> {
                val arrow = if (cmd == "xrightarrow") "→" else "←"
                val arg = readBracedOrSingle(text, afterCmd)
                if (arg != null) {
                    val runs = mutableListOf<RichRun>()
                    runs.add(RichRun(" —(", bold = bold, math = true))
                    runs.addAll(parseLatexRuns(arg.first, bold = bold, italic = italic))
                    runs.add(RichRun(")$arrow ", bold = bold, math = true))
                    arg.second to runs
                } else {
                    cmdEnd to listOf(RichRun(" $arrow ", bold = bold, math = true))
                }
            }

            cmd in LATEX_COMMANDS -> {
                val sym = LATEX_COMMANDS[cmd].orEmpty()
                val nextPos = if (cmdEnd < text.length && text[cmdEnd] == ' ') cmdEnd + 1 else cmdEnd
                if (sym.isEmpty()) nextPos to emptyList()
                else {
                    val needsSpace = cmd in setOf("rightarrow", "longrightarrow", "to", "leftarrow", "rightleftharpoons", "leftrightharpoons", "leftrightarrow", "approx", "neq", "ne", "leq", "le", "geq", "ge", "equiv")
                    val textOut = if (needsSpace) " $sym " else sym
                    cmdEnd to listOf(RichRun(textOut, bold = bold, italic = italic, subscript = subscript, superscript = superscript, math = true))
                }
            }

            else -> {
                // Unknown LaTeX command: gracefully strip the backslash so raw `\foo` never shows loudly
                cmdEnd to listOf(RichRun(cmd, bold = bold, italic = italic, subscript = subscript, superscript = superscript))
            }
        }
    }

    /**
     * Converts plain text containing chemical formulas (`H2SO4`, `SO4^2-`, `IO3-`, `Ca(OH)2`),
     * scientific units (`cm^-1`, `10^-3`, `m^2`), and arrow shorthands (`->`, `<=>`) into
     * properly subscripted/superscripted [RichRun] spans without corrupting prose or numbers.
     */
    private fun parsePlainWithChemistry(
        raw: String,
        bold: Boolean,
        italic: Boolean,
        out: MutableList<RichRun>
    ) {
        // Normalize simple ASCII reaction arrows surrounded by whitespace
        val text = raw
            .replace(" <-> ", " ↔ ")
            .replace(" <=> ", " ⇌ ")
            .replace(" -> ", " → ")
            .replace(" <- ", " ← ")
            .replace(" --> ", " ⟶ ")

        var idx = 0
        while (idx < text.length) {
            val sub = text.substring(idx)
            val mPow = POWER_UNIT_REGEX.find(sub)
            val mUnit = UNIT_NEG_REGEX.find(sub)
            val mChem = CHEM_CANDIDATE_REGEX.find(sub)

            val best = listOfNotNull(
                mPow?.let { Triple(it.range.first, it.range.last + 1, "POW") },
                mUnit?.let { Triple(it.range.first, it.range.last + 1, "UNIT") },
                mChem?.let { Triple(it.range.first, it.range.last + 1, "CHEM") }
            ).minByOrNull { it.first }

            if (best == null) {
                out.add(RichRun(sub, bold = bold, italic = italic))
                break
            }

            val (startRel, endRel, kind) = best
            if (startRel > 0) {
                out.add(RichRun(sub.substring(0, startRel), bold = bold, italic = italic))
            }
            val token = sub.substring(startRel, endRel)

            when (kind) {
                "POW" -> {
                    val m = mPow!!
                    val base = m.groupValues[1]
                    val exp = m.groupValues[2].replace('-', '−')
                    out.add(RichRun(base, bold = bold, italic = italic))
                    out.add(RichRun(exp, bold = bold, italic = italic, superscript = true))
                }
                "UNIT" -> {
                    val m = mUnit!!
                    out.add(RichRun(m.groupValues[1], bold = bold, italic = italic))
                    out.add(RichRun("−${m.groupValues[2]}", bold = bold, italic = italic, superscript = true))
                }
                "CHEM" -> {
                    if (isLikelyChemicalFormula(token)) {
                        appendChemicalFormulaRuns(token, bold, italic, out)
                    } else {
                        out.add(RichRun(token, bold = bold, italic = italic))
                    }
                }
            }
            idx += endRel
        }
    }

    /**
     * Validates that a token like `H2SO4`, `SO4^2-`, `Ca(OH)2`, `IO3-`, `Fe3+`, `CuSO4·5H2O`
     * genuinely parses as chemical element symbols before applying subscripts/superscripts.
     */
    internal fun isLikelyChemicalFormula(token: String): Boolean {
        if (token.length < 2) return false
        // Skip URLs/paths/DOI-like tokens
        if (token.contains("://") || token.contains("www")) return false
        // Strip leading stoichiometric integer? Regex already starts with [A-Z]
        // Split off trailing ion charge (^2-, ^+, 2-, +, -, ²⁻, etc.)
        val base = stripTrailingCharge(token).first
        if (base.isEmpty()) return false

        // Reject common non-formula codes like A1, B2, C1, H1 if purely single letter + single digit other than real diatomic/polyatomic elements
        val singleLetterDigit = Regex("^([A-Z])(\\d+)$").matchEntire(base)
        if (singleLetterDigit != null && base == token) {
            val el = singleLetterDigit.groupValues[1]
            val num = singleLetterDigit.groupValues[2].toIntOrNull() ?: 0
            val validDiatomics = mapOf(
                "H" to setOf(2),
                "N" to setOf(2),
                "O" to setOf(2, 3),
                "F" to setOf(2),
                "Cl" to setOf(2),
                "Br" to setOf(2),
                "I" to setOf(2),
                "P" to setOf(4),
                "S" to setOf(8)
            )
            if (validDiatomics[el]?.contains(num) != true) return false
        }

        // Reject purely letter+lowercase abbreviations ending in - like "UV-" or "O-H"
        if (base.endsWith("-")) return false

        // Validate hydrate parts separated by · or ⋅
        val parts = base.split('·', '⋅')
        for (rawPart in parts) {
            val p = rawPart.trimStart { it.isDigit() }
            if (p.isEmpty()) return false
            if (!validateFormulaElements(p)) return false
        }
        return true
    }

    private fun stripTrailingCharge(token: String): Pair<String, String?> {
        // Explicit Unicode superscript charge: SO4²⁻, IO3⁻, NH4⁺, PO4³⁻
        Regex("^(.*?)([⁰¹²³⁴⁵⁶⁷⁸⁹]*[⁺⁻])$").matchEntire(token)?.let {
            val mapped = it.groupValues[2].map { ch ->
                when (ch) {
                    '⁰' -> '0'; '¹' -> '1'; '²' -> '2'; '³' -> '3'; '⁴' -> '4'
                    '⁵' -> '5'; '⁶' -> '6'; '⁷' -> '7'; '⁸' -> '8'; '⁹' -> '9'
                    '⁺' -> '+'; '⁻' -> '−'
                    else -> ch
                }
            }.joinToString("")
            return it.groupValues[1] to mapped
        }
        // Explicit caret charge: SO4^2-, SO4^{2-}, Fe^3+, NH4^+
        Regex("^(.*?)\\^\\{?(\\d*[+−-]|[+−-]\\d*)\\}?$").matchEntire(token)?.let {
            return it.groupValues[1] to normalizeChargeText(it.groupValues[2])
        }
        // Implicit trailing ion charge: SO42-, IO3-, NO3-, NH4+, Fe3+, Cl-, OH-
        Regex("^([A-Za-z0-9()]+?)([+−-])$").matchEntire(token)?.let {
            val core = it.groupValues[1]
            val sign = if (it.groupValues[2] == "-") "−" else it.groupValues[2]
            val commonDouble = mapOf(
                "SO42" to ("SO4" to "2"),
                "CO32" to ("CO3" to "2"),
                "PO43" to ("PO4" to "3"),
                "Cr2O72" to ("Cr2O7" to "2"),
                "CrO42" to ("CrO4" to "2"),
                "S2O32" to ("S2O3" to "2"),
                "SO32" to ("SO3" to "2"),
                "C2O42" to ("C2O4" to "2"),
                "SiO32" to ("SiO3" to "2")
            )
            commonDouble[core]?.let { (formula, mag) ->
                return formula to "$mag$sign"
            }
            // Monatomic ion with charge magnitude: Fe3+, Ca2+, Al3+, Cu2+, O2-, N3-, S2-
            Regex("^([A-Z][a-z]?)([2-6])$").matchEntire(core)?.let { m ->
                val el = m.groupValues[1]
                val mag = m.groupValues[2]
                if (el in ELEMENTS) {
                    return el to "$mag$sign"
                }
            }
            return core to sign
        }
        return token to null
    }

    private fun normalizeChargeText(raw: String): String {
        val normalized = raw.replace('-', '−')
        return if (normalized.startsWith("−") || normalized.startsWith("+")) {
            if (normalized.length > 1) normalized.substring(1) + normalized[0] else normalized
        } else {
            normalized
        }
    }

    private fun validateFormulaElements(part: String): Boolean {
        var i = 0
        var hasElement = false
        var parenDepth = 0
        while (i < part.length) {
            val ch = part[i]
            when {
                ch == '(' -> {
                    parenDepth++
                    i++
                }
                ch == ')' -> {
                    parenDepth--
                    if (parenDepth < 0) return false
                    i++
                }
                ch.isUpperCase() -> {
                    val sym = if (i + 1 < part.length && part[i + 1].isLowerCase() && (part.substring(i, i + 2) in ELEMENTS)) {
                        i += 2
                        part.substring(i - 2, i)
                    } else {
                        i += 1
                        part.substring(i - 1, i)
                    }
                    if (sym !in ELEMENTS) return false
                    hasElement = true
                }
                ch.isDigit() -> {
                    i++
                }
                else -> return false
            }
        }
        return hasElement && parenDepth == 0
    }

    private fun appendChemicalFormulaRuns(
        token: String,
        bold: Boolean,
        italic: Boolean,
        out: MutableList<RichRun>
    ) {
        val (base, charge) = stripTrailingCharge(token)
        val parts = base.split('·', '⋅')
        parts.forEachIndexed { pIdx, part ->
            if (pIdx > 0) out.add(RichRun("·", bold = bold, italic = italic))
            var i = 0
            // Leading stoichiometric integer inside hydrate like "5H2O" stays normal size
            val leadDigits = StringBuilder()
            while (i < part.length && part[i].isDigit()) {
                leadDigits.append(part[i])
                i++
            }
            if (leadDigits.isNotEmpty()) {
                out.add(RichRun(leadDigits.toString(), bold = bold, italic = italic))
            }
            while (i < part.length) {
                val ch = part[i]
                if (ch.isDigit()) {
                    val d = StringBuilder()
                    while (i < part.length && part[i].isDigit()) {
                        d.append(part[i])
                        i++
                    }
                    out.add(RichRun(d.toString(), bold = bold, italic = italic, subscript = true))
                } else {
                    out.add(RichRun(ch.toString(), bold = bold, italic = italic))
                    i++
                }
            }
        }
        if (!charge.isNullOrEmpty()) {
            out.add(RichRun(charge, bold = bold, italic = italic, superscript = true))
        }
    }

    /**
     * Converts any Markdown + LaTeX + chemical string into clean plain Unicode text
     * (useful for clipboard copy and JUnit verification).
     * Example: `H2SO4` -> `H₂SO₄`, `\text{SO}_4^{2-}` -> `SO₄²⁻`, `$n = \frac{9.8}{98}$` -> `n = (9.8) / (98)`.
     */
    fun toPlainChemistryUnicode(input: String): String {
        val blocks = parseMarkdownBlocks(input)
        return blocks.joinToString("\n\n") { block ->
            when (block) {
                is MdBlock.Heading -> runsToUnicode(parseInlineRuns(block.text))
                is MdBlock.Paragraph -> runsToUnicode(parseInlineRuns(block.text))
                is MdBlock.BulletItem -> "• ${runsToUnicode(parseInlineRuns(block.text))}"
                is MdBlock.NumberedItem -> "${block.number} ${runsToUnicode(parseInlineRuns(block.text))}"
                is MdBlock.Blockquote -> runsToUnicode(parseInlineRuns(block.text))
                is MdBlock.CodeBlock -> block.code
                is MdBlock.Divider -> "───"
                is MdBlock.MathBlock -> {
                    val elems = parseDisplayMath(block.latex)
                    elems.joinToString("") { el ->
                        when (el) {
                            is MathElement.TextRun -> runsToUnicode(el.runs)
                            is MathElement.Fraction -> "(${runsToUnicode(el.numerator)}) / (${runsToUnicode(el.denominator)})"
                        }
                    }
                }
                is MdBlock.Table -> {
                    val h = block.headers.joinToString(" | ") { runsToUnicode(parseInlineRuns(it)) }
                    val r = block.rows.joinToString("\n") { row ->
                        row.joinToString(" | ") { runsToUnicode(parseInlineRuns(it)) }
                    }
                    if (r.isBlank()) h else "$h\n$r"
                }
            }
        }
    }

    private fun runsToUnicode(runs: List<RichRun>): String = buildString {
        for (r in runs) {
            when {
                r.subscript -> append(r.text.map { SUBSCRIPT_MAP[it] ?: it }.joinToString(""))
                r.superscript -> append(r.text.map { SUPERSCRIPT_MAP[it] ?: it }.joinToString(""))
                else -> append(r.text)
            }
        }
    }

    private fun readBracedOrSingle(text: String, start: Int): Pair<String, Int>? {
        val pos = skipSpaces(text, start)
        if (pos >= text.length) return null
        return if (text[pos] == '{') {
            var depth = 0
            var i = pos
            while (i < text.length) {
                if (text[i] == '{' && (i == 0 || text[i - 1] != '\\')) depth++
                else if (text[i] == '}' && (i == 0 || text[i - 1] != '\\')) {
                    depth--
                    if (depth == 0) {
                        return text.substring(pos + 1, i) to (i + 1)
                    }
                }
                i++
            }
            // Unclosed brace during streaming
            text.substring(pos + 1) to text.length
        } else if (text[pos] == '\\' && pos + 1 < text.length) {
            val end = findCommandEnd(text, pos + 1)
            text.substring(pos, end) to end
        } else {
            text[pos].toString() to (pos + 1)
        }
    }

    private fun skipSpaces(text: String, start: Int): Int {
        var i = start
        while (i < text.length && text[i] == ' ') i++
        return i
    }

    private fun findCommandEnd(text: String, letterStart: Int): Int {
        var i = letterStart
        while (i < text.length && text[i].isLetter()) i++
        return i
    }

    private fun mergeAdjacentRuns(runs: List<RichRun>): List<RichRun> {
        if (runs.size <= 1) return runs
        val merged = mutableListOf<RichRun>()
        for (r in runs) {
            if (r.text.isEmpty()) continue
            val last = merged.lastOrNull()
            if (last != null &&
                last.bold == r.bold &&
                last.italic == r.italic &&
                last.code == r.code &&
                last.subscript == r.subscript &&
                last.superscript == r.superscript &&
                last.math == r.math
            ) {
                merged[merged.lastIndex] = last.copy(text = last.text + r.text)
            } else {
                merged.add(r)
            }
        }
        return merged
    }
}
