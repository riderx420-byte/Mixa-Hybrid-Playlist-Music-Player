package com.example.data.extensions

import android.util.Base64
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.define
import com.dokar.quickjs.binding.function
import com.example.domain.model.ExtensionSettingType
import com.example.domain.model.InstalledExtension
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-extension persistent in-memory cookie jar matching Mornye's automatic cookie management.
 * Required by session-based web providers such as Amazon Music (CSRF/session cookies)
 * and Spotify Web (sp_t / sp_key / sp_dc cookies).
 */
private class ExtensionCookieJar : CookieJar {
    private val cookies = ConcurrentHashMap<String, Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = System.currentTimeMillis()
        cookies.forEach { cookie ->
            val key = "${cookie.domain.lowercase()}|${cookie.path}|${cookie.name}"
            if (cookie.expiresAt < now || cookie.value.isEmpty()) {
                this.cookies.remove(key)
            } else {
                this.cookies[key] = cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val matching = mutableListOf<Cookie>()
        val expiredKeys = mutableListOf<String>()
        cookies.forEach { (key, cookie) ->
            if (cookie.expiresAt < now) {
                expiredKeys += key
            } else if (cookie.matches(url)) {
                matching += cookie
            }
        }
        expiredKeys.forEach { cookies.remove(it) }
        return matching
    }

    fun snapshotMapForUrl(url: HttpUrl?): Map<String, String> {
        val now = System.currentTimeMillis()
        val out = linkedMapOf<String, String>()
        cookies.values.forEach { cookie ->
            if (cookie.expiresAt >= now && (url == null || cookie.matches(url))) {
                out[cookie.name] = cookie.value
            }
        }
        return out
    }

    fun clear() {
        cookies.clear()
    }
}

/**
 * Sandboxed embedded QuickJS runtime for executing Mornye-style .sflx JavaScript providers.
 * Enforces execution timeouts, isolated threads, per-extension cookie jars, clean globalThis
 * bootstrapping (avoiding top-level lexical identifier collisions), Mornye crypto/TOTP helpers,
 * transparent gzip decompression, exact Content-Type preservation, and manifest host allowlists.
 */
class QuickJsExtensionRuntime(
    private val okHttpClient: OkHttpClient,
    private val secretsStore: ExtensionSecretsStore
) {
    private class WarmExtensionSession(
        val extensionId: String,
        val scriptHash: Int,
        val executor: ExecutorService,
        val dispatcher: ExecutorCoroutineDispatcher,
        val quickJs: QuickJs,
        val mutex: Mutex = Mutex()
    ) {
        @Volatile
        var activeDeferred: CompletableDeferred<String>? = null

        @Volatile
        var idleEvictJob: Job? = null

        @Volatile
        var isBootstrapped: Boolean = false

        @Volatile
        var isDisposed: Boolean = false

        fun dispose() {
            if (isDisposed) return
            isDisposed = true
            idleEvictJob?.cancel()
            idleEvictJob = null
            activeDeferred?.cancel()
            activeDeferred = null
            runCatching { quickJs.close() }
            runCatching { dispatcher.close() }
            runCatching { executor.shutdownNow() }
        }
    }

    private val cookieJars = ConcurrentHashMap<String, ExtensionCookieJar>()
    private val warmSessions = ConcurrentHashMap<String, WarmExtensionSession>()
    private val sessionGuard = Any()
    private val poolScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()

    private fun cookieJarFor(extensionId: String): ExtensionCookieJar {
        return cookieJars.computeIfAbsent(extensionId) { ExtensionCookieJar() }
    }

    fun clearCookiesForExtension(extensionId: String) {
        cookieJars[extensionId]?.clear()
    }

    fun evictExtension(extensionId: String) {
        val removed = synchronized(sessionGuard) {
            warmSessions.remove(extensionId)
        }
        removed?.dispose()
    }

    fun evictAll() {
        val snapshot = synchronized(sessionGuard) {
            val values = warmSessions.values.toList()
            warmSessions.clear()
            values
        }
        snapshot.forEach { it.dispose() }
    }

    private fun acquireSession(extension: InstalledExtension, scriptHash: Int): WarmExtensionSession {
        var staleToDispose: WarmExtensionSession? = null
        val session = synchronized(sessionGuard) {
            val existing = warmSessions[extension.id]
            if (existing != null && !existing.isDisposed && existing.scriptHash == scriptHash) {
                existing.idleEvictJob?.cancel()
                existing
            } else {
                staleToDispose = existing
                val executor = Executors.newSingleThreadExecutor { r ->
                    Thread(r, "sonora-qjs-${extension.id}").apply { isDaemon = true }
                }
                val dispatcher = executor.asCoroutineDispatcher()
                val quickJs = QuickJs.create(dispatcher)
                val fresh = WarmExtensionSession(
                    extensionId = extension.id,
                    scriptHash = scriptHash,
                    executor = executor,
                    dispatcher = dispatcher,
                    quickJs = quickJs
                )
                warmSessions[extension.id] = fresh
                fresh
            }
        }
        staleToDispose?.dispose()
        return session
    }

    private fun scheduleIdleEviction(session: WarmExtensionSession) {
        session.idleEvictJob?.cancel()
        session.idleEvictJob = poolScope.launch {
            delay(IDLE_EVICTION_MS)
            val shouldDispose = synchronized(sessionGuard) {
                if (warmSessions[session.extensionId] === session && !session.mutex.isLocked) {
                    warmSessions.remove(session.extensionId)
                    true
                } else {
                    false
                }
            }
            if (shouldDispose) {
                session.dispose()
            }
        }
    }

    suspend fun invokeHook(
        extension: InstalledExtension,
        scriptSource: String,
        hookNames: List<String>,
        argsJsonArray: String,
        timeoutMs: Long = 25_000L
    ): String {
        val scriptHash = scriptSource.hashCode() * 31 + scriptSource.length
        val session = acquireSession(extension, scriptHash)
        var fatalFailure = false
        return try {
            session.mutex.withLock {
                if (session.isDisposed) {
                    return@withLock invokeHookFresh(extension, scriptSource, hookNames, argsJsonArray, timeoutMs)
                }
                session.idleEvictJob?.cancel()
                val asyncResult = CompletableDeferred<String>()
                session.activeDeferred = asyncResult
                try {
                    withTimeout(timeoutMs) {
                        if (!session.isBootstrapped) {
                            bindHostApis(session.quickJs, extension) { session.activeDeferred }
                            // Step 1: Install all host APIs on globalThis inside an IIFE so ZERO top-level
                            // `const`/`let` declarations pollute the extension's lexical scope (prevents
                            // `SyntaxError: invalid redefinition of lexical identifier` in scripts that declare
                            // `const config`, `const auth`, `const settings`, `const utils`, etc.).
                            session.quickJs.evaluate<Any?>(JS_BOOTSTRAP_IIFE)

                            // Step 2: Evaluate the extension entry script once per warm session.
                            session.quickJs.evaluate<Any?>(scriptSource)
                            session.isBootstrapped = true
                        }

                        // Step 3: Dispatch target hook (initializing once per session) and await completion.
                        val hookArrayLiteral = hookNames.joinToString(",") { JSONObject.quote(it) }
                        val quotedArgs = JSONObject.quote(argsJsonArray)
                        val immediate = session.quickJs.evaluate<String?>(
                            "globalThis.__sonoraDispatch([$hookArrayLiteral], $quotedArgs);"
                        )
                        when (immediate) {
                            "__SONORA_ASYNC_PENDING__", "__SONORA_REJECTED__" -> asyncResult.await()
                            null -> if (asyncResult.isCompleted) asyncResult.await() else "null"
                            else -> immediate
                        }
                    }
                } catch (err: Throwable) {
                    // Evict session on timeouts, cancellation, or bootstrap syntax/engine errors so next call starts clean
                    if (!session.isBootstrapped ||
                        err is kotlinx.coroutines.TimeoutCancellationException ||
                        err is kotlinx.coroutines.CancellationException
                    ) {
                        fatalFailure = true
                    }
                    throw err
                } finally {
                    session.activeDeferred = null
                    if (!fatalFailure && !session.isDisposed) {
                        scheduleIdleEviction(session)
                    }
                }
            }
        } finally {
            if (fatalFailure) {
                synchronized(sessionGuard) {
                    if (warmSessions[session.extensionId] === session) {
                        warmSessions.remove(session.extensionId)
                    }
                }
                session.dispose()
            }
        }
    }

    private suspend fun invokeHookFresh(
        extension: InstalledExtension,
        scriptSource: String,
        hookNames: List<String>,
        argsJsonArray: String,
        timeoutMs: Long
    ): String {
        val executor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "sonora-qjs-fresh-${extension.id}").apply { isDaemon = true }
        }
        val dispatcher = executor.asCoroutineDispatcher()
        val quickJs = QuickJs.create(dispatcher)
        val asyncResult = CompletableDeferred<String>()
        return try {
            withTimeout(timeoutMs) {
                bindHostApis(quickJs, extension) { asyncResult }
                quickJs.evaluate<Any?>(JS_BOOTSTRAP_IIFE)
                quickJs.evaluate<Any?>(scriptSource)
                val hookArrayLiteral = hookNames.joinToString(",") { JSONObject.quote(it) }
                val quotedArgs = JSONObject.quote(argsJsonArray)
                val immediate = quickJs.evaluate<String?>(
                    "globalThis.__sonoraDispatch([$hookArrayLiteral], $quotedArgs);"
                )
                when (immediate) {
                    "__SONORA_ASYNC_PENDING__", "__SONORA_REJECTED__" -> asyncResult.await()
                    null -> if (asyncResult.isCompleted) asyncResult.await() else "null"
                    else -> immediate
                }
            }
        } finally {
            runCatching { quickJs.close() }
            runCatching { dispatcher.close() }
            runCatching { executor.shutdownNow() }
        }
    }

    private fun bindHostApis(
        quickJs: QuickJs,
        extension: InstalledExtension,
        activeDeferredProvider: () -> CompletableDeferred<String>?
    ) {
        val allowedHosts = extension.manifest.allowedHosts
        val extensionJar = cookieJarFor(extension.id)

        quickJs.define("console") {
            function("log") { /* Silent sandbox console in production */ }
            function("warn") { /* Silent sandbox console in production */ }
            function("error") { /* Silent sandbox console in production */ }
            function("info") { /* Silent sandbox console in production */ }
            function("debug") { /* Silent sandbox console in production */ }
        }

        quickJs.function<String, String>("__sonora_resolve") { payload ->
            activeDeferredProvider()?.complete(payload)
            ""
        }

        quickJs.function<String, String>("__sonora_reject") { errMsg ->
            val ex = if (errMsg.contains("Blocked by extension sandbox")) {
                SecurityException(errMsg)
            } else {
                IllegalStateException(errMsg)
            }
            activeDeferredProvider()?.completeExceptionally(ex)
            ""
        }

        quickJs.function<String, String>("__sonora_get_setting") { key ->
            val defaultVal = extension.manifest.settingsSchema
                .firstOrNull { it.key == key }
                ?.defaultValue
                .orEmpty()
            secretsStore.getSetting(extension.id, key, defaultVal)
        }

        quickJs.function<String>("__sonora_set_setting") { args ->
            val key = args.getOrNull(0)?.toString().orEmpty()
            val value = args.getOrNull(1)?.toString().orEmpty()
            val isSecret = args.getOrNull(2)?.toString() == "true"
            if (key.isNotBlank()) {
                val schema = extension.manifest.settingsSchema.firstOrNull { it.key == key }
                secretsStore.setSetting(
                    extension.id,
                    key,
                    if (value.isEmpty() && args.getOrNull(1) == null) "" else value,
                    isSecret || schema?.type == ExtensionSettingType.SECRET
                )
            }
            ""
        }

        quickJs.function<String>("__sonora_get_all_settings") { _ ->
            val obj = JSONObject()
            val schemaByKey = extension.manifest.settingsSchema.associateBy { it.key }
            extension.manifest.settingsSchema.forEach { field ->
                if (field.defaultValue.isNotBlank()) {
                    putTypedSetting(obj, field.key, field.defaultValue, field.type)
                }
            }
            secretsStore.getAllSettings(extension.id).forEach { (k, v) ->
                putTypedSetting(obj, k, v, schemaByKey[k]?.type)
            }
            obj.toString()
        }

        quickJs.function<String, String>("__sonora_atob") { b64 ->
            val clean = b64.replace(Regex("\\s+"), "").replace('-', '+').replace('_', '/')
            val padded = when (clean.length % 4) {
                2 -> "$clean=="
                3 -> "$clean="
                else -> clean
            }
            String(Base64.decode(padded, Base64.DEFAULT), Charsets.ISO_8859_1)
        }

        quickJs.function<String, String>("__sonora_btoa") { raw ->
            Base64.encodeToString(raw.toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)
        }

        quickJs.function<String, String>("__sonora_base64_encode_utf8") { raw ->
            Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }

        quickJs.function<String, String>("__sonora_base64_decode_utf8") { b64 ->
            val clean = b64.replace(Regex("\\s+"), "").replace('-', '+').replace('_', '/')
            val padded = when (clean.length % 4) {
                2 -> "$clean=="
                3 -> "$clean="
                else -> clean
            }
            String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
        }

        quickJs.function<String, String>("__sonora_base64_encode_bytes") { bytesJson ->
            val bytes = decodeBytesArg(bytesJson)
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        quickJs.function<String, String>("__sonora_md5") { input ->
            val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        }

        quickJs.function<String, String>("__sonora_sha1") { input ->
            val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        }

        quickJs.function<String, String>("__sonora_sha256") { input ->
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        }

        quickJs.function<String, String>("__sonora_sha512") { input ->
            val digest = MessageDigest.getInstance("SHA-512").digest(input.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        }

        quickJs.function<String>("__sonora_hmac") { args ->
            val algoRaw = args.getOrNull(0)?.toString().orEmpty().uppercase()
            val key = args.getOrNull(1)?.toString().orEmpty()
            val msg = args.getOrNull(2)?.toString().orEmpty()
            val digest = computeHmacBytes(algoRaw, key.toByteArray(Charsets.UTF_8), msg.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        }

        quickJs.function<String>("__sonora_hmac_b64") { args ->
            val algoRaw = args.getOrNull(0)?.toString().orEmpty().uppercase()
            val key = args.getOrNull(1)?.toString().orEmpty()
            val msg = args.getOrNull(2)?.toString().orEmpty()
            val digest = computeHmacBytes(algoRaw, key.toByteArray(Charsets.UTF_8), msg.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(digest, Base64.NO_WRAP)
        }

        // Exact Mornye TOTP helper: utils.hmacSHA1(keyBytes, messageBytes) -> 20-byte unsigned int array
        quickJs.function<String>("__sonora_hmac_bytes") { args ->
            val algoRaw = args.getOrNull(0)?.toString().orEmpty().uppercase()
            val keyRaw = args.getOrNull(1)?.toString().orEmpty()
            val msgRaw = args.getOrNull(2)?.toString().orEmpty()
            val keyBytes = decodeBytesArg(keyRaw)
            val msgBytes = decodeBytesArg(msgRaw)
            val digest = computeHmacBytes(algoRaw, keyBytes, msgBytes)
            JSONArray().apply {
                digest.forEach { put(it.toInt() and 0xFF) }
            }.toString()
        }

        quickJs.function<String, String>("__sonora_random_bytes") { countStr ->
            val count = countStr.toIntOrNull()?.coerceIn(1, 1024) ?: 16
            val bytes = ByteArray(count)
            secureRandom.nextBytes(bytes)
            JSONArray().apply {
                bytes.forEach { put(it.toInt() and 0xFF) }
            }.toString()
        }

        quickJs.function<String>("__sonora_uuid") { _ ->
            UUID.randomUUID().toString()
        }

        quickJs.function<String, String>("__sonora_url_encode") { s ->
            URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        }

        quickJs.function<String, String>("__sonora_url_decode") { s ->
            runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
        }

        quickJs.function<String, String>("__sonora_sleep") { msStr ->
            val ms = msStr.toLongOrNull()?.coerceIn(0L, 5_000L) ?: 0L
            if (ms > 0L) runCatching { Thread.sleep(ms) }
            ""
        }

        quickJs.function<String>("__sonora_clear_cookies") { _ ->
            extensionJar.clear()
            ""
        }

        quickJs.function<String, String>("__sonora_get_cookies") { urlStr ->
            val parsedUrl = urlStr.takeIf { it.isNotBlank() }?.toHttpUrlOrNull()
            JSONObject(extensionJar.snapshotMapForUrl(parsedUrl) as Map<*, *>).toString()
        }

        quickJs.function<String, String>("__sonora_http_request") { reqJson ->
            executeSandboxedHttp(reqJson, allowedHosts, extensionJar)
        }
    }

    private fun putTypedSetting(obj: JSONObject, key: String, rawValue: String, type: ExtensionSettingType?) {
        if (rawValue.startsWith(JSON_STORAGE_PREFIX)) {
            val inner = rawValue.removePrefix(JSON_STORAGE_PREFIX)
            val parsed = runCatching { org.json.JSONTokener(inner).nextValue() }.getOrNull()
            if (parsed != null) {
                obj.put(key, parsed)
                return
            }
        }
        when (type) {
            ExtensionSettingType.BOOLEAN -> obj.put(key, rawValue.equals("true", ignoreCase = true))
            else -> obj.put(key, rawValue)
        }
    }

    private fun executeSandboxedHttp(
        reqJson: String,
        allowedHosts: Set<String>,
        cookieJar: ExtensionCookieJar
    ): String {
        return try {
            val reqObj = JSONObject(reqJson)
            val url = reqObj.optString("url").trim()
            val parsedHost = runCatching { URI(url).host?.lowercase() }.getOrNull()
                ?: return JSONObject()
                    .put("securityError", true)
                    .put("error", "Malformed extension URL: $url")
                    .toString()

            if (allowedHosts.isNotEmpty() && !isHostAllowed(parsedHost, allowedHosts)) {
                return JSONObject()
                    .put("securityError", true)
                    .put("error", "Blocked by extension sandbox: host '$parsedHost' is not declared in manifest allowedHosts")
                    .toString()
            }

            val method = reqObj.optString("method", "GET").ifBlank { "GET" }.uppercase()
            val bodyStr = if (reqObj.has("body") && !reqObj.isNull("body")) {
                reqObj.opt("body")?.toString()
            } else {
                null
            }
            val headersObj = reqObj.optJSONObject("headers")
            var contentType = "application/json"
            var hasUserAgent = false
            var manualCookieHeader: String? = null

            val builder = Request.Builder().url(url)
            headersObj?.keys()?.forEach { key ->
                val v = headersObj.optString(key)
                if (shouldStripCallerHeader(key)) return@forEach
                if (key.equals("Content-Type", ignoreCase = true) && v.isNotBlank()) {
                    contentType = v
                    return@forEach
                }
                if (key.equals("User-Agent", ignoreCase = true) && v.isNotBlank()) {
                    hasUserAgent = true
                }
                if (key.equals("Cookie", ignoreCase = true) && v.isNotBlank()) {
                    manualCookieHeader = v
                } else if (v.isNotBlank()) {
                    builder.header(key, v)
                }
            }
            if (!hasUserAgent) {
                builder.header("User-Agent", DEFAULT_USER_AGENT)
            }

            // Merge per-extension CookieJar cookies with any explicit Cookie header from the extension
            val parsedHttpUrl = url.toHttpUrlOrNull()
            if (manualCookieHeader != null) {
                val mergedCookies = linkedMapOf<String, String>()
                if (parsedHttpUrl != null) {
                    cookieJar.loadForRequest(parsedHttpUrl).forEach { c ->
                        mergedCookies[c.name] = c.value
                    }
                }
                manualCookieHeader!!.split(";").forEach { part ->
                    val trimmed = part.trim()
                    val eqIdx = trimmed.indexOf('=')
                    if (eqIdx > 0) {
                        mergedCookies[trimmed.substring(0, eqIdx).trim()] =
                            trimmed.substring(eqIdx + 1).trim()
                    }
                }
                if (mergedCookies.isNotEmpty()) {
                    builder.header(
                        "Cookie",
                        mergedCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                    )
                }
            }

            // CRITICAL: Use ByteArray.toRequestBody(mediaType) instead of String.toRequestBody(mediaType)!
            // OkHttp's String.toRequestBody silently appends `; charset=utf-8` to `application/json`,
            // which strict APIs like Spotify's `clienttoken.spotify.com/v1/clienttoken` reject with HTTP 400.
            val requestBody = when (method) {
                "POST", "PUT", "PATCH" -> buildExactRequestBody(bodyStr ?: "", contentType)
                "DELETE" -> bodyStr?.let { buildExactRequestBody(it, contentType) }
                else -> null
            }
            builder.method(method, requestBody)

            val followRedirects = reqObj.optBoolean("followRedirects", true)
            val timeoutMs = reqObj.optLong("timeoutMs", 0L).coerceIn(0L, 25_000L)
            val callClient = okHttpClient.newBuilder()
                .cookieJar(cookieJar)
                .followRedirects(followRedirects)
                .followSslRedirects(followRedirects)
                .apply {
                    if (timeoutMs > 0L) {
                        callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                        readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                    }
                }
                .build()

            val responseJson = JSONObject()
            callClient.newCall(builder.build()).execute().use { resp ->
                val text = runCatching { resp.body?.string().orEmpty() }.getOrElse {
                    throw IOException("Failed reading response from $parsedHost: ${it.message}")
                }
                responseJson.put("status", resp.code)
                responseJson.put("ok", resp.isSuccessful)
                responseJson.put("body", text)
                responseJson.put("url", resp.request.url.toString())
                responseJson.put("finalUrl", resp.request.url.toString())

                val respHeaders = JSONObject()
                val setCookiesArray = JSONArray()
                val setCookieList = mutableListOf<String>()
                resp.headers.names().forEach { name ->
                    val values = resp.headers(name)
                    if (name.equals("Set-Cookie", ignoreCase = true)) {
                        values.forEach {
                            setCookiesArray.put(it)
                            setCookieList += it
                        }
                    } else {
                        val joined = values.joinToString(", ")
                        respHeaders.put(name.lowercase(), joined)
                        if (name != name.lowercase()) {
                            respHeaders.put(name, joined)
                        }
                    }
                }
                if (setCookieList.isNotEmpty()) {
                    // Expose Set-Cookie as a joined string in `headers` (matching Goja map[string]string
                    // so `.match()`/`.split()` work cleanly) AND as an array in `res.setCookies`
                    // plus parsed name->value map in `res.cookies`.
                    val joinedSetCookie = setCookieList.joinToString(", ")
                    respHeaders.put("Set-Cookie", joinedSetCookie)
                    respHeaders.put("set-cookie", joinedSetCookie)
                }
                responseJson.put("headers", respHeaders)
                responseJson.put("setCookies", setCookiesArray)
                val cookiesMap = cookieJar.snapshotMapForUrl(resp.request.url)
                responseJson.put("cookies", JSONObject(cookiesMap as Map<*, *>))
            }
            return responseJson.toString()
        } catch (t: Throwable) {
            JSONObject()
                .put("networkError", true)
                .put("error", t.message ?: t.javaClass.simpleName)
                .toString()
        }
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val JSON_STORAGE_PREFIX = "__sonora_json__:"
        private const val MORNYE_COMPAT_VERSION = "5.5.0"

        /**
         * Strips transport-level headers managed by OkHttp so caller-supplied `Accept-Encoding: gzip, deflate, br`
         * never disables OkHttp's transparent gzip decompression (which would otherwise hand raw binary
         * compressed HTML/JSON back to extensions like Spotify Web, Amazon Music, and Tidal Web).
         */
        internal fun shouldStripCallerHeader(headerName: String): Boolean {
            return headerName.equals("Accept-Encoding", ignoreCase = true) ||
                headerName.equals("Content-Length", ignoreCase = true) ||
                headerName.equals("Host", ignoreCase = true)
        }

        internal fun buildExactRequestBody(body: String, contentType: String) =
            body.toByteArray(Charsets.UTF_8).toRequestBody(contentType.toMediaTypeOrNull())

        internal fun computeHmacBytes(algoRaw: String, keyBytes: ByteArray, msgBytes: ByteArray): ByteArray {
            val javaAlgo = when {
                algoRaw.contains("512") -> "HmacSHA512"
                algoRaw.contains("1") && !algoRaw.contains("256") -> "HmacSHA1"
                else -> "HmacSHA256"
            }
            val mac = Mac.getInstance(javaAlgo)
            mac.init(SecretKeySpec(keyBytes, javaAlgo))
            return mac.doFinal(msgBytes)
        }

        internal fun decodeBytesArg(raw: String): ByteArray {
            val trimmed = raw.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val parsed = runCatching { JSONArray(trimmed) }.getOrNull()
                if (parsed != null) {
                    return ByteArray(parsed.length()) { idx -> (parsed.optInt(idx, 0) and 0xFF).toByte() }
                }
            }
            return raw.toByteArray(Charsets.UTF_8)
        }

        fun normalizeAllowedHostPattern(allowedRaw: String): String {
            var clean = allowedRaw.lowercase().trim()
            if (clean == "*" || clean == "*.*") return "*"
            if (clean.startsWith("https://")) clean = clean.removePrefix("https://")
            if (clean.startsWith("http://")) clean = clean.removePrefix("http://")
            val slashIdx = clean.indexOf('/')
            if (slashIdx >= 0) clean = clean.substring(0, slashIdx)
            val colonIdx = clean.indexOf(':')
            if (colonIdx >= 0) clean = clean.substring(0, colonIdx)
            return clean.removePrefix("*.").removePrefix(".")
        }

        fun isHostAllowed(host: String, allowedHosts: Set<String>): Boolean {
            val normalizedHost = host.lowercase().trim()
            if (normalizedHost.isBlank()) return false
            return allowedHosts.any { allowedRaw ->
                val clean = normalizeAllowedHostPattern(allowedRaw)
                clean == "*" || (clean.isNotBlank() && (normalizedHost == clean || normalizedHost.endsWith(".$clean")))
            }
        }

        /**
         * Wrapped in an IIFE so every host API is installed on `globalThis` without creating
         * any top-level `const`/`let` lexical bindings that could collide with extension scripts.
         */
        private val JS_BOOTSTRAP_IIFE = """
            (function() {
              const G = globalThis;

              G.APP_VERSION = "$MORNYE_COMPAT_VERSION";
              G.MORNYE_VERSION = "$MORNYE_COMPAT_VERSION";
              G.MORNYE_API_VERSION = "$MORNYE_COMPAT_VERSION";
              G.host = { version: "$MORNYE_COMPAT_VERSION", appVersion: "$MORNYE_COMPAT_VERSION", name: "Mornye" };
              G.mornye = { version: "$MORNYE_COMPAT_VERSION", appVersion: "$MORNYE_COMPAT_VERSION" };
              G.module = { exports: {} };
              G.exports = G.module.exports;
              G.__sonoraRegisteredExtension = null;

              G.registerExtension = function(extObj) {
                if (typeof extObj === "function") {
                  try {
                    G.__sonoraRegisteredExtension = extObj() || {};
                  } catch (_) {
                    G.__sonoraRegisteredExtension = extObj;
                  }
                } else {
                  G.__sonoraRegisteredExtension = extObj || {};
                }
                return G.__sonoraRegisteredExtension;
              };
              G.registerProvider = function(extObj) { return G.registerExtension(extObj); };
              G.registerPlugin = function(extObj) { return G.registerExtension(extObj); };

              G.atob = function(str) { return __sonora_atob(String(str)); };
              G.btoa = function(str) { return __sonora_btoa(String(str)); };

              const logObj = {
                info: (...a) => console.log(...a),
                warn: (...a) => console.warn(...a),
                error: (...a) => console.error(...a),
                debug: (...a) => console.debug(...a)
              };
              G.log = logObj;
              G.logger = logObj;

              function serializeBytesArg(val) {
                if (val == null) return "";
                if (typeof val === "string") return val;
                if (val instanceof Uint8Array || Array.isArray(val)) {
                  const out = [];
                  for (let i = 0; i < val.length; i++) out.push(Number(val[i]) & 0xFF);
                  return JSON.stringify(out);
                }
                if (ArrayBuffer.isView(val)) {
                  const view = new Uint8Array(val.buffer, val.byteOffset, val.byteLength);
                  const out = [];
                  for (let i = 0; i < view.length; i++) out.push(view[i]);
                  return JSON.stringify(out);
                }
                if (val instanceof ArrayBuffer) {
                  const view = new Uint8Array(val);
                  const out = [];
                  for (let i = 0; i < view.length; i++) out.push(view[i]);
                  return JSON.stringify(out);
                }
                return String(val);
              }

              G.sonora = {
                getSetting: (k) => __sonora_get_setting(String(k)),
                setSetting: (k, v) => __sonora_set_setting(String(k), v == null ? "" : String(v), "false"),
                md5: (s) => __sonora_md5(String(s)),
                sha1: (s) => __sonora_sha1(String(s)),
                sha256: (s) => __sonora_sha256(String(s)),
                hmacSha256: (k, m) => __sonora_hmac("sha256", String(k), String(m))
              };

              const utilsObj = {
                version: "$MORNYE_COMPAT_VERSION",
                appVersion: "$MORNYE_COMPAT_VERSION",
                getAppVersion: () => "$MORNYE_COMPAT_VERSION",
                md5: (s) => __sonora_md5(String(s)),
                sha1: (s) => __sonora_sha1(String(s)),
                sha256: (s) => __sonora_sha256(String(s)),
                sha512: (s) => __sonora_sha512(String(s)),
                hmac: (algo, k, m) => __sonora_hmac(String(algo), String(k), String(m)),
                // Mornye API spec: utils.hmacSHA256(message, secretKey) -> hex
                hmacSHA256: (message, secretKey) => __sonora_hmac("sha256", String(secretKey), String(message)),
                hmacSha256: (message, secretKey) => __sonora_hmac("sha256", String(secretKey), String(message)),
                hmacSHA256Base64: (message, secretKey) => __sonora_hmac_b64("sha256", String(secretKey), String(message)),
                hmacSha256Base64: (message, secretKey) => __sonora_hmac_b64("sha256", String(secretKey), String(message)),
                hmacSHA512: (message, secretKey) => __sonora_hmac("sha512", String(secretKey), String(message)),
                hmacSHA512Base64: (message, secretKey) => __sonora_hmac_b64("sha512", String(secretKey), String(message)),
                // Mornye API spec for TOTP: utils.hmacSHA1(keyBytes, messageBytes) -> Array<number>(20)
                hmacSHA1: (keyBytes, messageBytes) => JSON.parse(
                  __sonora_hmac_bytes("sha1", serializeBytesArg(keyBytes), serializeBytesArg(messageBytes))
                ),
                hmacSha1: (keyBytes, messageBytes) => {
                  if (typeof keyBytes === "string" && typeof messageBytes === "string") {
                    return __sonora_hmac("sha1", keyBytes, messageBytes);
                  }
                  return JSON.parse(
                    __sonora_hmac_bytes("sha1", serializeBytesArg(keyBytes), serializeBytesArg(messageBytes))
                  );
                },
                hmacSHA1Hex: (message, secretKey) => __sonora_hmac("sha1", String(secretKey), String(message)),
                base64Encode: (s) => {
                  if (s instanceof Uint8Array || Array.isArray(s) || ArrayBuffer.isView(s) || s instanceof ArrayBuffer) {
                    return __sonora_base64_encode_bytes(serializeBytesArg(s));
                  }
                  return __sonora_base64_encode_utf8(String(s));
                },
                encodeBase64: (s) => utilsObj.base64Encode(s),
                base64Decode: (s) => __sonora_base64_decode_utf8(String(s)),
                decodeBase64: (s) => __sonora_base64_decode_utf8(String(s)),
                btoa: (s) => __sonora_btoa(String(s)),
                atob: (s) => __sonora_atob(String(s)),
                urlEncode: (s) => __sonora_url_encode(String(s)),
                urlDecode: (s) => __sonora_url_decode(String(s)),
                parseJSON: (s) => JSON.parse(String(s)),
                stringifyJSON: (o) => JSON.stringify(o),
                sleep: (ms) => __sonora_sleep(String(ms || 0)),
                randomUUID: () => __sonora_uuid(),
                uuid: () => __sonora_uuid(),
                randomBytes: (len) => JSON.parse(__sonora_random_bytes(String(len || 16))),
                toHex: (bytes) => {
                  const arr = Array.from(bytes || []);
                  return arr.map((b) => (Number(b) & 0xFF).toString(16).padStart(2, "0")).join("");
                },
                fromHex: (hex) => {
                  const clean = String(hex || "").replace(/[^0-9a-fA-F]/g, "");
                  const out = [];
                  for (let i = 0; i + 1 < clean.length; i += 2) {
                    out.push(parseInt(clean.slice(i, i + 2), 16));
                  }
                  return out;
                },
                randomUserAgent: () => "$DEFAULT_USER_AGENT"
              };
              G.utils = utilsObj;

              if (typeof G.crypto === "undefined") {
                G.crypto = {
                  randomUUID: () => __sonora_uuid(),
                  getRandomValues: (typedArray) => {
                    const len = typedArray && typedArray.length ? typedArray.length : 0;
                    if (len > 0) {
                      const rand = JSON.parse(__sonora_random_bytes(String(len)));
                      for (let i = 0; i < len; i++) typedArray[i] = rand[i] & 0xFF;
                    }
                    return typedArray;
                  }
                };
              }

              const JSON_PREFIX = "$JSON_STORAGE_PREFIX";

              function unwrapStored(v, defVal) {
                if (v === "" || v == null) return defVal !== undefined ? defVal : null;
                if (typeof v === "string" && v.startsWith(JSON_PREFIX)) {
                  try { return JSON.parse(v.slice(JSON_PREFIX.length)); } catch (_) { return v; }
                }
                return v;
              }

              function wrapStored(v) {
                if (v === null || v === undefined) return "";
                if (typeof v === "string") return v;
                return JSON_PREFIX + JSON.stringify(v);
              }

              const settingsObj = {
                get: (k, defVal) => {
                  const v = __sonora_get_setting(String(k));
                  if (v === "") return defVal !== undefined ? defVal : "";
                  return unwrapStored(v, defVal);
                },
                set: (k, v) => __sonora_set_setting(String(k), wrapStored(v), "false"),
                getAll: () => JSON.parse(__sonora_get_all_settings() || "{}")
              };
              G.settings = settingsObj;
              G.config = settingsObj;

              const storageObj = {
                get: (k, defVal) => unwrapStored(__sonora_get_setting(String(k)), defVal),
                set: (k, v) => __sonora_set_setting(String(k), wrapStored(v), "false"),
                getJSON: (k, defVal) => {
                  const v = storageObj.get(k, null);
                  if (v == null) return defVal !== undefined ? defVal : null;
                  if (typeof v === "string") {
                    try { return JSON.parse(v); } catch (_) { return defVal !== undefined ? defVal : null; }
                  }
                  return v;
                },
                setJSON: (k, v) => __sonora_set_setting(String(k), JSON_PREFIX + JSON.stringify(v), "false"),
                remove: (k) => __sonora_set_setting(String(k), "", "false"),
                delete: (k) => __sonora_set_setting(String(k), "", "false"),
                has: (k) => __sonora_get_setting(String(k)) !== ""
              };
              G.storage = storageObj;

              const credentialsObj = {
                get: (k, defVal) => unwrapStored(__sonora_get_setting(String(k)), defVal),
                set: (k, v) => __sonora_set_setting(String(k), wrapStored(v), "true"),
                remove: (k) => __sonora_set_setting(String(k), "", "true"),
                delete: (k) => __sonora_set_setting(String(k), "", "true"),
                has: (k) => __sonora_get_setting(String(k)) !== ""
              };
              G.credentials = credentialsObj;

              const authObj = {
                isAuthenticated: () => credentialsObj.has("access_token") || credentialsObj.has("token"),
                getToken: () => credentialsObj.get("access_token", null) || credentialsObj.get("token", null),
                getAccessToken: () => authObj.getToken(),
                setToken: (t) => credentialsObj.set("access_token", t),
                clear: () => {
                  credentialsObj.remove("access_token");
                  credentialsObj.remove("refresh_token");
                  credentialsObj.remove("token");
                }
              };
              G.auth = authObj;

              G.file = {
                exists: () => false,
                read: () => "",
                write: () => false,
                remove: () => false
              };

              if (typeof G.URLSearchParams === "undefined") {
                G.URLSearchParams = function(init) {
                  this._pairs = [];
                  if (typeof init === "string") {
                    const s = init.startsWith("?") ? init.slice(1) : init;
                    if (s) {
                      s.split("&").forEach((part) => {
                        if (!part) return;
                        const idx = part.indexOf("=");
                        const k = idx >= 0 ? __sonora_url_decode(part.slice(0, idx)) : __sonora_url_decode(part);
                        const v = idx >= 0 ? __sonora_url_decode(part.slice(idx + 1)) : "";
                        this._pairs.push([k, v]);
                      });
                    }
                  } else if (init instanceof G.URLSearchParams) {
                    this._pairs = init._pairs.map((p) => [p[0], p[1]]);
                  } else if (Array.isArray(init)) {
                    init.forEach((p) => {
                      if (Array.isArray(p) && p.length >= 2) this._pairs.push([String(p[0]), String(p[1])]);
                    });
                  } else if (init && typeof init === "object") {
                    Object.keys(init).forEach((k) => {
                      if (init[k] !== undefined && init[k] !== null) {
                        this._pairs.push([String(k), String(init[k])]);
                      }
                    });
                  }
                };
                G.URLSearchParams.prototype.append = function(k, v) { this._pairs.push([String(k), String(v)]); };
                G.URLSearchParams.prototype.set = function(k, v) {
                  const key = String(k);
                  this._pairs = this._pairs.filter((p) => p[0] !== key);
                  this._pairs.push([key, String(v)]);
                };
                G.URLSearchParams.prototype.delete = function(k) {
                  const key = String(k);
                  this._pairs = this._pairs.filter((p) => p[0] !== key);
                };
                G.URLSearchParams.prototype.get = function(k) {
                  const hit = this._pairs.find((p) => p[0] === String(k));
                  return hit ? hit[1] : null;
                };
                G.URLSearchParams.prototype.getAll = function(k) {
                  return this._pairs.filter((p) => p[0] === String(k)).map((p) => p[1]);
                };
                G.URLSearchParams.prototype.has = function(k) { return this._pairs.some((p) => p[0] === String(k)); };
                G.URLSearchParams.prototype.forEach = function(cb, thisArg) {
                  this._pairs.forEach((p) => cb.call(thisArg, p[1], p[0], this));
                };
                G.URLSearchParams.prototype.keys = function() { return this._pairs.map((p) => p[0]); };
                G.URLSearchParams.prototype.values = function() { return this._pairs.map((p) => p[1]); };
                G.URLSearchParams.prototype.entries = function() { return this._pairs.slice(); };
                G.URLSearchParams.prototype.toString = function() {
                  return this._pairs.map((p) => __sonora_url_encode(p[0]) + "=" + __sonora_url_encode(p[1])).join("&");
                };
              }

              if (typeof G.URL === "undefined") {
                G.URL = function(input, base) {
                  let full = String(input || "");
                  if (base && !/^[a-zA-Z][a-zA-Z0-9+.-]*:\/\//.test(full)) {
                    const b = new G.URL(String(base));
                    if (full.startsWith("//")) {
                      full = b.protocol + full;
                    } else if (full.startsWith("/")) {
                      full = b.origin + full;
                    } else {
                      const dir = b.pathname.replace(/\/[^/]*$/, "/");
                      full = b.origin + dir + full;
                    }
                  }
                  const m = full.match(/^([a-zA-Z][a-zA-Z0-9+.-]*:)\/\/([^/?#]*)([^?#]*)(\?[^#]*)?(#.*)?$/);
                  if (!m) throw new TypeError("Invalid URL: " + full);
                  this.protocol = m[1].toLowerCase();
                  this.host = m[2];
                  const colonIdx = this.host.lastIndexOf(":");
                  if (colonIdx > 0 && !this.host.endsWith("]")) {
                    this.hostname = this.host.slice(0, colonIdx).toLowerCase();
                    this.port = this.host.slice(colonIdx + 1);
                  } else {
                    this.hostname = this.host.toLowerCase();
                    this.port = "";
                  }
                  this.origin = this.protocol + "//" + this.host;
                  this.pathname = m[3] || "/";
                  this.searchParams = new G.URLSearchParams(m[4] || "");
                  this.hash = m[5] || "";
                };
                Object.defineProperty(G.URL.prototype, "search", {
                  get: function() {
                    const s = this.searchParams.toString();
                    return s ? "?" + s : "";
                  },
                  set: function(v) {
                    this.searchParams = new G.URLSearchParams(String(v || ""));
                  }
                });
                Object.defineProperty(G.URL.prototype, "href", {
                  get: function() {
                    return this.origin + this.pathname + this.search + this.hash;
                  }
                });
                G.URL.prototype.toString = function() { return this.href; };
              }

              function appendQueryParams(url, params) {
                if (!params || typeof params !== "object") return url;
                const qs = (params instanceof G.URLSearchParams) ? params.toString() : new G.URLSearchParams(params).toString();
                if (!qs) return url;
                return url + (url.indexOf("?") >= 0 ? "&" : "?") + qs;
              }

              function looksLikeRequestOptions(obj) {
                if (!obj || typeof obj !== "object" || Array.isArray(obj)) return false;
                // A nested `headers`, `params`, or `query` object can NEVER be a flat HTTP header map
                if (obj.headers && typeof obj.headers === "object" && !Array.isArray(obj.headers)) return true;
                if (obj.params && typeof obj.params === "object" && !Array.isArray(obj.params)) return true;
                if (obj.query && typeof obj.query === "object" && !Array.isArray(obj.query)) return true;
                const keys = Object.keys(obj);
                if (keys.length === 0) return false;
                const optionKeys = {
                  headers: true, params: true, query: true, timeout: true,
                  followRedirects: true, redirect: true, method: true, body: true, form: true,
                  retries: true, maxRedirects: true, skipCookies: true
                };
                let hasOptionKey = false;
                for (const k of keys) {
                  if (!optionKeys[k]) return false;
                  hasOptionKey = true;
                }
                return hasOptionKey;
              }

              function extractOpts(headersOrOpts) {
                if (!headersOrOpts || typeof headersOrOpts !== "object") return { headers: {} };
                if (looksLikeRequestOptions(headersOrOpts)) {
                  return {
                    headers: (headersOrOpts.headers && typeof headersOrOpts.headers === "object") ? headersOrOpts.headers : {},
                    params: headersOrOpts.params || headersOrOpts.query || null,
                    timeout: headersOrOpts.timeout,
                    followRedirects: headersOrOpts.followRedirects !== undefined
                      ? Boolean(headersOrOpts.followRedirects)
                      : (headersOrOpts.redirect !== "manual")
                  };
                }
                return { headers: headersOrOpts };
              }

              function serializeBody(body, headers) {
                if (body === null || body === undefined) return null;
                if (typeof body === "string") return body;
                if (body instanceof G.URLSearchParams) return body.toString();
                let ct = "";
                if (headers && typeof headers === "object") {
                  for (const k of Object.keys(headers)) {
                    if (k.toLowerCase() === "content-type") {
                      ct = String(headers[k] || "").toLowerCase();
                      break;
                    }
                  }
                }
                if (ct.indexOf("application/x-www-form-urlencoded") >= 0 && typeof body === "object") {
                  return new G.URLSearchParams(body).toString();
                }
                return JSON.stringify(body);
              }

              function enhanceHeaders(rawHeaders) {
                const h = rawHeaders || {};
                try {
                  Object.defineProperty(h, "get", {
                    enumerable: false,
                    value: function(name) {
                      const key = String(name || "").toLowerCase();
                      const v = h[key] !== undefined ? h[key] : h[name];
                      if (Array.isArray(v)) return v.join(", ");
                      return v !== undefined ? String(v) : null;
                    }
                  });
                } catch (_) {}
                return h;
              }

              const httpObj = {
                request: (urlOrOpts, maybeOpts) => {
                  let targetUrl;
                  let o;
                  if (typeof urlOrOpts === "string") {
                    targetUrl = urlOrOpts;
                    o = maybeOpts || {};
                  } else {
                    o = urlOrOpts || {};
                    targetUrl = String(o.url || "");
                  }
                  const headers = (o.headers && typeof o.headers === "object") ? o.headers : {};
                  const finalUrl = appendQueryParams(targetUrl, o.params || o.query);
                  const timeoutRaw = Number(o.timeout || 0);
                  const timeoutMs = timeoutRaw > 0 ? (timeoutRaw < 100 ? timeoutRaw * 1000 : timeoutRaw) : 0;
                  const reqObj = {
                    url: finalUrl,
                    method: (o.method || "GET").toUpperCase(),
                    headers: headers,
                    body: serializeBody(o.body !== undefined ? o.body : o.form, headers),
                    followRedirects: o.followRedirects !== undefined ? Boolean(o.followRedirects) : (o.redirect !== "manual"),
                    timeoutMs: timeoutMs
                  };
                  const res = JSON.parse(__sonora_http_request(JSON.stringify(reqObj)));
                  if (res && (res.securityError || res.networkError || (res.error && res.status == null))) {
                    throw new Error(String(res.error));
                  }
                  const bodyText = res.body || "";
                  const headersObj = enhanceHeaders(res.headers || {});
                  return {
                    status: res.status,
                    statusCode: res.status,
                    code: res.status,
                    ok: Boolean(res.ok),
                    url: res.url || finalUrl,
                    finalUrl: res.finalUrl || finalUrl,
                    redirect: res.finalUrl || finalUrl,
                    headers: headersObj,
                    cookies: res.cookies || {},
                    setCookies: res.setCookies || [],
                    body: bodyText,
                    data: bodyText,
                    text: async () => bodyText,
                    json: async () => JSON.parse(bodyText || "{}")
                  };
                },
                get: (url, headersOrOpts) => {
                  const ex = extractOpts(headersOrOpts);
                  return httpObj.request(url, {
                    method: "GET",
                    headers: ex.headers,
                    params: ex.params,
                    timeout: ex.timeout,
                    followRedirects: ex.followRedirects
                  });
                },
                post: (url, bodyOrOpts, headersOrOpts) => {
                  // Support both 3-arg `http.post(url, body, headers)` AND 2-arg `http.post(url, { body, headers })`
                  if (headersOrOpts === undefined && looksLikeRequestOptions(bodyOrOpts) &&
                      ("body" in bodyOrOpts || "headers" in bodyOrOpts || "form" in bodyOrOpts)) {
                    return httpObj.request(url, Object.assign({}, bodyOrOpts, { method: "POST" }));
                  }
                  const ex = extractOpts(headersOrOpts);
                  return httpObj.request(url, {
                    method: "POST",
                    body: bodyOrOpts,
                    headers: ex.headers,
                    params: ex.params,
                    timeout: ex.timeout,
                    followRedirects: ex.followRedirects
                  });
                },
                put: (url, bodyOrOpts, headersOrOpts) => {
                  if (headersOrOpts === undefined && looksLikeRequestOptions(bodyOrOpts) &&
                      ("body" in bodyOrOpts || "headers" in bodyOrOpts || "form" in bodyOrOpts)) {
                    return httpObj.request(url, Object.assign({}, bodyOrOpts, { method: "PUT" }));
                  }
                  const ex = extractOpts(headersOrOpts);
                  return httpObj.request(url, {
                    method: "PUT",
                    body: bodyOrOpts,
                    headers: ex.headers,
                    params: ex.params,
                    timeout: ex.timeout,
                    followRedirects: ex.followRedirects
                  });
                },
                patch: (url, bodyOrOpts, headersOrOpts) => {
                  if (headersOrOpts === undefined && looksLikeRequestOptions(bodyOrOpts) &&
                      ("body" in bodyOrOpts || "headers" in bodyOrOpts || "form" in bodyOrOpts)) {
                    return httpObj.request(url, Object.assign({}, bodyOrOpts, { method: "PATCH" }));
                  }
                  const ex = extractOpts(headersOrOpts);
                  return httpObj.request(url, {
                    method: "PATCH",
                    body: bodyOrOpts,
                    headers: ex.headers,
                    params: ex.params,
                    timeout: ex.timeout,
                    followRedirects: ex.followRedirects
                  });
                },
                delete: (url, headersOrOpts) => {
                  const ex = extractOpts(headersOrOpts);
                  return httpObj.request(url, {
                    method: "DELETE",
                    headers: ex.headers,
                    params: ex.params,
                    timeout: ex.timeout,
                    followRedirects: ex.followRedirects
                  });
                },
                clearCookies: () => {
                  __sonora_clear_cookies();
                },
                getCookies: (url) => JSON.parse(__sonora_get_cookies(url ? String(url) : "") || "{}")
              };
              G.http = httpObj;

              G.fetch = async function(url, opts) {
                const o = opts || {};
                return httpObj.request(String(url), {
                  method: (o.method || "GET").toUpperCase(),
                  headers: o.headers || {},
                  body: o.body,
                  redirect: o.redirect,
                  timeout: o.timeout
                });
              };

              if (typeof G.TextEncoder === "undefined") {
                G.TextEncoder = function() {};
                G.TextEncoder.prototype.encode = function(str) {
                  const utf8 = unescape(encodeURIComponent(String(str)));
                  const arr = new Uint8Array(utf8.length);
                  for (let i = 0; i < utf8.length; i++) arr[i] = utf8.charCodeAt(i);
                  return arr;
                };
              }
              if (typeof G.TextDecoder === "undefined") {
                G.TextDecoder = function() {};
                G.TextDecoder.prototype.decode = function(buf) {
                  const arr = buf instanceof Uint8Array ? buf : new Uint8Array(buf || []);
                  let out = "";
                  for (let i = 0; i < arr.length; i++) out += String.fromCharCode(arr[i]);
                  try { return decodeURIComponent(escape(out)); } catch (_) { return out; }
                };
              }
              if (typeof G.setTimeout === "undefined") {
                G.setTimeout = function(fn, ms) {
                  try { if (typeof fn === "function") fn(); } catch (_) {}
                  return 1;
                };
                G.clearTimeout = function() {};
              }

              function collectScopes() {
                const raw = [
                  G.__sonoraRegisteredExtension,
                  G.module && G.module.exports ? G.module.exports : null,
                  G.module && G.module.exports && G.module.exports.default ? G.module.exports.default : null,
                  G.exports,
                  G.extension,
                  G.plugin,
                  G.provider,
                  G
                ];
                const out = [];
                for (const item of raw) {
                  if (!item) continue;
                  if (typeof item === "function" && item.prototype) {
                    out.push(item);
                    try {
                      const inst = new item();
                      if (inst && typeof inst === "object") out.push(inst);
                    } catch (_) {}
                  } else {
                    out.push(item);
                  }
                }
                return out;
              }

              function callTargetHook(candidates, args) {
                const scopes = collectScopes();
                for (const name of candidates) {
                  for (const target of scopes) {
                    const fn = target && target[name];
                    if (typeof fn === "function") {
                      return { found: true, value: fn.apply(target, args) };
                    }
                  }
                }
                return { found: false, value: null };
              }

              function formatError(err) {
                if (!err) return "Unknown extension error";
                if (typeof err === "string") return err;
                if (err.message) return String(err.message);
                if (err.stack) return String(err.stack);
                return String(err);
              }

              function finalizeValue(val) {
                if (val && typeof val.then === "function") {
                  val.then(
                    (resolved) => __sonora_resolve(resolved === undefined ? "null" : JSON.stringify(resolved)),
                    (err) => __sonora_reject(formatError(err))
                  );
                  return "__SONORA_ASYNC_PENDING__";
                }
                const syncJson = (val === undefined) ? "null" : JSON.stringify(val);
                __sonora_resolve(syncJson);
                return syncJson;
              }

              let __sonoraInitialized = false;

              G.__sonoraDispatch = function(candidates, rawArgsJson) {
                try {
                  const args = JSON.parse(rawArgsJson || "[]");
                  let initOut = null;
                  if (!__sonoraInitialized) {
                    const scopes = collectScopes();
                    for (const target of scopes) {
                      if (target && target !== G && typeof target.initialize === "function") {
                        const cfg = JSON.parse(__sonora_get_all_settings() || "{}");
                        initOut = target.initialize(cfg);
                        break;
                      }
                    }
                    __sonoraInitialized = true;
                  }
                  if (initOut && typeof initOut.then === "function") {
                    initOut.then(
                      () => {
                        try {
                          const res = callTargetHook(candidates, args);
                          if (!res.found) {
                            __sonora_resolve("__SONORA_HOOK_MISSING__");
                            return;
                          }
                          const v = res.value;
                          if (v && typeof v.then === "function") {
                            v.then(
                              (resolved) => __sonora_resolve(resolved === undefined ? "null" : JSON.stringify(resolved)),
                              (err) => __sonora_reject(formatError(err))
                            );
                          } else {
                            __sonora_resolve(v === undefined ? "null" : JSON.stringify(v));
                          }
                        } catch (e) {
                          __sonora_reject(formatError(e));
                        }
                      },
                      (err) => {
                        __sonoraInitialized = false;
                        __sonora_reject(formatError(err));
                      }
                    );
                    return "__SONORA_ASYNC_PENDING__";
                  }
                  const res = callTargetHook(candidates, args);
                  if (!res.found) {
                    __sonora_resolve("__SONORA_HOOK_MISSING__");
                    return "__SONORA_HOOK_MISSING__";
                  }
                  return finalizeValue(res.value);
                } catch (e) {
                  __sonora_reject(formatError(e));
                  return "__SONORA_REJECTED__";
                }
              };
            })();
        """.trimIndent()

        private const val IDLE_EVICTION_MS = 90_000L
    }
}
