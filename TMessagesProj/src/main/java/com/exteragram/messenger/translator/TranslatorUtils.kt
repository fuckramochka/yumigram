package com.exteragram.messenger.translator

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.TranslateController
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tlgen.*;

/** Locale and translation helpers for the plugin UI's optional server-side translations. */
object TranslatorUtils {
    interface TranslateCallback {
        fun onSuccess(translatedText: String?)
        fun onFailed()
    }

    @JvmStatic
    fun getResolvedTargetLanguageCode(): String = TranslateController.currentLanguage()?.takeIf { it.isNotBlank() } ?: "en"

    @JvmStatic
    fun isRestrictedLanguage(language: String): Boolean =
        language.isBlank() || language == TranslateController.UNKNOWN_LANGUAGE

    @JvmStatic
    fun translate(sourceText: String, fromLanguage: String, toLanguage: String, callback: TranslateCallback) {
        if (sourceText.isBlank()) {
            callback.onFailed()
            return
        }
        val req = TLMethod_messages_translateText().apply {
            flags = flags or 2
            this.text.add(TLRPC.TL_textWithEntities().apply { this.text = sourceText })
            to_lang = toLanguage.trim().let { if (it == "nb") "no" else it }
        }
        ConnectionsManager.getInstance(UserConfig.selectedAccount).sendRequest(req) { response, _ ->
            AndroidUtilities.runOnUIThread {
                val translated = (response as? TLGen_messages_TranslatedText)
                    ?.result?.firstOrNull()?.text
                if (translated.isNullOrBlank()) {
                    callback.onFailed()
                } else {
                    callback.onSuccess(translated)
                }
            }
        }
    }
}
