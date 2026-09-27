package mbds.smartrccar.gateway.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class PairingScheme {
    SMARTRCCAR,
    HTTPS,
    ;

    companion object {
        fun of(raw: String): PairingScheme =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: throw IllegalArgumentException("unknown pairing scheme: $raw")
    }
}

object PairingLink {

    fun forCode(publicUrl: String, scheme: PairingScheme, code: PairingCode): String {
        val gateway = publicUrl.trimEnd('/')
        val query = "gateway=${encode(gateway)}&code=${code.value}"
        return when (scheme) {
            PairingScheme.SMARTRCCAR -> "smartrccar://pair?$query"
            PairingScheme.HTTPS -> "$gateway/pair?$query"
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)
}
