package ru.familybudget.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YandexDisk @Inject constructor(private val settings: SettingsStore) {
    fun authorizeUrl(clientId: String): String =
        "https://oauth.yandex.ru/authorize?response_type=code&client_id=${enc(clientId)}"

    suspend fun exchangeCode(code: String) = withContext(Dispatchers.IO) {
        val clientId = settings.clientId()
        val secret = settings.clientSecret()
        val form = buildString {
            append("grant_type=authorization_code&code=").append(enc(code.trim()))
            append("&client_id=").append(enc(clientId))
            if (secret.isNotBlank()) append("&client_secret=").append(enc(secret))
        }
        val json = postForm("https://oauth.yandex.ru/token", form)
        val token = JSONObject(json).getString("access_token")
        settings.setToken(token)
    }

    suspend fun upload(fileName: String, bytes: ByteArray, folder: String? = null): String = withContext(Dispatchers.IO) {
        val token = settings.token() ?: error("Сначала подключите Яндекс Диск")
        val target = (folder ?: settings.folderNow()).let { if (it.startsWith("/")) it else "/$it" }
        val path = target.trimEnd('/') + "/" + fileName
        val created = request(token, "PUT", "https://cloud-api.yandex.net/v1/disk/resources?path=${enc(target)}", null)
        if (created.code !in listOf(201, 409)) error("Не удалось создать папку (${created.code})")
        val meta = request(
            token,
            "GET",
            "https://cloud-api.yandex.net/v1/disk/resources/upload?path=${enc(path)}&overwrite=true",
            null,
        )
        if (meta.code !in 200..299) error("Яндекс Диск ответил ${meta.code}")
        val href = JSONObject(meta.body).getString("href")
        val put = request(null, "PUT", href, bytes)
        if (put.code !in 200..299) error("Не удалось загрузить файл (${put.code})")
        path
    }

    private fun postForm(url: String, form: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.outputStream.use { it.write(form.toByteArray()) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) error(JSONObject(body).optString("error_description", "Ошибка Яндекса ($code)"))
        return body
    }

    private data class HttpResult(val code: Int, val body: String)

    private fun request(token: String?, method: String, url: String, body: ByteArray?): HttpResult {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        if (token != null) connection.setRequestProperty("Authorization", "OAuth $token")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "text/csv")
            connection.outputStream.use { it.write(body) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        return HttpResult(code, stream?.bufferedReader()?.readText().orEmpty())
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
