package com.sytto.soundremote.engine

import android.content.Context
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

enum class WsStatus {
    CONNECTED,
    WAITING_AUTH,
    FAILED
}

class SamsungWsClient(context: Context) {
    private val prefs = context.getSharedPreferences("sytto_sound_prefs", Context.MODE_PRIVATE)
    private val generation = AtomicLong(0)
    @Volatile private var ws: WebSocket? = null
    @Volatile private var lastIp: String? = null
    @Volatile var isConnected = false
        private set

    private val deviceDisplayName: String by lazy {
        val model = Build.MODEL?.trim().orEmpty().ifBlank { "Android" }
        "SyttoSound $model"
    }

    private val client: OkHttpClient by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(c: Array<X509Certificate>, a: String) {}
            override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        }
        OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier { _, _ -> true }
            .pingInterval(15, TimeUnit.SECONDS)
            .connectTimeout(2, TimeUnit.SECONDS)
            .build()
    }

    private val probeClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(900, TimeUnit.MILLISECONDS)
            .readTimeout(900, TimeUnit.MILLISECONDS)
            .callTimeout(1200, TimeUnit.MILLISECONDS)
            .build()
    }

    fun verifySamsungTv(ip: String, expectedMac: String = NetworkUtils.TV_MAC): NetworkUtils.TvMatch {
        return try {
            val req = Request.Builder()
                .url("https://$ip:8002/api/v2/")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return NetworkUtils.TvMatch.NONE
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return NetworkUtils.TvMatch.NONE
                val json = JSONObject(body)
                val device = json.optJSONObject("device")
                val wifiMac = device?.optString("wifiMac").orEmpty()
                val rawContainsMac = body.contains(expectedMac, ignoreCase = true)
                when {
                    wifiMac.equals(expectedMac, ignoreCase = true) || rawContainsMac ->
                        NetworkUtils.TvMatch.EXACT_MAC
                    device != null || body.contains("Samsung", ignoreCase = true) ->
                        NetworkUtils.TvMatch.SAMSUNG_TV
                    else -> NetworkUtils.TvMatch.NONE
                }
            }
        } catch (_: Exception) {
            NetworkUtils.TvMatch.NONE
        }
    }

    fun connect(ip: String, onStatus: (WsStatus) -> Unit = {}) {
        val myGen = generation.incrementAndGet()
        val prev = ws
        ws = null
        isConnected = false
        prev?.close(1000, "reconnect")

        lastIp = ip
        val nameB64 = Base64.encodeToString(deviceDisplayName.toByteArray(), Base64.NO_WRAP)
        val savedToken = prefs.getString("ws_token", null)
        val hadToken = !savedToken.isNullOrBlank()
        val url = buildString {
            append("wss://$ip:8002/api/v2/channels/samsung.remote.control?name=$nameB64")
            if (hadToken) append("&token=$savedToken")
        }

        val newSocket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (generation.get() != myGen) return
                if (hadToken) {
                    isConnected = true
                    onStatus(WsStatus.CONNECTED)
                } else {
                    isConnected = false
                    onStatus(WsStatus.WAITING_AUTH)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (generation.get() != myGen) return
                runCatching {
                    val json = JSONObject(text)
                    val event = json.optString("event")
                    val newToken = json.optJSONObject("data")?.optString("token")
                    if (!newToken.isNullOrBlank()) {
                        prefs.edit().putString("ws_token", newToken).apply()
                    }
                    when (event) {
                        "ms.channel.connect" -> {
                            isConnected = true
                            onStatus(WsStatus.CONNECTED)
                        }
                        "ms.channel.unauthorized", "ms.channel.timeOut" -> {
                            if (hadToken) {
                                prefs.edit().remove("ws_token").apply()
                            }
                            isConnected = false
                            onStatus(WsStatus.WAITING_AUTH)
                        }
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (generation.get() != myGen) return
                isConnected = false
                onStatus(WsStatus.FAILED)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (generation.get() != myGen) return
                isConnected = false
                onStatus(WsStatus.FAILED)
            }
        })
        if (generation.get() == myGen) {
            ws = newSocket
        } else {
            newSocket.close(1000, "superseded")
        }
    }

    suspend fun connectAndWait(
        ip: String,
        timeoutMs: Long = 2500,
        onStatus: (WsStatus) -> Unit = {}
    ): WsStatus {
        val initial = CompletableDeferred<WsStatus>()
        connect(ip) { status ->
            if (!initial.isCompleted) {
                initial.complete(status)
            }
            onStatus(status)
        }
        return withTimeoutOrNull(timeoutMs) { initial.await() } ?: WsStatus.FAILED
    }

    fun sendKey(key: String): Boolean {
        if (!isConnected) return false
        val payload = """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"$key","Option":"false","TypeOfRemote":"SendRemoteKey"}}"""
        return ws?.send(payload) == true
    }

    fun sendText(text: String): Boolean {
        if (!isConnected) return false
        val b64 = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP)
        val ok = ws?.send("""{"method":"ms.remote.control","params":{"Cmd":"$b64","DataOfCmd":"base64","TypeOfRemote":"SendInputString"}}""") == true
        ws?.send("""{"method":"ms.remote.control","params":{"TypeOfRemote":"SendInputEnd"}}""")
        return ok
    }

    fun launchApp(appId: String): Boolean {
        val ip = lastIp
        if (!ip.isNullOrBlank()) {
            val req = Request.Builder()
                .url("https://$ip:8002/api/v2/applications/$appId")
                .post("".toRequestBody(null))
                .build()
            client.newCall(req).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {}
                override fun onResponse(call: Call, response: Response) {
                    response.close()
                }
            })
        }
        if (!isConnected) return false
        val payload = """{"method":"ms.channel.emit","params":{"event":"ed.apps.launch","to":"host","data":{"appId":"$appId","action_type":"DEEP_LINK","metaTag":""}}}"""
        return ws?.send(payload) == true
    }
}
