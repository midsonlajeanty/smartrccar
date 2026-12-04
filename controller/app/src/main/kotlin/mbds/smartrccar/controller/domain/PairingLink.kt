package mbds.smartrccar.controller.domain

import java.net.URI
import java.net.URLDecoder

private val SIX_DIGITS = Regex("[0-9]{6}")

data class PairingLink(val gateway: String, val code: String) {
    companion object {
        fun parse(text: String): PairingLink? {
            val uri = runCatching { URI(text.trim()) }.getOrNull() ?: return null
            if (!uri.isPairingLink()) return null

            val query = uri.rawQuery.orEmpty().split('&').associate {
                it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
            }
            val gateway = webAddress(query["gateway"].orEmpty()) ?: return null
            val code = query["code"].orEmpty()
            return if (SIX_DIGITS.matches(code)) PairingLink(gateway, code) else null
        }

        private fun URI.isPairingLink(): Boolean = when (scheme) {
            "smartrccar" -> host == "pair"
            "https" -> path == "/pair"
            else -> false
        }
    }
}
