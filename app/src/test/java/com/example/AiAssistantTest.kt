package com.example

import com.example.core.AiModelPreference
import com.example.core.AiResponseLength
import com.example.core.AppLang
import com.example.data.AiConnectionState
import com.example.data.AiConnectionStatus
import com.example.data.AiContentBlockedException
import com.example.data.AiErrorCategory
import com.example.data.AiMalformedResponseException
import com.example.data.classifyAiError
import com.example.data.evaluateMultiTurnRecall
import com.example.data.formatTechnicalErrorDetail
import com.example.data.friendlyAiError
import com.example.data.redactSecrets
import com.example.data.sanitizeChatHistory
import com.example.domain.LatexChemistryFormatter
import com.example.domain.LatexChemistryFormatter.MathElement
import com.example.domain.LatexChemistryFormatter.MdBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiAssistantTest {

    @Test
    fun chemistryFormatter_convertsPlainAndLatexFormulasCleanly() {
        assertEquals("H₂SO₄", LatexChemistryFormatter.toPlainChemistryUnicode("H2SO4"))
        assertEquals("SO₄²⁻", LatexChemistryFormatter.toPlainChemistryUnicode("SO4²⁻"))
        assertEquals("SO₄²⁻", LatexChemistryFormatter.toPlainChemistryUnicode("SO4^2-"))
        assertEquals("SO₄²⁻", LatexChemistryFormatter.toPlainChemistryUnicode("SO42-"))
        assertEquals("SO₄²⁻", LatexChemistryFormatter.toPlainChemistryUnicode("$\\text{SO}_4^{2-}$"))
        assertEquals("Ca(OH)₂", LatexChemistryFormatter.toPlainChemistryUnicode("Ca(OH)2"))
        assertEquals("CuSO₄·5H₂O", LatexChemistryFormatter.toPlainChemistryUnicode("CuSO4·5H2O"))
        assertEquals("IO₃⁻ và I⁻", LatexChemistryFormatter.toPlainChemistryUnicode("IO3- và I-"))
        assertEquals("NH₄⁺", LatexChemistryFormatter.toPlainChemistryUnicode("NH4^+"))
        assertEquals("Fe³⁺", LatexChemistryFormatter.toPlainChemistryUnicode("Fe^3+"))
        assertEquals("H₂SO₄", LatexChemistryFormatter.toPlainChemistryUnicode("\\text{H}_2\\text{SO}_4"))
    }

    @Test
    fun chemistryFormatter_stripsRawLatexCommandsAndRendersArrowsAndUnits() {
        val raw = "Tính số mol: \$n = \\frac{9,8}{98} = 0,1\\ \\text{mol}\$ với \$1710\\ \\text{cm}^{-1}\$"
        val formatted = LatexChemistryFormatter.toPlainChemistryUnicode(raw)
        assertFalse("Should not leak \\text: $formatted", formatted.contains("\\text"))
        assertFalse("Should not leak \\frac: $formatted", formatted.contains("\\frac"))
        assertFalse("Should not leak $: $formatted", formatted.contains("$"))
        assertTrue("Should contain 0,1 mol: $formatted", formatted.contains("0,1"))
        assertTrue("Should contain cm⁻¹: $formatted", formatted.contains("cm⁻¹"))

        val rxn = LatexChemistryFormatter.toPlainChemistryUnicode("2H2 + O2 -> 2H2O")
        assertTrue("Should convert arrow: $rxn", rxn.contains("→"))
        assertTrue("Should subscript H2O: $rxn", rxn.contains("H₂O"))

        val eq = LatexChemistryFormatter.toPlainChemistryUnicode("\$\$\\text{CH}_3\\text{COOH} \\rightleftharpoons \\text{CH}_3\\text{COO}^{-} + \\text{H}^{+}\$\$")
        assertTrue("Should contain equilibrium arrow: $eq", eq.contains("⇌"))
        assertFalse("Should not leak $$: $eq", eq.contains("$$"))
    }

    @Test
    fun chemistryFormatter_parsesDisplayFractionsAndMarkdownBlocks() {
        val display = LatexChemistryFormatter.parseDisplayMath("n = \\frac{m}{M} = \\frac{9,8}{98}")
        assertTrue(display.any { it is MathElement.Fraction })
        assertEquals(2, display.count { it is MathElement.Fraction })

        val md = """
            ### So sánh iodide và iodate
            | Ion | Công thức | Số oxi hóa I |
            | --- | --- | --- |
            | Iodide | I- | -1 |
            | Iodate | IO3- | +5 |

            - **Iodide** là ion khử mạnh hơn.
            - **Iodate** là ion oxi hóa.

            1. Bước một
            2. Bước hai

            > Ghi chú an toàn
        """.trimIndent()

        val blocks = LatexChemistryFormatter.parseMarkdownBlocks(md)
        assertTrue(blocks.any { it is MdBlock.Heading && it.level == 3 })
        assertTrue(blocks.any { it is MdBlock.Table && it.headers.size == 3 && it.rows.size == 2 })
        assertEquals(2, blocks.count { it is MdBlock.BulletItem })
        assertEquals(2, blocks.count { it is MdBlock.NumberedItem })
        assertTrue(blocks.any { it is MdBlock.Blockquote })
    }

    @Test
    fun chemistryFormatter_doesNotCorruptNonFormulaTokens() {
        val text = "Năm 2026-12-19, bước sóng 1710 cm^-1, nồng độ 10^-3 M, mục B2."
        val out = LatexChemistryFormatter.toPlainChemistryUnicode(text)
        assertTrue(out.contains("2026-12-19"))
        assertTrue(out.contains("cm⁻¹"))
        assertTrue(out.contains("10⁻³"))
        assertTrue("B2 should not be subscripted: $out", out.contains("B2"))
    }

    @Test
    fun chemistryFormatter_handlesUnclosedStreamingBlocksGracefully() {
        val streaming = "Kết quả:\n\$\$n = \\frac{9,8}{98}"
        val blocks = LatexChemistryFormatter.parseMarkdownBlocks(streaming)
        assertTrue(blocks.any { it is MdBlock.MathBlock })

        val unclosedCode = "Ví dụ:\n```python\nprint(1)"
        val codeBlocks = LatexChemistryFormatter.parseMarkdownBlocks(unclosedCode)
        assertTrue(codeBlocks.any { it is MdBlock.CodeBlock })
    }

    @Test
    fun sanitizeChatHistory_enforcesStrictAlternation() {
        val messy = listOf(
            "model" to "Orphan intro",
            "user" to "Q1",
            "user" to "Q1 followup",
            "model" to "",
            "model" to "A1",
            "user" to "Dangling Q2"
        )
        val clean = sanitizeChatHistory(messy)
        assertEquals(2, clean.size)
        assertEquals("user", clean[0].first)
        assertTrue(clean[0].second.contains("Q1 followup"))
        assertEquals("model", clean[1].first)
        assertEquals("A1", clean[1].second)
    }

    @Test
    fun friendlyAiError_unwrapsWrappedErrorsAndTranslatesToVietnamese() {
        val timeout = RuntimeException("Something unexpected happened.", SocketTimeoutException("timeout"))
        val timeoutMsg = friendlyAiError(timeout, AppLang.VI)
        assertFalse(timeoutMsg.contains("Something unexpected happened"))
        assertTrue(timeoutMsg.contains("Hết thời gian"))

        val offline = RuntimeException("Something unexpected happened.", UnknownHostException("api.google.com"))
        val offlineMsg = friendlyAiError(offline, AppLang.VI)
        assertTrue(offlineMsg.contains("Internet"))

        val appCheck = RuntimeException("HTTP 403 App Check token invalid")
        val appCheckMsg = friendlyAiError(appCheck, AppLang.VI)
        assertTrue(appCheckMsg.contains("App Check"))

        val quota = RuntimeException("429 Resource exhausted quota")
        assertTrue(friendlyAiError(quota, AppLang.VI).contains("giới hạn"))

        val contentBlocked = AiContentBlockedException("blocked")
        assertTrue(friendlyAiError(contentBlocked, AppLang.VI).contains("bộ lọc an toàn"))

        val bitmapErr = RuntimeException(
            "Something unexpected happened.",
            IllegalStateException("Software rendering doesn't support hardware bitmaps")
        )
        assertTrue(friendlyAiError(bitmapErr, AppLang.VI).contains("ảnh"))

        assertTrue(friendlyAiError(AiMalformedResponseException("bad json"), AppLang.VI).contains("định dạng"))
        assertFalse(friendlyAiError(RuntimeException("Something unexpected happened."), AppLang.VI).contains("Something unexpected happened"))
    }

    @Test
    fun aiResponseLength_defaultsToConcise() {
        assertEquals(AiResponseLength.CONCISE, AiResponseLength.fromCode(null))
        assertEquals(AiResponseLength.CONCISE, AiResponseLength.fromCode("unknown"))
        assertEquals(AiResponseLength.STANDARD, AiResponseLength.fromCode("standard"))
        assertEquals(AiResponseLength.DEEP, AiResponseLength.fromCode("deep"))
    }

    @Test
    fun classifyAiError_mapsAppCheckTimeoutQuotaAndNetworkAccurately() {
        assertEquals(
            AiErrorCategory.APP_CHECK,
            classifyAiError(RuntimeException("HTTP 401 Firebase App Check token is invalid."))
        )
        assertEquals(
            AiErrorCategory.APP_CHECK,
            classifyAiError(RuntimeException("HTTP 403 Permission denied"))
        )
        assertEquals(
            AiErrorCategory.TIMEOUT,
            classifyAiError(RuntimeException("Wrapped", SocketTimeoutException("read timed out")))
        )
        assertEquals(
            AiErrorCategory.QUOTA,
            classifyAiError(RuntimeException("429 Resource exhausted quota"))
        )
        assertEquals(
            AiErrorCategory.NETWORK,
            classifyAiError(RuntimeException("Wrapped", UnknownHostException("firebasevertexai.googleapis.com")))
        )
        assertEquals(
            AiErrorCategory.BLOCKED,
            classifyAiError(AiContentBlockedException("SAFETY"))
        )
        assertEquals(
            AiErrorCategory.SERVER,
            classifyAiError(RuntimeException("503 Service unavailable"))
        )
    }

    @Test
    fun evaluateMultiTurnRecall_handlesUnicodeSubscriptsAndDecimalComma() {
        assertTrue(
            evaluateMultiTurnRecall(
                "Mã mẫu: IRID-742, dung dịch KMnO₄ nồng độ 0,02 M.",
                listOf("IRID-742", "KMnO4", "0.02")
            )
        )
        assertTrue(
            evaluateMultiTurnRecall(
                "Sample irid-742 is KMnO4 0.02M",
                listOf("IRID-742", "KMnO4", "0,02")
            )
        )
        assertFalse(
            evaluateMultiTurnRecall(
                "Mã mẫu: IRID-742, dung dịch KMnO₄.",
                listOf("IRID-742", "KMnO4", "0.02")
            )
        )
    }

    @Test
    fun aiConnectionStatus_defaultsToUnverified() {
        val status = AiConnectionStatus()
        assertEquals(AiConnectionState.UNVERIFIED, status.state)
        assertEquals("", status.modelUsed)
        assertEquals(AiErrorCategory.NONE, status.errorCategory)
    }

    @Test
    fun aiModelPreference_defaultsToAutoFastAndMigratesLegacyCodes() {
        assertEquals(AiModelPreference.AUTO_FAST, AiModelPreference.fromCode(null))
        assertEquals(AiModelPreference.AUTO_FAST, AiModelPreference.fromCode("invalid"))
        assertEquals(AiModelPreference.AUTO_FAST, AiModelPreference.fromCode("auto_hydrogen"))
        assertEquals(AiModelPreference.AUTO_FAST, AiModelPreference.fromCode("hydrogen_only"))
        assertEquals(AiModelPreference.SMART_38_FLASH, AiModelPreference.fromCode("smart_38_flash"))
        assertEquals(AiModelPreference.SMART_38_FLASH, AiModelPreference.fromCode("backup_38_flash"))
        assertEquals(AiModelPreference.LITE_ONLY, AiModelPreference.fromCode("lite_only"))
        assertEquals(AiModelPreference.LITE_ONLY, AiModelPreference.fromCode("lite_35_flash"))
    }

    @Test
    fun redactSecrets_andFormatTechnicalErrorDetail_stripSensitiveTokens() {
        val fakeKey = "AIzaSyFakeKeyValueForUnitTest1234567890"
        val fakeUuid = "12345678-1234-1234-1234-1234567890ab"
        val fakeJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturepart12345"
        val raw = "Failed key=$fakeKey Bearer $fakeJwt uuid=$fakeUuid"
        val redacted = redactSecrets(raw)
        assertFalse("API key must be redacted: $redacted", redacted.contains(fakeKey))
        assertFalse("JWT must be redacted: $redacted", redacted.contains(fakeJwt))
        assertFalse("UUID must be redacted: $redacted", redacted.contains(fakeUuid))

        val nested = RuntimeException("outer $fakeKey", IllegalStateException("inner $fakeUuid"))
        val detail = formatTechnicalErrorDetail(nested)
        assertTrue(detail.contains("RuntimeException"))
        assertTrue(detail.contains("IllegalStateException"))
        assertFalse(detail.contains(fakeKey))
        assertFalse(detail.contains(fakeUuid))
    }

    @Test
    fun aiConnectionStatus_displayModelLabelIncludesServerVersionOnlyWhenDifferent() {
        assertEquals(
            "gemini-3.5-flash-lite",
            AiConnectionStatus(modelUsed = "gemini-3.5-flash-lite", serverModelVersion = "gemini-3.5-flash-lite").displayModelLabel
        )
        assertEquals(
            "gemini-3.5-flash-lite (gemini-3.5-flash-lite-001)",
            AiConnectionStatus(modelUsed = "gemini-3.5-flash-lite", serverModelVersion = "gemini-3.5-flash-lite-001").displayModelLabel
        )
        assertEquals(
            "gemini-3.8-flash",
            AiConnectionStatus(modelUsed = "gemini-3.8-flash", serverModelVersion = null).displayModelLabel
        )
    }

    @Test
    fun friendlyAiError_redactsSecretsInRawErrorDetails() {
        val fakeKey = "AIzaSyFakeKeyValueForUnitTest1234567890"
        val fakeToken = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturepart12345"
        val err = RuntimeException("Upstream failed key=$fakeKey Bearer $fakeToken")
        val msg = friendlyAiError(err, AppLang.VI)
        assertFalse("UI error must redact API key: $msg", msg.contains(fakeKey))
        assertFalse("UI error must redact Bearer/JWT token: $msg", msg.contains(fakeToken))
        assertTrue("UI error should include redaction placeholder: $msg", msg.contains("[REDACTED"))
    }
}
