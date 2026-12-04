package mbds.smartrccar.controller.domain

import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GatewayAddress(initial: String, private val remember: (String) -> Unit) {
    private val current = MutableStateFlow(initial)
    val url: StateFlow<String> = current.asStateFlow()

    val signalingUrl: String
        get() = "${current.value.replaceFirst("http", "ws")}/ws/signaling"

    fun moveTo(address: String): Boolean {
        val valid = webAddress(address) ?: return false
        current.value = valid
        remember(valid)
        return true
    }
}

internal fun webAddress(text: String): String? {
    val trimmed = text.trim().trimEnd('/')
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    return trimmed.takeIf { uri.scheme in setOf("http", "https") && uri.host != null }
}
