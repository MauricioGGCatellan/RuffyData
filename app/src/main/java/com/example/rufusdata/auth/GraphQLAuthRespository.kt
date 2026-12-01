package com.example.rufusdata.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class LoggedUser(
    val id: String,
    val name: String,
    val email: String,
    val role: String
)

class GraphQLAuthRepository(
    private val graphqlUrl: String
) {

    suspend fun login(
        email: String,
        password: String
    ): String = withContext(Dispatchers.IO) {

    val query = """
        mutation Login(${'$'}input: LoginInput!) {
            login(input: ${'$'}input) {
                token
                error
            }
        }
    """.trimIndent()

        val variables = JSONObject().apply {
            put(
                "input",
                JSONObject().apply {
                    put("email", email)
                    put("password", password)
                }
            )
        }

        val json = executeGraphQL(query, variables, token = null)

        val login = json.optJSONObject("data")
            ?.optJSONObject("login")
            ?: throw IOException("Resposta inesperada do servidor.")

        val token = login.optString("token", "").trim()
        val errors = login.optJSONArray("error")

        if (token.isNotBlank()) {
            token
        } else {
            throw IOException(
                extractMessages(errors).ifBlank {
                    "E-mail ou senha inválidos."
                }
            )
        }
    }

    suspend fun me(token: String): LoggedUser = withContext(Dispatchers.IO) {

        val query = """
            query Me {
              me {
                id
                name
                email
                role
              }
            }
        """.trimIndent()

        val json = executeGraphQL(query, variables = null, token = token)

        val me = json.optJSONObject("data")
            ?.optJSONObject("me")
            ?: throw IOException("Sessão inválida ou expirada.")

        LoggedUser(
            id = me.optString("id"),
            name = me.optString("name"),
            email = me.optString("email"),
            role = me.optString("role")
        )
    }

    private fun executeGraphQL(
        query: String,
        variables: JSONObject?,
        token: String?
    ): JSONObject {

        val body = JSONObject().apply {
            put("query", query)
            if (variables != null) {
                put("variables", variables)
            }
        }

        val connection = URL(graphqlUrl).openConnection() as HttpURLConnection

        return try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.doInput = true
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000

            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")

            if (!token.isNullOrBlank()) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }

            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val responseCode = connection.responseCode
            val responseStream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = responseStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            val json = if (responseText.isBlank()) {
                JSONObject()
            } else {
                JSONObject(responseText)
            }

            if (responseCode !in 200..299) {
                val message = json.optJSONArray("errors").let { extractMessages(it) }
                throw IOException(
                    if (message.isBlank()) "HTTP $responseCode" else "HTTP $responseCode: $message"
                )
            }

            val topLevelErrors = json.optJSONArray("errors")
            if (topLevelErrors != null && topLevelErrors.length() > 0) {
                throw IOException(extractMessages(topLevelErrors))
            }

            json
        } finally {
            connection.disconnect()
        }
    }

    private fun extractMessages(errors: JSONArray?): String {
        if (errors == null || errors.length() == 0) return ""

        val messages = mutableListOf<String>()
        for (i in 0 until errors.length()) {
            val item = errors.optJSONObject(i)
            val message = item?.optString("message", "").orEmpty()
            if (message.isNotBlank()) {
                messages.add(message)
            }
        }
        return messages.joinToString(" | ")
    }
}