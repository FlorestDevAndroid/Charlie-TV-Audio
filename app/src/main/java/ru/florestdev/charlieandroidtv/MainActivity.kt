@file:OptIn(ExperimentalTvMaterial3Api::class)

package ru.florestdev.charlieandroidtv

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import ru.florestdev.charlieandroidtv.ui.theme.CharlieAndroidTVTheme
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private lateinit var ws: TvWebSocketManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ws = TvWebSocketManager(this).also { it.connect() }
        setContent {
            CharlieAndroidTVTheme {
                Surface(modifier = Modifier.fillMaxSize(), shape = RectangleShape) {
                    Greeting("Android TV")
                }
            }
        }
    }

    override fun onDestroy() { super.onDestroy(); ws.disconnect() }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) = Text("KIRILL BORISENKO (FLOREST.DEV) ANDROID TV APPLICATION FOR WEBSOCKET CONNECTION.", modifier)

class TvWebSocketManager(private val ctx: Context) {
    private val client = OkHttpClient.Builder().pingInterval(30, TimeUnit.SECONDS).build()
    private var ws: WebSocket? = null
    private val handler = Handler(Looper.getMainLooper())
    private val exec = TvCommandExecutor(ctx)

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) { Log.i(TAG, "open") }
        override fun onMessage(webSocket: WebSocket, text: String) {
            Log.i(TAG, "recv: $text")
            try {
                val j = JSONObject(text)
                val instr = j.optString("instruction")
                if (instr.isNotEmpty()) exec.execute(instr, j)
            } catch (e: Exception) { Log.e(TAG, "json: ${e.message}") }
        }
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "fail: ${t.message}"); reconnect()
        }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { reconnect() }
    }

    fun connect() {
        ws = client.newWebSocket(
            Request.Builder().url("wss://tv-gateway.florest.dev:1205").build(), listener
        )
    }

    fun disconnect() {
        ws?.close(1000, "bye"); ws = null
        client.dispatcher.executorService.shutdown()
    }

    private fun reconnect() = handler.postDelayed({ connect() }, 5000)

    companion object { private const val TAG = "TvWS" }
}

class TvCommandExecutor(private val ctx: Context) {
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun execute(instr: String, j: JSONObject) {
        Log.i(TAG, "exec: $instr")
        when (instr.lowercase()) {
            "volume_up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "volume_down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "volume_mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            "volume_unmute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
            "volume_set" -> j.optInt("level", -1).let { lv ->
                if (lv in 0..am.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, lv, AudioManager.FLAG_SHOW_UI)
            }
            "play" -> media(KeyEvent.KEYCODE_MEDIA_PLAY)
            "pause" -> media(KeyEvent.KEYCODE_MEDIA_PAUSE)
            "play_pause" -> media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            "stop" -> media(KeyEvent.KEYCODE_MEDIA_STOP)
            "next" -> media(KeyEvent.KEYCODE_MEDIA_NEXT)
            "previous" -> media(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            "dpad_up" -> a11y(KeyEvent.KEYCODE_DPAD_UP)
            "dpad_down" -> a11y(KeyEvent.KEYCODE_DPAD_DOWN)
            "dpad_left" -> a11y(KeyEvent.KEYCODE_DPAD_LEFT)
            "dpad_right" -> a11y(KeyEvent.KEYCODE_DPAD_RIGHT)
            "dpad_center" -> a11y(KeyEvent.KEYCODE_DPAD_CENTER)
            "back" -> a11y(KeyEvent.KEYCODE_BACK)
            "home" -> a11y(KeyEvent.KEYCODE_HOME)
            "menu" -> a11y(KeyEvent.KEYCODE_MENU)
            "open_app" -> j.optString("package").takeIf { it.isNotEmpty() }?.let(::openApp)
            "open_url" -> j.optString("url").takeIf { it.isNotEmpty() }?.let(::openUrl)
            else -> Log.w(TAG, "unknown: $instr")
        }
    }

    private fun media(code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun a11y(code: Int) {
        TvControlService.instance?.sendKey(code)
            ?: Log.e(TAG, "AccessibilityService не включён")
    }

    private fun openApp(pkg: String) {
        val i = ctx.packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: ctx.packageManager.getLaunchIntentForPackage(pkg)
        i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { ctx.startActivity(it) }
            ?: Log.w(TAG, "no launch intent: $pkg")
    }

    private fun openUrl(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Log.e(TAG, "openUrl: ${it.message}") }
    }

    companion object { private const val TAG = "TvExec" }
}