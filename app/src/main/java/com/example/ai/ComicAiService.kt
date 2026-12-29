package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ComicCharacter
import com.example.model.ComicIssue
import com.example.model.ComicPanel
import com.example.model.ComicStyle
import com.example.model.ComicTone
import com.example.model.DialogueLine
import com.example.model.SourceAttachment
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ComicAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ComicAiService {

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy comic book issue title (2-6 words)"),
            "subtitle" to Schema.string(description = "Short punchy tagline for the comic issue"),
            "genre" to Schema.string(description = "Genre label like Sci-Fi, Mystery, Slice of Life, History, Comedy"),
            "summary" to Schema.string(description = "One-sentence synopsis faithful to the source material"),
            "characters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Character name"),
                        "role" to Schema.string(description = "Role in the story"),
                        "visualDescription" to Schema.string(description = "Consistent visual appearance: hair, outfit, colors, distinctive traits for illustration")
                    )
                ),
                description = "1 to 4 main characters with clear visual descriptions for consistent panel artwork"
            ),
            "panels" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "panelNumber" to Schema.integer(description = "1-based sequential panel index"),
                        "title" to Schema.string(description = "Brief 2-4 word beat label"),
                        "caption" to Schema.string(description = "Concise comic narrator box text (1-2 short sentences)"),
                        "dialogue" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "speaker" to Schema.string(description = "Name of character speaking"),
                                    "text" to Schema.string(description = "Crisp natural comic speech line (under 20 words)"),
                                    "style" to Schema.enumeration(
                                        values = listOf("speech", "thought", "shout"),
                                        description = "Bubble style"
                                    )
                                )
                            ),
                            description = "0 to 2 crisp dialogue lines"
                        ),
                        "sfx" to Schema.string(description = "Optional short comic sound effect like WHOOSH!, ZAP!, CLICK!, or empty string"),
                        "scenePrompt" to Schema.string(description = "Rich visual illustration description: camera framing, character poses/expressions, setting, lighting, key props. Must NOT ask for text or speech bubbles.")
                    ),
                    optionalProperties = listOf("sfx")
                ),
                description = "Ordered sequence of comic panels telling a complete arc with beginning, middle, and ending"
            )
        )
    )

    private val scriptSystemInstruction = content {
        text(
            "You are an award-winning comic book writer and storyboard artist. " +
                "Adapt the user's uploaded file (document text, PDF pages, image, or notes) into a vivid, faithful, " +
                "and visually compelling comic strip with crisp pacing, memorable dialogue, and rich visual scene descriptions. " +
                "Keep dialogue punchy so it fits comfortably inside comic bubbles. " +
                "Ensure every character's visualDescription is specific and reusable across every panel. " +
                "In each panel's scenePrompt, describe only visual imagery (no text overlays, no captions, no speech bubbles, no borders)."
        )
    }

    private fun scriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scriptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScriptModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency snappy.
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scriptConfig(ThinkingLevel.LOW),
            systemInstruction = scriptSystemInstruction
        )
    }

    private val fallbackScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scriptConfig(ThinkingLevel.MINIMAL),
            systemInstruction = scriptSystemInstruction
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryScriptModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary script model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary script model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackScriptModel) }
    }

    suspend fun generateComicScript(
        attachment: SourceAttachment,
        style: ComicStyle,
        tone: ComicTone,
        panelCount: Int,
        creativeDirection: String
    ): ComicIssue {
        val userContent = content {
            val instructions = buildString {
                appendLine("Create a complete $panelCount-panel comic issue based on the attached file (${attachment.displayName}).")
                appendLine("Target Art Style: ${style.label} — ${style.subtitle}.")
                appendLine("Story Tone: ${tone.label} (${tone.promptHint}).")
                if (creativeDirection.isNotBlank()) {
                    appendLine("Extra Creative Direction: $creativeDirection")
                }
                if (attachment.truncated) {
                    appendLine("Note: The uploaded source was long, so this represents the opening section/pages. Capture the core narrative clearly.")
                }
                if (!attachment.extractedText.isNullOrBlank()) {
                    appendLine()
                    appendLine("--- SOURCE CONTENT ---")
                    appendLine(attachment.extractedText)
                }
                if (attachment.pageBitmaps.isNotEmpty()) {
                    appendLine()
                    appendLine("Carefully analyze the attached image(s)/PDF page(s) to extract the real characters, facts, concepts, and storyline.")
                }
            }
            text(instructions)
            attachment.pageBitmaps.forEach { bmp ->
                image(bmp)
            }
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            error("The AI returned an empty comic script. Please try again.")
        }

        return parseComicIssueJson(
            rawJson = jsonString,
            style = style,
            tone = tone,
            attachment = attachment,
            requestedCount = panelCount
        )
    }

    suspend fun generatePanelArt(
        issue: ComicIssue,
        panel: ComicPanel
    ): Bitmap {
        val characterGuide = if (issue.characters.isEmpty()) {
            ""
        } else {
            issue.characters.joinToString("\n") { ch ->
                "- ${ch.name} (${ch.role}): ${ch.visualDescription}"
            }
        }

        val prompt = buildString {
            appendLine("Create a single full-bleed comic book panel illustration.")
            appendLine("Art style: ${issue.style.promptDirective}.")
            if (characterGuide.isNotBlank()) {
                appendLine("Character reference guide (stay visually consistent):")
                appendLine(characterGuide)
            }
            appendLine("Story context: ${issue.title} — ${issue.summary}")
            appendLine("Panel ${panel.panelNumber} scene: ${panel.scenePrompt}")
            appendLine("CRITICAL: Do NOT include any speech bubbles, captions, text boxes, letters, watermarks, or white panel borders. Draw pure edge-to-edge illustrated artwork.")
        }

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageModel.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: error("No artwork image was returned by the model for Panel ${panel.panelNumber}.")
    }

    private fun parseComicIssueJson(
        rawJson: String,
        style: ComicStyle,
        tone: ComicTone,
        attachment: SourceAttachment,
        requestedCount: Int
    ): ComicIssue {
        val root = JSONObject(rawJson)
        val title = root.optString("title").ifBlank { "Untitled Issue" }
        val subtitle = root.optString("subtitle").ifBlank { "Adapted from ${attachment.displayName}" }
        val genre = root.optString("genre").ifBlank { "Comic" }
        val summary = root.optString("summary").ifBlank { "" }

        val charsArray = root.optJSONArray("characters")
        val characters = if (charsArray != null) {
            (0 until charsArray.length()).map { idx ->
                val obj = charsArray.getJSONObject(idx)
                ComicCharacter(
                    name = obj.optString("name", "Hero"),
                    role = obj.optString("role", ""),
                    visualDescription = obj.optString("visualDescription", "")
                )
            }
        } else {
            emptyList()
        }

        val panelsArray = root.optJSONArray("panels")
            ?: error("Generated script did not contain any comic panels.")

        val panels = (0 until panelsArray.length()).map { idx ->
            val obj = panelsArray.getJSONObject(idx)
            val dlgArr = obj.optJSONArray("dialogue")
            val dialogue = if (dlgArr != null) {
                (0 until dlgArr.length()).map { dIdx ->
                    val dObj = dlgArr.getJSONObject(dIdx)
                    DialogueLine(
                        speaker = dObj.optString("speaker", ""),
                        text = dObj.optString("text", ""),
                        style = dObj.optString("style", "speech")
                    )
                }.filter { it.text.isNotBlank() }
            } else {
                emptyList()
            }

            ComicPanel(
                panelNumber = obj.optInt("panelNumber", idx + 1),
                title = obj.optString("title", "Panel ${idx + 1}"),
                caption = obj.optString("caption", ""),
                dialogue = dialogue,
                sfx = obj.optString("sfx", ""),
                scenePrompt = obj.optString("scenePrompt", obj.optString("caption", "Expressive comic scene"))
            )
        }.take(maxOf(requestedCount, panelsArray.length()))

        if (panels.isEmpty()) {
            error("Generated comic script had zero panels.")
        }

        return ComicIssue(
            title = title,
            subtitle = subtitle,
            genre = genre,
            summary = summary,
            style = style,
            tone = tone,
            sourceName = attachment.displayName,
            sourceType = attachment.type,
            characters = characters,
            createdAt = System.currentTimeMillis(),
            panels = panels
        )
    }
}
