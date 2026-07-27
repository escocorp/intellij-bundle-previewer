package esco

import com.intellij.codeInsight.hints.*
import com.intellij.codeInsight.hints.presentation.InlayPresentation
import com.intellij.lang.Language
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import javax.swing.JPanel

class BundleInlayProviderFactory : InlayHintsProviderFactory {

    override fun getProvidersInfo(): List<ProviderInfo<out Any>> {
        return Language.getRegisteredLanguages()
            .filter { it.id == "JAVA" || it.id == "kotlin" }
            .map { ProviderInfo(it, BundleInlayHintsProvider()) }
    }
}

class BundleInlayHintsProvider : InlayHintsProvider<NoSettings> {

    override val name: String = "Bundle Message Preview"
    override val key: SettingsKey<NoSettings> = SettingsKey("bundle.preview.hints")
    override val previewText: String? = "\"Resolved message text\""

    override fun createSettings(): NoSettings = NoSettings()

    override fun createConfigurable(settings: NoSettings): ImmediateConfigurable {
        return object : ImmediateConfigurable {
            override fun createComponent(listener: ChangeListener) = JPanel()
        }
    }

    override fun getCollectorFor(
        file: PsiFile,
        editor: Editor,
        settings: NoSettings,
        sink: InlayHintsSink
    ): InlayHintsCollector {
        return BundleCollector(editor)
    }
}

class BundleCollector(editor: Editor) : FactoryInlayHintsCollector(editor) {

    private val seen = mutableSetOf<Int>()

    override fun collect(element: PsiElement, editor: Editor, sink: InlayHintsSink): Boolean {
        val text = element.text ?: return true

        for (method in BUNDLE_METHODS) {
            val pattern = "$method(\""
            val localIdx = text.indexOf(pattern)
            if (localIdx < 0) continue

            val keyStart = localIdx + pattern.length
            val keyEnd = text.indexOf("\"", keyStart)
            if (keyEnd < 0) continue

            val key = text.substring(keyStart, keyEnd)
            if (key.isEmpty()) continue

            val docOffset = element.textRange.startOffset + keyEnd
            if (!seen.add(docOffset)) continue

            val localeService = LocaleService.getInstance()
            val resolved = localeService.getMessage(key) ?: continue

            val stripped = COLOR_CODE.replace(resolved, "")
            val displayText = if (stripped.length > 120) stripped.substring(0, 120) + "…" else stripped
            val trimmed = displayText.trim().replace("\n", " ")

            val hintOffset = element.textRange.startOffset + localIdx + method.length + 1
            val textPart = factory.smallText(trimmed)
            val pill = factory.roundWithBackgroundAndSmallInset(textPart)
            val withTooltip = factory.withTooltip("Bundle: $key", pill)

            sink.addInlineElement(hintOffset, true, withTooltip, false)
        }

        return true
    }

    companion object {
        private val COLOR_CODE = Regex("""\[[\w#]+]""")
        private val BUNDLE_METHODS = setOf(
            "sendMessage",
            "get",
            "infoMessage",
            "label",
            "sendBundle"
        )
    }
}
