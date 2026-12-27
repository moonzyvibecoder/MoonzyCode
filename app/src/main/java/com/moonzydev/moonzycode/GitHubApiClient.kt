package com.moonzydev.moonzycode

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GitHubApiClient(private val clientId: String) {
    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val interval: Int,
        val expiresIn: Int
    )

    data class RepoFile(val content: String, val sha: String)

    fun requestDeviceCode(): DeviceCode {
        val body = form(mapOf("client_id" to clientId, "scope" to "repo"))
        val json = requestJson(
            "https://github.com/login/device/code",
            "POST",
            body,
            null,
            githubAuth = false
        )
        return DeviceCode(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.optString("verification_uri", "https://github.com/login/device"),
            interval = json.optInt("interval", 5),
            expiresIn = json.optInt("expires_in", 900)
        )
    }

    fun pollDeviceToken(deviceCode: String): JSONObject {
        val body = form(
            mapOf(
                "client_id" to clientId,
                "device_code" to deviceCode,
                "grant_type" to "urn:ietf:params:oauth:grant-type:device_code"
            )
        )
        return requestJson(
            "https://github.com/login/oauth/access_token",
            "POST",
            body,
            null,
            githubAuth = false
        )
    }

    fun verifyToken(token: String): JSONObject =
        requestJson("https://api.github.com/user", "GET", null, token)

    fun listRepositories(token: String): JSONArray =
        requestArray("https://api.github.com/user/repos?per_page=100&sort=updated", token)

    fun getRepository(token: String, owner: String, repo: String): JSONObject =
        requestJson("https://api.github.com/repos/$owner/$repo", "GET", null, token)

    fun getTree(token: String, owner: String, repo: String, branch: String): JSONArray {
        val repository = getRepository(token, owner, repo)
        val branchJson = requestJson(
            "https://api.github.com/repos/$owner/$repo/branches/${encode(branch)}",
            "GET",
            null,
            token
        )
        val sha = branchJson.getJSONObject("commit").getString("sha")
        val tree = requestJson(
            "https://api.github.com/repos/$owner/$repo/git/trees/$sha?recursive=1",
            "GET",
            null,
            token
        )
        return tree.optJSONArray("tree") ?: JSONArray()
    }

    fun getFile(token: String, owner: String, repo: String, path: String, branch: String): RepoFile {
        val url = "https://api.github.com/repos/$owner/$repo/contents/${encodePath(path)}?ref=${encode(branch)}"
        val json = requestJson(url, "GET", null, token)
        val encoded = json.optString("content").replace("\n", "")
        val decoded = Base64.decode(encoded, Base64.DEFAULT).toString(Charsets.UTF_8)
        return RepoFile(decoded, json.getString("sha"))
    }

    fun commitFile(
        token: String,
        owner: String,
        repo: String,
        path: String,
        branch: String,
        message: String,
        content: String,
        existingSha: String?
    ): JSONObject {
        val payload = JSONObject()
            .put("message", message)
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("branch", branch)
        if (!existingSha.isNullOrBlank()) payload.put("sha", existingSha)
        return requestJson(
            "https://api.github.com/repos/$owner/$repo/contents/${encodePath(path)}",
            "PUT",
            payload.toString(),
            token
        )
    }

    private fun requestArray(url: String, token: String): JSONArray {
        val connection = open(url, "GET", token, true)
        try {
            val text = readResponse(connection)
            return JSONArray(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun requestJson(
        url: String,
        method: String,
        body: String?,
        token: String?,
        githubAuth: Boolean = true
    ): JSONObject {
        val connection = open(url, method, token, githubAuth)
        try {
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            return JSONObject(readResponse(connection))
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, method: String, token: String?, githubAuth: Boolean): HttpURLConnection {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", if (githubAuth) "application/vnd.github+json" else "application/json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "MoonzyCode-Android")
            if (githubAuth && !token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (method == "POST" || method == "PUT") {
                setRequestProperty("Content-Type", if (githubAuth) "application/json; charset=utf-8" else "application/x-www-form-urlencoded")
            }
        }
        return connection
    }

    private fun readResponse(connection: HttpURLConnection): String {
        val code = connection.responseCode
        val stream: InputStream? = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }.orEmpty()
        if (code !in 200..299) {
            val message = try { JSONObject(text).optString("message", text) } catch (_: Exception) { text }
            throw IllegalStateException("GitHub API ($code): $message")
        }
        return text
    }

    private fun form(values: Map<String, String>): String =
        values.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun encodePath(value: String): String = value.split("/").joinToString("/") { encode(it) }
}
