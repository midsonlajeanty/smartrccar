package mbds.smartrccar.controller.adapters.video

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.ports.CarEndpoint

/**
 * The MJPEG fallback, shown in a WebView.
 *
 * A WebView is the shortest path to a multipart stream on Android, and the
 * contract keeps this path alive until the demonstration precisely because it
 * is short. The page is a bare black background with one image filling it: no
 * scrolling, no zoom, nothing the thumb can move by accident while driving.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MjpegVideo(endpoint: CarEndpoint, modifier: Modifier = Modifier) {
    val url = remember(endpoint) {
        "http://${endpoint.host}:${Envelope.VIDEO_PORT}${Envelope.VIDEO_PATH}"
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(Color.BLACK)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.apply {
                    javaScriptEnabled = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = false
                    displayZoomControls = false
                    cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
                }
                // The thumb belongs to the controls, never to the picture.
                setOnTouchListener { _, _ -> true }
            }
        },
        update = { view -> view.loadDataWithBaseURL(url, page(url), "text/html", "utf-8", null) },
    )

    DisposableEffect(url) {
        onDispose { }
    }
}

private fun page(url: String): String =
    """
    <!doctype html>
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
      html,body{margin:0;height:100%;background:#000;overflow:hidden}
      img{width:100%;height:100%;object-fit:cover;display:block}
    </style>
    <img src="$url" alt="">
    """.trimIndent()
