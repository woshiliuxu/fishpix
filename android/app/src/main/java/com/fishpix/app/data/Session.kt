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
/** 已保存账号列表（JSON 数组，字段内 token/apiKey 仍是 AES/GCM 密文）。 */
private const val KEY_ACCOUNTS = "saved_accounts"
private const val KEY_ALIAS = "fishpix_token_key"
private const val IV_SIZE = 12
private const val PREFS_SETTINGS_NAME = "fishpix_settings"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_RENDER_QUALITY = "render_quality"

/** 多账号切换用的本机快照；不含密码，只有会话材料。 */
data class SavedAccount(
    val userName: String,
    val token: String,
    val apiKey: String?,
    val cookies: Map<String, String>,
    val expiresAt: Long = 0L,
    val avatarUrl: String = "",
)

/** UI 列表行：不带敏感字段。 */
data class AccountBrief(
    val userName: String,
    val isActive: Boolean,
    val avatarUrl: String = "",
)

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

    /** 只清当前活动会话，保留 [KEY_ACCOUNTS] 里的其它账号。 */
    fun clearActive() = clear()

    fun readExpiresAt(): Long = prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun loadAccounts(): List<SavedAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("userName").trim()
                    if (name.isEmpty()) continue
                    val tokenEnc = obj.optString("token").orEmpty()
                    val token = decrypt(tokenEnc) ?: continue
                    val apiKeyEnc = obj.optString("apiKey").orEmpty()
                    val apiKey = if (apiKeyEnc.isBlank()) null else decrypt(apiKeyEnc)
                    val cookies = parseCookies(obj.optString("cookies"))
                    add(
                        SavedAccount(
                            userName = name,
                            token = token,
                            apiKey = apiKey,
                            cookies = cookies,
                            expiresAt = obj.optLong("expiresAt", 0L),
                            avatarUrl = obj.optString("avatarUrl").orEmpty(),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsertAccount(account: SavedAccount) {
        if (account.userName.isBlank() || account.token.isBlank()) return
        val tokenEnc = encrypt(account.token) ?: return
        val apiKeyEnc = account.apiKey?.takeIf { it.isNotBlank() }?.let { encrypt(it) }.orEmpty()
        val existing = loadAccounts().filterNot {
            it.userName.equals(account.userName, ignoreCase = true)
        }.toMutableList()
        existing.add(
            0,
            account.copy(
                userName = account.userName.trim(),
                apiKey = account.apiKey?.takeIf { it.isNotBlank() },
            ),
        )
        // 重新序列化：列表里存密文，不能直接用明文 SavedAccount。
        val arr = org.json.JSONArray()
        existing.forEach { item ->
            val encToken = if (item.userName.equals(account.userName, ignoreCase = true)) {
                tokenEnc
            } else {
                encrypt(item.token) ?: return@forEach
            }
            val encKey = if (item.userName.equals(account.userName, ignoreCase = true)) {
                apiKeyEnc
            } else {
                item.apiKey?.let { encrypt(it) }.orEmpty()
            }
            val avatar = if (item.userName.equals(account.userName, ignoreCase = true)) {
                account.avatarUrl
            } else {
                item.avatarUrl
            }
            arr.put(
                JSONObject()
                    .put("userName", item.userName)
                    .put("token", encToken)
                    .put("apiKey", encKey)
                    .put("cookies", cookiesToJson(item.cookies))
                    .put(
                        "expiresAt",
                        if (item.userName.equals(account.userName, ignoreCase = true)) {
                            account.expiresAt
                        } else {
                            item.expiresAt
                        },
                    )
                    .put("avatarUrl", avatar),
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).commit()
    }

    fun removeAccount(userName: String) {
        if (userName.isBlank()) return
        val kept = loadAccounts().filterNot { it.userName.equals(userName, ignoreCase = true) }
        if (kept.isEmpty()) {
            prefs.edit().remove(KEY_ACCOUNTS).commit()
            return
        }
        val arr = org.json.JSONArray()
        kept.forEach { item ->
            val encToken = encrypt(item.token) ?: return@forEach
            arr.put(
                JSONObject()
                    .put("userName", item.userName)
                    .put("token", encToken)
                    .put("apiKey", item.apiKey?.let { encrypt(it) }.orEmpty())
                    .put("cookies", cookiesToJson(item.cookies))
                    .put("expiresAt", item.expiresAt)
                    .put("avatarUrl", item.avatarUrl),
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).commit()
    }

    fun findAccount(userName: String): SavedAccount? =
        loadAccounts().firstOrNull { it.userName.equals(userName, ignoreCase = true) }

    private fun cookiesToJson(cookies: Map<String, String>): String {
        val obj = JSONObject()
        cookies.forEach { (name, value) -> obj.put(name, value) }
        return obj.toString()
    }

    private fun parseCookies(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            obj.keys().forEachRemaining { result[it] = obj.optString(it) }
            result
        } catch (_: Exception) {
            emptyMap()
        }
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

    private fun decrypt(stored: String): String? {
        if (stored.isBlank()) return null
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
    private val _accounts = MutableStateFlow<List<AccountBrief>>(emptyList())

    val token: StateFlow<String?> = _token.asStateFlow()
    val userName: StateFlow<String> = _userName.asStateFlow()
    val apiKey: StateFlow<String?> = _apiKey.asStateFlow()
    val accounts: StateFlow<List<AccountBrief>> = _accounts.asStateFlow()

    init {
        // 旧版只有单会话：升级后把当前登录写进账号库，设置页立刻能看到。
        syncActiveToVault()
        publishAccounts()
    }

    fun tokenOrNull(): String? = _token.value
    fun apiKeyOrNull(): String? = _apiKey.value
    fun accountsSnapshot(): List<AccountBrief> = _accounts.value

    fun save(token: String, expiresInSeconds: Long, userName: String) {
        tokenStore.save(token, expiresInSeconds, userName)
        _token.value = token
        _userName.value = userName
        syncActiveToVault()
        publishAccounts()
    }

    fun saveApiKey(apiKey: String) {
        tokenStore.saveApiKey(apiKey)
        _apiKey.value = apiKey
        syncActiveToVault()
    }

    /** 由 OkHttp Authenticator 在 401 续期成功后回调，不触碰用户名与 Cookie。 */
    fun updateToken(token: String, expiresInSeconds: Long) {
        tokenStore.updateToken(token, expiresInSeconds)
        _token.value = token
        syncActiveToVault()
    }

    fun loadCookies(): Map<String, String> = tokenStore.loadCookies()

    fun saveCookies(cookies: Map<String, String>) {
        tokenStore.saveCookies(cookies)
        syncActiveToVault()
    }

    /** 退出并删除当前账号；其它已保存账号仍留在本机。 */
    fun clear() {
        val name = _userName.value
        if (name.isNotBlank()) tokenStore.removeAccount(name)
        tokenStore.clearActive()
        _token.value = null
        _userName.value = ""
        _apiKey.value = null
        publishAccounts()
    }

    /**
     * 「添加账号」：当前会话先落进账号库，再清活动态去登录页。
     * 不删 vault，回来还能切回。
     */
    fun clearActiveKeepingAccounts() {
        syncActiveToVault()
        tokenStore.clearActive()
        _token.value = null
        _userName.value = ""
        _apiKey.value = null
        publishAccounts()
    }

    /** 会话过期：删掉失效账号，活动态清空。 */
    fun clearExpiredCurrent() = clear()

    fun findSaved(userName: String): SavedAccount? = tokenStore.findAccount(userName)

    /** 把当前活动会话写入账号库（切换 / 添加账号前调用）。 */
    fun persistActive() = syncActiveToVault().also { publishAccounts() }

    fun activate(account: SavedAccount) {
        tokenStore.save(account.token, 0L, account.userName)
        // save() 会把 expiresAt 写成「现在」，这里用快照里的值盖回去（仅作记录）。
        if (account.expiresAt > 0L) {
            tokenStore.updateToken(account.token, ((account.expiresAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
        }
        account.apiKey?.let { tokenStore.saveApiKey(it) }
        tokenStore.saveCookies(account.cookies)
        tokenStore.upsertAccount(account)
        _token.value = account.token
        _userName.value = account.userName
        _apiKey.value = account.apiKey
        publishAccounts()
    }

    fun removeSaved(userName: String) {
        tokenStore.removeAccount(userName)
        if (_userName.value.equals(userName, ignoreCase = true)) {
            tokenStore.clearActive()
            _token.value = null
            _userName.value = ""
            _apiKey.value = null
        }
        publishAccounts()
    }

    /** 资料拉取后补上头像，账号列表就不用只显示用户名。 */
    fun updateActiveAvatar(avatarUrl: String) {
        val name = _userName.value.trim()
        if (name.isEmpty() || avatarUrl.isBlank()) return
        val current = tokenStore.findAccount(name)
        val token = _token.value ?: current?.token ?: return
        tokenStore.upsertAccount(
            SavedAccount(
                userName = name,
                token = token,
                apiKey = _apiKey.value ?: current?.apiKey,
                cookies = tokenStore.loadCookies().ifEmpty { current?.cookies.orEmpty() },
                expiresAt = tokenStore.readExpiresAt().takeIf { it > 0L } ?: current?.expiresAt ?: 0L,
                avatarUrl = avatarUrl,
            ),
        )
        publishAccounts()
    }

    private fun syncActiveToVault() {
        val token = _token.value ?: return
        val name = _userName.value.trim()
        if (name.isEmpty()) return
        val existingAvatar = tokenStore.findAccount(name)?.avatarUrl.orEmpty()
        tokenStore.upsertAccount(
            SavedAccount(
                userName = name,
                token = token,
                apiKey = _apiKey.value,
                cookies = tokenStore.loadCookies(),
                expiresAt = tokenStore.readExpiresAt(),
                avatarUrl = existingAvatar,
            ),
        )
    }

    private fun publishAccounts() {
        val active = _userName.value
        _accounts.value = tokenStore.loadAccounts().map {
            AccountBrief(
                userName = it.userName,
                isActive = active.isNotBlank() && it.userName.equals(active, ignoreCase = true),
                avatarUrl = it.avatarUrl,
            )
        }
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

    /**
     * 聊天输入口令候选（如「鸽 行行好吧」）。
     * 未写过时返回内置默认；用户删光后会记下空列表，不再塞回默认。
     */
    fun loadChatPhrases(): List<String> {
        if (!prefs.contains(KEY_CHAT_PHRASES)) return DefaultChatPhrases
        val raw = prefs.getString(KEY_CHAT_PHRASES, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveChatPhrases(phrases: List<String>) {
        val arr = org.json.JSONArray()
        phrases.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { arr.put(it) }
        prefs.edit().putString(KEY_CHAT_PHRASES, arr.toString()).commit()
    }

    fun clearComposerDraft() {
        prefs.edit()
            .remove(KEY_DRAFT_TITLE)
            .remove(KEY_DRAFT_CONTENT)
            .remove(KEY_DRAFT_TAGS)
            .apply()
    }

    /** 发帖是否加水印；默认开，对齐 UniApp。 */
    fun loadComposerWatermarkEnabled(): Boolean =
        prefs.getBoolean(KEY_COMPOSER_WATERMARK, true)

    fun saveComposerWatermarkEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COMPOSER_WATERMARK, enabled).apply()
    }

    private companion object {
        const val KEY_DRAFT_TITLE = "composer_draft_title"
        const val KEY_DRAFT_CONTENT = "composer_draft_content"
        const val KEY_DRAFT_TAGS = "composer_draft_tags"
        const val KEY_TAIL_ENABLED = "chat_tail_enabled"
        const val KEY_TAIL_TEXT = "chat_tail_text"
        const val KEY_CHAT_PHRASES = "chat_phrase_suggestions"
        const val KEY_COMPOSER_WATERMARK = "composer_watermark_enabled"
        val DefaultChatPhrases = listOf("鸽 行行好吧")
    }
}
