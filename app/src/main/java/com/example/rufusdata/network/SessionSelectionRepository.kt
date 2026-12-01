
package com.example.rufusdata.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.json.JSONArray
import org.json.JSONObject

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UserOption(
    val id: String,
    val name: String,
    val email: String
) {
    override fun toString(): String {
        return if (email.isNotBlank()) {
            "$name ($email)"
        } else {
            name
        }
    }
}

data class SessionOption(
    val id: String,
    val name: String,
    val users: List<UserOption>
) {
    override fun toString(): String = name
}

class SessionSelectionRepository(
    private val graphqlUrl: String
) {

    suspend fun fetchSessions(
        token: String
    ): List<SessionOption> = withContext(Dispatchers.IO) {

        val query = """
            query AvailableSessions {
                me {
                    MySessions {
                        id
                        name
                        Users {
                            id
                            name
                            email
                        }
                    }
                    Sessions {
                        id
                        name
                        Users {
                            id
                            name
                            email
                        }
                    }
                }
            }
        """.trimIndent()

        val body = JSONObject().apply {
            put("query", query)
        }

        val connection =
            URL(graphqlUrl).openConnection() as HttpURLConnection

        try {

            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.doInput = true

            connection.connectTimeout = 15000
            connection.readTimeout = 30000

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            // Autenticação necessária para consultar me.
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            connection.outputStream.use { output ->
                output.write(
                    body.toString().toByteArray(Charsets.UTF_8)
                )
            }

            val responseCode = connection.responseCode

            val responseStream = if (
                responseCode in 200..299
            ) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = responseStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode !in 200..299) {
                throw IOException(
                    "HTTP $responseCode: $responseText"
                )
            }

            val json = JSONObject(responseText)

            // Verifica erros do GraphQL.
            val errors = json.optJSONArray("errors")

            if (errors != null && errors.length() > 0) {

                val messages = mutableListOf<String>()

                for (i in 0 until errors.length()) {
                    val message = errors
                        .optJSONObject(i)
                        ?.optString("message")
                        .orEmpty()

                    if (message.isNotBlank()) {
                        messages.add(message)
                    }
                }

                throw IOException(
                    messages.joinToString("\n")
                )
            }

            val me = json.optJSONObject("data")
                ?.optJSONObject("me")
                ?: throw IOException(
                    "Não foi possível recuperar o usuário autenticado."
                )

            // Mapa para evitar sessões duplicadas.
            val sessionsById =
                LinkedHashMap<String, SessionOption>()

            fun parseSessions(fieldName: String) {

                val sessionsArray =
                    me.optJSONArray(fieldName) ?: return

                for (i in 0 until sessionsArray.length()) {

                    val sessionJson =
                        sessionsArray.optJSONObject(i) ?: continue

                    val sessionId =
                        sessionJson.optString("id").trim()

                    val sessionName =
                        sessionJson.optString("name").trim()

                    if (sessionId.isBlank()) continue

                    val users = parseUsers(
                        sessionJson.optJSONArray("Users")
                    )

                    val previous = sessionsById[sessionId]

                    // Se a sessão já apareceu em MySessions,
                    // combina os usuários encontrados.
                    val mergedUsers = (
                        previous?.users.orEmpty() + users
                    ).distinctBy { it.id }

                    sessionsById[sessionId] = SessionOption(
                        id = sessionId,
                        name = previous?.name
                            ?: sessionName.ifBlank { sessionId },
                        users = mergedUsers
                    )
                }
            }

            // Recupera as duas coleções.
            parseSessions("MySessions")
            parseSessions("Sessions")

            // Retorna todas as sessões sem duplicatas.
            sessionsById.values.sortedBy {
                it.name.lowercase()
            }

        } finally {

            connection.disconnect()
        }
    }

    private fun parseUsers(
        usersArray: JSONArray?
    ): List<UserOption> {

        if (usersArray == null) return emptyList()

        val users = mutableListOf<UserOption>()

        for (i in 0 until usersArray.length()) {

            val userJson =
                usersArray.optJSONObject(i) ?: continue

            val id = userJson.optString("id").trim()
            val name = userJson.optString("name").trim()
            val email = userJson.optString("email").trim()

            if (id.isBlank()) continue

            users.add(
                UserOption(
                    id = id,
                    name = name.ifBlank { id },
                    email = email
                )
            )
        }

        return users.sortedBy { it.name.lowercase() }
    }
}
