package com.karl.kkmusic.domain.parser

import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * OpenSubsonic / Navidrome 标准安全令牌认证工具（Subsonic API 1.16.1）。
 * 使用随机 salt + MD5(password + salt)，绝不明文传输密码。
 */
object SubsonicAuthHelper {

    private const val SALT_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    fun generateSalt(length: Int = 10): String {
        return buildString(length) {
            repeat(length) {
                append(SALT_CHARS[random.nextInt(SALT_CHARS.length)])
            }
        }
    }

    fun md5Hex(input: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun buildEndpointUrl(
        baseUrl: String,
        endpoint: String,
        username: String,
        password: String,
        extraParams: Map<String, String> = emptyMap(),
        saltOverride: String? = null
    ): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanEp = endpoint.trimStart('/')
        val salt = saltOverride ?: generateSalt()
        val token = md5Hex(password + salt)

        val params = LinkedHashMap<String, String>()
        params["u"] = username
        params["t"] = token
        params["s"] = salt
        params["v"] = "1.16.1"
        params["c"] = "KKMusic"
        params["f"] = "json"
        params.putAll(extraParams)

        val query = params.entries.joinToString("&") { (k, v) ->
            "${encode(k)}=${encode(v)}"
        }
        return "$cleanBase/rest/$cleanEp?$query"
    }

    private fun encode(v: String): String = URLEncoder.encode(v, "UTF-8")
}
