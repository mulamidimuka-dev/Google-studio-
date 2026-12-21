package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class ConnectionState {
    NOT_CONFIGURED,
    CHECKING,
    CONNECTED,
    AUTH_ERROR,
    OFFLINE,
    ERROR
}

data class IntegrationStatus(
    val service: String,
    val state: ConnectionState,
    val httpCode: Int? = null,
    val summary: String,
    val detail: String = "",
    val lastCheckedAt: Long = 0L,
    val items: List<RemoteItemSummary> = emptyList()
)

data class RemoteItemSummary(
    val title: String,
    val subtitle: String,
    val meta: String = "",
    val url: String = ""
)

class IntegrationClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testGitHub(token: String, defaultRepo: String?): IntegrationStatus =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) {
                return@withContext IntegrationStatus(
                    service = "GitHub",
                    state = ConnectionState.NOT_CONFIGURED,
                    summary = "No GitHub token stored in Vault.",
                    detail = "Add a fine-grained Personal Access Token in Credential Vault to connect."
                )
            }
            try {
                val userReq = Request.Builder()
                    .url("https://api.github.com/user")
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer $token")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .build()

                val userResult = okHttpClient.newCall(userReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    Triple(resp.code, resp.isSuccessful, body)
                }

                if (!userResult.second) {
                    val state = if (userResult.first == 401 || userResult.first == 403) {
                        ConnectionState.AUTH_ERROR
                    } else {
                        ConnectionState.ERROR
                    }
                    return@withContext IntegrationStatus(
                        service = "GitHub",
                        state = state,
                        httpCode = userResult.first,
                        summary = "GitHub returned HTTP ${userResult.first}",
                        detail = extractJsonMessage(userResult.third, "Authentication or API request failed."),
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }

                val login = runCatching { JSONObject(userResult.third).optString("login", "unknown") }
                    .getOrDefault("unknown")

                val repoItems = fetchGitHubRepos(token)
                val extra = if (!defaultRepo.isNullOrBlank()) " • Target: $defaultRepo" else ""

                IntegrationStatus(
                    service = "GitHub",
                    state = ConnectionState.CONNECTED,
                    httpCode = userResult.first,
                    summary = "Authenticated as @$login$extra",
                    detail = "Fetched ${repoItems.size} repositories from api.github.com",
                    lastCheckedAt = System.currentTimeMillis(),
                    items = repoItems
                )
            } catch (e: IOException) {
                IntegrationStatus(
                    service = "GitHub",
                    state = ConnectionState.OFFLINE,
                    summary = "Network unreachable",
                    detail = e.message ?: "Unable to connect to api.github.com",
                    lastCheckedAt = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                IntegrationStatus(
                    service = "GitHub",
                    state = ConnectionState.ERROR,
                    summary = "Request error",
                    detail = e.message ?: "Unexpected failure contacting GitHub.",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
        }


    suspend fun testGemini(apiKey: String): IntegrationStatus = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext IntegrationStatus(
                service = "Gemini",
                state = ConnectionState.NOT_CONFIGURED,
                summary = "No Gemini API key stored in Vault.",
                detail = "Add a Google AI Studio API key in the encrypted Credential Vault."
            )
        }
        try {
            val modelsRequest = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models")
                .header("x-goog-api-key", apiKey)
                .header("Accept", "application/json")
                .get()
                .build()
            val modelsResult = okHttpClient.newCall(modelsRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                Triple(response.code, response.isSuccessful, body)
            }
            if (!modelsResult.second) {
                val state = if (modelsResult.first == 401 || modelsResult.first == 403) ConnectionState.AUTH_ERROR else ConnectionState.ERROR
                return@withContext IntegrationStatus(
                    service = "Gemini",
                    state = state,
                    httpCode = modelsResult.first,
                    summary = "Gemini API returned HTTP ${modelsResult.first}",
                    detail = extractJsonMessage(modelsResult.third, "Gemini API key rejected or access unavailable."),
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
            val models = JSONObject(modelsResult.third).optJSONArray("models") ?: org.json.JSONArray()
            val selected = (0 until models.length()).mapNotNull { index ->
                val model = models.optJSONObject(index) ?: return@mapNotNull null
                val methods = model.optJSONArray("supportedGenerationMethods") ?: return@mapNotNull null
                val supportsGenerate = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                val name = model.optString("name")
                if (supportsGenerate && name.contains("flash", ignoreCase = true)) name else null
            }.firstOrNull()
            if (selected == null) {
                return@withContext IntegrationStatus(
                    service = "Gemini",
                    state = ConnectionState.ERROR,
                    httpCode = modelsResult.first,
                    summary = "API key accepted, but no Flash generation model was listed.",
                    detail = "Check model availability and project quota in Google AI Studio.",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
            val payload = JSONObject()
                .put("contents", org.json.JSONArray().put(
                    JSONObject().put("parts", org.json.JSONArray().put(
                        JSONObject().put("text", "Reply with exactly: BGS GEMINI ONLINE")
                    ))
                ))
            val modelId = selected.removePrefix("models/")
            val generationRequest = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/$selected:generateContent")
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            okHttpClient.newCall(generationRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val state = if (response.code == 401 || response.code == 403) ConnectionState.AUTH_ERROR else ConnectionState.ERROR
                    return@withContext IntegrationStatus(
                        service = "Gemini",
                        state = state,
                        httpCode = response.code,
                        summary = "Model test returned HTTP ${response.code}",
                        detail = extractJsonMessage(body, "Gemini model test failed."),
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }
                val candidates = JSONObject(body).optJSONArray("candidates")
                val text = candidates?.optJSONObject(0)?.optJSONObject("content")
                    ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
                IntegrationStatus(
                    service = "Gemini",
                    state = if (text.isNotBlank()) ConnectionState.CONNECTED else ConnectionState.ERROR,
                    httpCode = response.code,
                    summary = if (text.isNotBlank()) "Gemini generation test passed." else "Gemini responded without text.",
                    detail = "Verified live generateContent using $modelId.",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
        } catch (e: IOException) {
            IntegrationStatus(
                service = "Gemini",
                state = ConnectionState.OFFLINE,
                summary = "Network unreachable",
                detail = e.message ?: "Unable to connect to generativelanguage.googleapis.com",
                lastCheckedAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            IntegrationStatus(
                service = "Gemini",
                state = ConnectionState.ERROR,
                summary = "Gemini request error",
                detail = e.message ?: "Unexpected failure contacting Gemini.",
                lastCheckedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun testOpenAI(apiKey: String): IntegrationStatus = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext IntegrationStatus(
            service = "OpenAI / ChatGPT API",
            state = ConnectionState.NOT_CONFIGURED,
            summary = "No OpenAI API key stored in Vault.",
            detail = "Add an OpenAI API key. A ChatGPT subscription alone does not include API credits."
        )
        try {
            val payload = JSONObject()
                .put("model", "gpt-4.1-mini")
                .put("input", "Reply with exactly: BGS OPENAI ONLINE")
                .put("max_output_tokens", 40)
            val req = Request.Builder()
                .url("https://api.openai.com/v1/responses")
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val state = if (resp.code == 401 || resp.code == 403) ConnectionState.AUTH_ERROR else ConnectionState.ERROR
                    return@withContext IntegrationStatus(
                        service = "OpenAI / ChatGPT API",
                        state = state,
                        httpCode = resp.code,
                        summary = "OpenAI returned HTTP ${resp.code}",
                        detail = extractJsonMessage(body, "OpenAI API request failed."),
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }
                val json = JSONObject(body)
                val output = json.optJSONArray("output") ?: org.json.JSONArray()
                val text = buildString {
                    for (i in 0 until output.length()) {
                        val content = output.optJSONObject(i)?.optJSONArray("content") ?: continue
                        for (j in 0 until content.length()) {
                            val item = content.optJSONObject(j) ?: continue
                            if (item.optString("type") == "output_text") append(item.optString("text"))
                        }
                    }
                }
                IntegrationStatus(
                    service = "OpenAI / ChatGPT API",
                    state = if (text.isNotBlank()) ConnectionState.CONNECTED else ConnectionState.ERROR,
                    httpCode = resp.code,
                    summary = if (text.isNotBlank()) "Live Responses API test passed." else "OpenAI responded without output text.",
                    detail = "Verified a real response from gpt-4.1-mini.",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
        } catch (e: IOException) {
            IntegrationStatus(service = "OpenAI / ChatGPT API", state = ConnectionState.OFFLINE,
                summary = "Network unreachable", detail = e.message ?: "Cannot reach api.openai.com",
                lastCheckedAt = System.currentTimeMillis())
        } catch (e: Exception) {
            IntegrationStatus(service = "OpenAI / ChatGPT API", state = ConnectionState.ERROR,
                summary = "OpenAI request error", detail = e.message ?: "Unexpected API error.",
                lastCheckedAt = System.currentTimeMillis())
        }
    }

    private fun fetchGitHubRepos(token: String): List<RemoteItemSummary> {
        val req = Request.Builder()
            .url("https://api.github.com/user/repos?per_page=10&sort=updated")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = org.json.JSONArray(resp.body?.string().orEmpty())
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val name = obj.optString("full_name", "repo")
                        val branch = obj.optString("default_branch", "main")
                        val priv = if (obj.optBoolean("private", false)) "Private" else "Public"
                        val lang = obj.optString("language", "").ifBlank { "Multi" }
                        add(
                            RemoteItemSummary(
                                title = name,
                                subtitle = "$priv • $lang • branch:$branch",
                                meta = "★ ${obj.optInt("stargazers_count", 0)}",
                                url = obj.optString("html_url", "")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun dispatchGitHubWorkflow(
        token: String,
        ownerRepo: String,
        workflowFile: String,
        ref: String = "main"
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (token.isBlank() || ownerRepo.isBlank() || !ownerRepo.contains("/")) {
            return@withContext false to "Missing valid GitHub token or owner/repo configuration."
        }
        val safeWorkflow = workflowFile.ifBlank { "android-build.yml" }
        val payload = JSONObject().put("ref", ref).toString()
        val req = Request.Builder()
            .url("https://api.github.com/repos/$ownerRepo/actions/workflows/$safeWorkflow/dispatches")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        try {
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 204 || resp.isSuccessful) {
                    true to "HTTP ${resp.code}: Workflow dispatch accepted by GitHub Actions ($ownerRepo/$safeWorkflow @ $ref)."
                } else {
                    val body = resp.body?.string().orEmpty()
                    false to "HTTP ${resp.code}: ${extractJsonMessage(body, "Workflow dispatch rejected.")}"
                }
            }
        } catch (e: IOException) {
            false to "Network error dispatching workflow: ${e.message ?: "Offline"}"
        }
    }

    suspend fun testOneDrive(token: String): IntegrationStatus = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext IntegrationStatus(
                service = "OneDrive",
                state = ConnectionState.NOT_CONFIGURED,
                summary = "No OneDrive Graph token stored in Vault.",
                detail = "Configure a Microsoft Graph Bearer token with Files.Read scope."
            )
        }
        try {
            val req = Request.Builder()
                .url("https://graph.microsoft.com/v1.0/me/drive/root/children?\$top=10")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val state = if (resp.code == 401 || resp.code == 403) {
                        ConnectionState.AUTH_ERROR
                    } else {
                        ConnectionState.ERROR
                    }
                    return@withContext IntegrationStatus(
                        service = "OneDrive",
                        state = state,
                        httpCode = resp.code,
                        summary = "Microsoft Graph returned HTTP ${resp.code}",
                        detail = extractNestedError(body, "Token expired or insufficient scope."),
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }
                val items = parseOneDriveItems(body)
                IntegrationStatus(
                    service = "OneDrive",
                    state = ConnectionState.CONNECTED,
                    httpCode = resp.code,
                    summary = "OneDrive root accessible",
                    detail = "Listed ${items.size} entries from Microsoft Graph.",
                    lastCheckedAt = System.currentTimeMillis(),
                    items = items
                )
            }
        } catch (e: IOException) {
            IntegrationStatus(
                service = "OneDrive",
                state = ConnectionState.OFFLINE,
                summary = "Network unreachable",
                detail = e.message ?: "Cannot reach graph.microsoft.com",
                lastCheckedAt = System.currentTimeMillis()
            )
        }
    }

    private fun parseOneDriveItems(body: String): List<RemoteItemSummary> {
        return runCatching {
            val values = JSONObject(body).optJSONArray("value") ?: return emptyList()
            buildList {
                for (i in 0 until values.length()) {
                    val obj = values.getJSONObject(i)
                    val isFolder = obj.has("folder")
                    val bytes = obj.optLong("size", 0L)
                    add(
                        RemoteItemSummary(
                            title = obj.optString("name", "unnamed"),
                            subtitle = if (isFolder) "Folder" else "${bytes / 1024} KB file",
                            meta = obj.optString("lastModifiedDateTime", "").take(10),
                            url = obj.optString("webUrl", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun testNotion(token: String): IntegrationStatus = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext IntegrationStatus(
                service = "Notion",
                state = ConnectionState.NOT_CONFIGURED,
                summary = "No Notion integration token stored in Vault.",
                detail = "Store your Notion internal integration secret to sync workspace pages."
            )
        }
        try {
            val userReq = Request.Builder()
                .url("https://api.notion.com/v1/users/me")
                .header("Authorization", "Bearer $token")
                .header("Notion-Version", "2022-06-28")
                .build()
            val (code, ok, body) = okHttpClient.newCall(userReq).execute().use { resp ->
                Triple(resp.code, resp.isSuccessful, resp.body?.string().orEmpty())
            }
            if (!ok) {
                val state = if (code == 401 || code == 403) ConnectionState.AUTH_ERROR else ConnectionState.ERROR
                return@withContext IntegrationStatus(
                    service = "Notion",
                    state = state,
                    httpCode = code,
                    summary = "Notion returned HTTP $code",
                    detail = extractJsonMessage(body, "Invalid Notion token or access denied."),
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
            val botName = runCatching { JSONObject(body).optString("name", "Notion Integration") }
                .getOrDefault("Notion Integration")
            val searchItems = fetchNotionPages(token)
            IntegrationStatus(
                service = "Notion",
                state = ConnectionState.CONNECTED,
                httpCode = code,
                summary = "Connected: $botName",
                detail = "Discovered ${searchItems.size} shared pages/databases.",
                lastCheckedAt = System.currentTimeMillis(),
                items = searchItems
            )
        } catch (e: IOException) {
            IntegrationStatus(
                service = "Notion",
                state = ConnectionState.OFFLINE,
                summary = "Network unreachable",
                detail = e.message ?: "Cannot reach api.notion.com",
                lastCheckedAt = System.currentTimeMillis()
            )
        }
    }

    private fun fetchNotionPages(token: String): List<RemoteItemSummary> {
        val req = Request.Builder()
            .url("https://api.notion.com/v1/search")
            .header("Authorization", "Bearer $token")
            .header("Notion-Version", "2022-06-28")
            .post(JSONObject().put("page_size", 10).toString().toRequestBody(jsonMediaType))
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val obj = results.getJSONObject(i)
                        val kind = obj.optString("object", "page")
                        val id = obj.optString("id", "").take(8)
                        val title = extractNotionTitle(obj).ifBlank { "Untitled ($id)" }
                        add(
                            RemoteItemSummary(
                                title = title,
                                subtitle = kind.uppercase(),
                                meta = obj.optString("last_edited_time", "").take(10),
                                url = obj.optString("url", "")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun extractNotionTitle(obj: JSONObject): String {
        val props = obj.optJSONObject("properties") ?: return ""
        val keys = props.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val prop = props.optJSONObject(k) ?: continue
            if (prop.optString("type") == "title") {
                val titleArr = prop.optJSONArray("title") ?: continue
                if (titleArr.length() > 0) {
                    return titleArr.getJSONObject(0).optString("plain_text", "")
                }
            }
        }
        return ""
    }

    private fun extractJsonMessage(raw: String, fallback: String): String {
        return runCatching {
            JSONObject(raw).optString("message", fallback).ifBlank { fallback }
        }.getOrDefault(fallback)
    }

    private fun extractNestedError(raw: String, fallback: String): String {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message", fallback)?.ifBlank { fallback } ?: fallback
        }.getOrDefault(fallback)
    }
}
