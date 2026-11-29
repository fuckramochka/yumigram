/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.plugins

import com.exteragram.messenger.utils.chats.ChatUtils
import org.telegram.messenger.MessageObject
import org.telegram.ui.ActionBar.BaseFragment
import java.io.File

/** Opens `.plugin` files shared as Telegram documents. */
object PluginFileHandler {
    @JvmStatic
    fun open(fragment: BaseFragment, message: MessageObject?): Boolean {
        val fileName = message?.documentName ?: return false
        val path = ChatUtils.getInstance().getPathToMessage(message)
        if (path.isNullOrEmpty()) {
            return false
        }
        return open(fragment, File(path), fileName, message)
    }

    @JvmStatic
    fun open(fragment: BaseFragment, file: File, fileName: String?, source: MessageObject?): Boolean {
        if (!PluginsController.isPlugin(file, source)) {
            return false
        }
        PluginsController.getInstance().showInstallDialog(fragment, source, file.absolutePath)
        return true
    }
}
