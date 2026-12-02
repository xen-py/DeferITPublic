// AiAnalyticsService.kt
package com.gforce.deferit.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Service class that integrates with Google's Gemini AI to provide analytics on exam deferral data.
 *
 * This service allows administrators to:
 * 1. Generate automated summaries of deferral trends and anomalies.
 * 2. Ask natural language questions about the current state of deferral requests.
 *
 * It communicates directly with the Generative Language API using [HttpURLConnection].
 */
class AiAnalyticsService {

    private val apiKey = "AIzaSyDgBEjqynwYuF76axtqA6GBI9WjHf2SA6E"
    private val primaryModel = "gemini-2.5-flash"
    private val fallbackModel = "gemini-2.0-flash-lite"

    /**
     * Internal helper to perform a POST request to the Gemini API.
     *
     * @param prompt The natural language prompt to send to the model.
     * @return The text response from the AI model, or an error message.
     */
    private suspend fun callGemini(prompt: String): String {
        return withContext(Dispatchers.IO) {
            val models = listOf(primaryModel, fallbackModel)
            for (model in models) {
                try {
                    val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "POST"
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.doOutput = true
                    connection.connectTimeout = 30000
                    connection.readTimeout = 30000

                    val requestBody = JSONObject().apply {
                        put("contents", JSONArray().apply {
                            put(JSONObject().apply {
                                put("parts", JSONArray().apply {
                                    put(JSONObject().apply {
                                        put("text", prompt)
                                    })
                                })
                            })
                        })
                    }

                    connection.outputStream.use { os ->
                        os.write(requestBody.toString().toByteArray())
                    }

                    val responseCode = connection.responseCode
                    if (responseCode == 200) {
                        val response = connection.inputStream.bufferedReader().readText()
                        val json = JSONObject(response)
                        val candidates = json.getJSONArray("candidates")
                        val content = candidates.getJSONObject(0).getJSONObject("content")
                        val parts = content.getJSONArray("parts")
                        return@withContext parts.getJSONObject(0).getString("text")
                    }
                } catch (e: Exception) {
                    continue
                }
            }
            "AI service is temporarily unavailable. Please try again in a moment."
        }
    }

    /**
     * Analyzes a list of [DeferralRequest]s and returns a structured insight summary.
     *
     * This method aggregates the raw data (counts, course distributions, student patterns) into
     * a text-based format and prompts the AI to identify:
     * - Key trends
     * - Unusual anomalies
     * - Actionable recommendations
     *
     * @param requests The list of deferral requests currently in the system.
     * @return A formatted string containing the AI's analysis.
     */
    suspend fun analyzeDefferals(requests: List<DeferralRequest>): String {
        if (requests.isEmpty()) return "No deferral data available to analyze."

        val dataString = buildString {
            appendLine("Total deferrals: ${requests.size}")
            appendLine("Approved: ${requests.count { it.status.uppercase() == "APPROVED" }}")
            appendLine("Pending:  ${requests.count { it.status.uppercase() == "PENDING"  }}")
            appendLine("Denied:   ${requests.count { it.status.uppercase() == "DENIED"   }}")
            appendLine()
            appendLine("By course:")
            requests.groupBy { it.courseCode }.forEach { (course, list) ->
                appendLine("  $course: ${list.size} deferrals")
            }
            appendLine()
            appendLine("By reason:")
            requests.groupBy { it.reasonCategory }.forEach { (reason, list) ->
                appendLine("  $reason: ${list.size}")
            }
            appendLine()
            appendLine("By student:")
            requests.groupBy { it.studentName }.forEach { (name, list) ->
                appendLine("  $name: ${list.size} deferrals (reasons: ${list.map { it.reasonCategory }.distinct().joinToString()})")
            }
            appendLine()
            appendLine("Individual deferrals:")
            requests.forEach {
                appendLine("  ${it.studentName} | ${it.courseCode} | ${it.examType} | ${it.reasonCategory} | ${it.displayStatus()} | submitted: ${it.submittedDate}")
            }
        }

        val prompt = """
You are an AI analytics assistant for a university exam deferral management system. 
Analyze the following deferral data and provide insights in these categories:

1. Trend Summary — Summarize key trends in 2-3 sentences
2. Anomaly Detection — Flag any unusual patterns (students with many deferrals, spikes in certain reasons, etc.)
3. Recommendations — Provide 2-3 actionable recommendations for the admin
4. Key Stats — List 3-4 notable statistics

Keep your response concise and actionable. Use bullet points.

DATA:
$dataString
        """.trimIndent()

        return callGemini(prompt)
    }

    /**
     * Answers a specific natural language question based on the provided deferral data.
     *
     * @param question The user's query (e.g., "Which course has the most medical deferrals?").
     * @param requests The context dataset used to find the answer.
     * @return A direct, concise answer from the AI model.
     */
    suspend fun answerQuestion(question: String, requests: List<DeferralRequest>): String {
        if (requests.isEmpty()) return "No deferral data available."

        val dataString = buildString {
            appendLine("Total deferrals: ${requests.size}")
            appendLine("Approved: ${requests.count { it.status.uppercase() == "APPROVED" }}")
            appendLine("Pending:  ${requests.count { it.status.uppercase() == "PENDING"  }}")
            appendLine("Denied:   ${requests.count { it.status.uppercase() == "DENIED"   }}")
            appendLine()
            requests.forEach {
                appendLine("${it.studentName} | ${it.courseCode} | ${it.examType} | ${it.reasonCategory} | ${it.displayStatus()} | ${it.examDate} | submitted: ${it.submittedDate}")
            }
        }

        val prompt = """
You are an AI assistant for a university exam deferral management system.
Answer the admin's question based on the deferral data below.
Be concise and direct. If the data doesn't contain enough info to answer, say so.

QUESTION: $question

DATA:
$dataString
        """.trimIndent()

        return callGemini(prompt)
    }
}
