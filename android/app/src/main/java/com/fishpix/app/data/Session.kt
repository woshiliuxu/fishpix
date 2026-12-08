package com.fishpix.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val PREFS_NAME = "fishpix_auth"
private const val KEY_TOKEN = "encrypted_token"
private const val KEY_API_KEY = "encrypted_api_key"
private const val KEY_EXPIRES_AT = "expires_at"
private const val KEY_USER_NAME = "user_name"
private const val KEY_COOKIES = "session_cookies"
private const val KEY_ALIAS = "fishpix_token_key"
private const val IV_SIZE = 12
private const val PREFS_SETTINGS_NAME = "fishpix_settings"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_RENDER_QUALITY = "render_quality"

class TokenStore(private val context: Context) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * 登录成功后保存访问令牌。[expiresInSeconds] 只是短期令牌的有效秒数，仅作记录，
     * 绝不能据此在本地主动作废登录态——是否有效由服务端和 /auth/refresh 决定，
     * 否则用户「聊一会再打开」就会被自己的过期判断踢回登录页。
     */
    fun save(token: String, expiresInSeconds: Long, userName: String) {
        val encrypted = encrypt(token) ?: run { clear(); return }
        prefs.edit()
            .putString(KEY_TOKEN, encrypted)
            .putLong(KEY_EXPIRES_AT, expiresAt(expiresInSeconds))
            .putString(KEY_USER_NAME, userName)
            .commit()
    }

    /** 1.x 私聊 / 上传仍认这个 Key；和 V3 Bearer 分开存。 */
    fun saveApiKey(apiKey: String) {
        if (apiKey.isBlank()) return
        val encrypted = encrypt(apiKey) ?: return
        prefs.edit().putString(KEY_API_KEY, encrypted).commit()
    }

    fun readApiKey(): String? {
        val stored = prefs.getString(KEY_API_KEY, null) ?: return null
        return try {
            val combined = Base64.decode(stored, Base64.DEFAULT)
            if (combined.size <= IV_SIZE) null else {
                val iv = combined.copyOfRange(0, IV_SIZE)
                val cipherText = combined.copyOfRange(IV_SIZE, combined.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherText), Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 续期：只换 token，保留用户名与已持久化的会话 Cookie。 */
    fun updateToken(token: String, expiresInSeconds: Long) {
        val encrypted = encrypt(token) ?: run { clear(); return }
        prefs.edit()
            .putString(KEY_TOKEN, encrypted)
            .putLong(KEY_EXPIRES_AT, expiresAt(expiresInSeconds))
            .commit()
    }

    /** 冷启动读取：只要密文在且能解密就返回，不按 expiresAt 主动作废。 */
    fun read(): String? {
        val stored = prefs.getString(KEY_TOKEN, null) ?: return null
        return try {
            val combined = Base64.decode(stored, Base64.DEFAULT)
            if (combined.size <= IV_SIZE) {
                clear()
                null
            } else {
                val iv = combined.copyOfRange(0, IV_SIZE)
                val cipherText = combined.copyOfRange(IV_SIZE, combined.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherText), Charsets.UTF_8)
            }
        } catch (_: Exception) {
            clear()
            null
        }
    }

    fun readUserName(): String = prefs.getString(KEY_USER_NAME, null).orEmpty()

    /**
     * 会话 Cookie 落盘。/auth/refresh 依赖浏览器自动携带的登录 Cookie，
     * 只存内存的话冷启动必丢，登录态无法跨进程保持。
     */
    fun loadCookies(): Map<String, String> {
        val raw = prefs.getString(KEY_COOKIES, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            obj.keys().forEachRemaining { result[it] = obj.optString(it) }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveCookies(cookies: Map<String, String>) {
        val obj = JSONObject()
        cookies.forEach { (name, value) -> obj.put(name, value) }
        prefs.edit().putString(KEY_COOKIES, obj.toString()).commit()
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_API_KEY)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_USER_NAME)
            .remove(KEY_COOKIES)
            .commit()
    }

    private fun expiresAt(expiresInSeconds: Long): Long =
        if (expiresInSeconds > 0) System.currentTimeMillis() + expiresInSeconds * 1000L else 0L

    private fun encrypt(token: String): String? = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val combined = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(combined, Base64.DEFAULT)
    } catch (_: Exception) {
        null
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        }
        val entry = keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry
        return entry.secretKey
    }
}

class SessionManager(context: Context) {
    private val tokenStore = TokenStore(context.applicationContext)
    private val _token = MutableStateFlow(tokenStore.read())
    private val _userName = MutableStateFlow(tokenStore.readUserName())
    private val _apiKey = MutableStateFlow(tokenStore.readApiKey())

    val token: StateFlow<String?> = _token.asStateFlow()
    val userName: StateFlow<String> = _userName.asStateFlow()
    val apiKey: StateFlow<String?> = _apiKey.asStateFlow()

    fun tokenOrNull(): String? = _token.value
    fun apiKeyOrNull(): String? = _apiKey.value

    fun save(token: String, expiresInSeconds: Long, userName: String) {
        tokenStore.save(token, expiresInSeconds, userName)
        _token.value = token
        _userName.value = userName
    }

    fun saveApiKey(apiKey: String) {
        tokenStore.saveApiKey(apiKey)
        _apiKey.value = apiKey
    }

    /** 由 OkHttp Authenticator 在 401 续期成功后回调，不触碰用户名与 Cookie。 */
    fun updateToken(token: String, expiresInSeconds: Long) {
        tokenStore.updateToken(token, expiresInSeconds)
        _token.value = token
    }

    fun loadCookies(): Map<String, String> = tokenStore.loadCookies()
    fun saveCookies(cookies: Map<String, String>) = tokenStore.saveCookies(cookies)

    fun clear() {
        tokenStore.clear()
        _token.value = null
        _userName.value = ""
        _apiKey.value = null
    }
}

/** 外观偏好：跟随系统 / 强制浅色 / 强制深色。本机设置，不写账号。 */
enum class ThemeMode(val key: String, val label: String) {
    System("system", "跟随系统"),
    Light("light", "浅色"),
    Dark("dark", "深色");

    companion object {
        fun from(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: System
    }
}

/**
 * 渲染质量档位。
 *
 * 液态玻璃最贵的两件事是采样背景和折射，都由 GlassAppearance.reduceTransparency 控制：
 * 流畅档直接跳过这两项，只保留不透明表面，弱机也能跑满帧；
 * 标准档是库默认；精致档把扩散加大，磨砂更厚、层次更明显。
 *
 * 动态头像同理：流畅档只解第一帧，其余档正常播放（播放时用独立 View 承载，
 * 每帧只重绘头像那一小块，不会整窗刷新）。
 */
enum class RenderQuality(val key: String, val label: String, val hint: String) {
    Smooth("smooth", "流畅", "画面更轻快，老手机也不卡；头像动图照常播放"),
    Standard("standard", "标准", "默认效果，玻璃质感和动画都完整"),
    Rich("rich", "精致", "玻璃更厚、层次更好看，但更费电");

    companion object {
        fun from(key: String?): RenderQuality = entries.firstOrNull { it.key == key } ?: Standard
    }
}

class SettingsStore(context: Context) {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_SETTINGS_NAME, Context.MODE_PRIVATE)
    }

    fun themeMode(): ThemeMode = ThemeMode.from(prefs.getString(KEY_THEME_MODE, null))

    /** 同步落盘：主题设置很小，commit 也不会卡住启动，且退出重进一定还在。 */
    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).commit()
    }

    fun renderQuality(): RenderQuality =
        RenderQuality.from(prefs.getString(KEY_RENDER_QUALITY, null))

    fun setRenderQuality(quality: RenderQuality) {
        prefs.edit().putString(KEY_RENDER_QUALITY, quality.key).commit()
    }

    // ── 发帖草稿（P0-6）：本地落盘，冷启动可恢复 ──

    /** (title, content, tags)；没有草稿返回 null。 */
    fun loadComposerDraft(): Triple<String, String, String>? {
        val title = prefs.getString(KEY_DRAFT_TITLE, null) ?: return null
        val content = prefs.getString(KEY_DRAFT_CONTENT, null).orEmpty()
        if (title.isBlank() && content.isBlank()) return null
        return Triple(title, content, prefs.getString(KEY_DRAFT_TAGS, null).orEmpty())
    }

    /** 输入变化即写，异步 apply 就够（丢一次输入可接受，别卡 UI）。 */
    fun saveComposerDraft(title: String, content: String, tags: String) {
        prefs.edit()
            .putString(KEY_DRAFT_TITLE, title)
            .putString(KEY_DRAFT_CONTENT, content)
            .putString(KEY_DRAFT_TAGS, tags)
            .apply()
    }

    // ── 聊天小尾巴（P1）：关闭 / 自定义文本，发送时拼 `\n\n> 内容` ──

    /** (enabled, text)；text 为空时等于关闭。 */
    fun loadChatTail(): Pair<Boolean, String> {
        val enabled = prefs.getBoolean(KEY_TAIL_ENABLED, false)
        val text = prefs.getString(KEY_TAIL_TEXT, null).orEmpty()
        return enabled to text
    }

    fun saveChatTail(enabled: Boolean, text: String) {
        prefs.edit()
            .putBoolean(KEY_TAIL_ENABLED, enabled)
            .putString(KEY_TAIL_TEXT, text.trim())
            .commit()
    }

    fun clearComposerDraft() {
        prefs.edit()
            .remove(KEY_DRAFT_TITLE)
            .remove(KEY_DRAFT_CONTENT)
            .remove(KEY_DRAFT_TAGS)
            .apply()
    }

    private companion object {
        const val KEY_DRAFT_TITLE = "composer_draft_title"
        const val KEY_DRAFT_CONTENT = "composer_draft_content"
        const val KEY_DRAFT_TAGS = "composer_draft_tags"
        const val KEY_TAIL_ENABLED = "chat_tail_enabled"
        const val KEY_TAIL_TEXT = "chat_tail_text"
    }
}
