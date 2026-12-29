package com.example.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

enum class ComicStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val promptDirective: String
) {
    CLASSIC_INK(
        id = "classic_ink",
        label = "Classic Ink",
        subtitle = "Halftone & bold lines",
        promptDirective = "classic silver-age American comic book illustration, bold clean black ink outlines, subtle Ben-Day halftone dot shading, vibrant primary vermilion red, cobalt blue, and sunlit mustard yellow color palette, warm newsprint paper feel, expressive character acting, crisp dynamic composition"
    ),
    MANGA(
        id = "manga",
        label = "Manga",
        subtitle = "Crisp ink & screentone",
        promptDirective = "modern Japanese manga panel illustration, crisp black-and-white ink linework with rich screentone shading patterns, dramatic speed lines, expressive eyes and dynamic angles, high contrast monochrome comic print look"
    ),
    WATERCOLOR(
        id = "watercolor",
        label = "Watercolor",
        subtitle = "Soft graphic novel wash",
        promptDirective = "European indie graphic novel illustration, hand-drawn fine fountain pen line art filled with warm luminous watercolor washes, textured cotton paper grain, gentle lighting, cozy expressive storytelling"
    ),
    CYBER_NOIR(
        id = "cyber_noir",
        label = "Cyber Noir",
        subtitle = "Moody ink & neon glow",
        promptDirective = "neo-noir graphic novel illustration, dramatic heavy black ink shadows, high contrast chiaroscuro lighting, glowing electric cyan and magenta rim lights, rainy moody atmosphere, cinematic framing"
    ),
    RETRO_POP(
        id = "retro_pop",
        label = "Retro Pop",
        subtitle = "Mid-century risograph",
        promptDirective = "bold mid-century risograph pop-art comic illustration, limited punchy spot colors of coral red, teal, golden yellow, and charcoal black, chunky playful geometric shapes, visible halftone print grain, cheerful retro charm"
    );

    companion object {
        fun fromId(id: String): ComicStyle = entries.firstOrNull { it.id == id } ?: CLASSIC_INK
    }
}

enum class ComicTone(
    val id: String,
    val label: String,
    val promptHint: String
) {
    BALANCED("balanced", "Balanced", "engaging, clear, and visually witty"),
    PLAYFUL("playful", "Playful", "lighthearted, humorous, with punchy comic timing"),
    DRAMATIC("dramatic", "Dramatic", "cinematic, suspenseful, with bold emotional beats"),
    EDUCATIONAL("educational", "Explainer", "crystal clear, clever visual metaphors that teach the core ideas");

    companion object {
        fun fromId(id: String): ComicTone = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class SourceType(val id: String, val badge: String) {
    TEXT("text", "TEXT"),
    PDF("pdf", "PDF"),
    IMAGE("image", "IMAGE"),
    NOTES("notes", "NOTES");

    companion object {
        fun fromId(id: String): SourceType = entries.firstOrNull { it.id == id } ?: TEXT
    }
}

data class SourceAttachment(
    val displayName: String,
    val type: SourceType,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String? = null,
    val previewBitmap: Bitmap? = null,
    val pageBitmaps: List<Bitmap> = emptyList(),
    val pageCount: Int = 1,
    val truncated: Boolean = false
)

@Immutable
data class DialogueLine(
    val speaker: String,
    val text: String,
    val style: String = "speech" // "speech", "thought", "shout"
)

@Immutable
data class ComicCharacter(
    val name: String,
    val role: String,
    val visualDescription: String
)

@Immutable
data class ComicPanel(
    val id: Long = 0L,
    val comicId: Long = 0L,
    val panelNumber: Int,
    val title: String,
    val caption: String,
    val dialogue: List<DialogueLine>,
    val sfx: String,
    val scenePrompt: String,
    val imagePath: String? = null,
    val artError: String? = null
)

@Immutable
data class ComicIssue(
    val id: Long = 0L,
    val title: String,
    val subtitle: String,
    val genre: String,
    val summary: String,
    val style: ComicStyle,
    val tone: ComicTone,
    val sourceName: String,
    val sourceType: SourceType,
    val characters: List<ComicCharacter>,
    val createdAt: Long = System.currentTimeMillis(),
    val panels: List<ComicPanel> = emptyList()
)
