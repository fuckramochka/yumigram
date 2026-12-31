package com.exteragram.messenger.badges

import org.telegram.tgnet.TLRPC
import org.telegram.tlgen.*;

/** Trusted plugin repository markers retained from the SDK's source channel. */
object BadgesController {
    data class BadgeDTO(val documentId: Long)

    val TRUSTED_BADGE = BadgeDTO(5452008215409629764L)

    private val trustedPluginSources = setOf(
        2562664432L,
        2227431611L,
    )

    @JvmStatic
    fun isTrusted(id: Long): Boolean = trustedPluginSources.contains(id)

    @JvmStatic
    fun isExtera(id: Long): Boolean = false

    @JvmStatic
    fun getBadge(chat: TLGen_Chat?): BadgeDTO? = chat?.takeIf { isTrusted(it.id) }?.let { TRUSTED_BADGE }
}
