package com.example.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.example.model.ComicCharacter
import com.example.model.ComicIssue
import com.example.model.ComicPanel
import com.example.model.ComicStyle
import com.example.model.ComicTone
import com.example.model.DialogueLine
import com.example.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

@Entity(tableName = "comics")
data class ComicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subtitle: String,
    val genre: String,
    val summary: String,
    val styleId: String,
    val toneId: String,
    val sourceName: String,
    val sourceTypeId: String,
    val charactersJson: String,
    val createdAt: Long
)

@Entity(
    tableName = "comic_panels",
    foreignKeys = [
        ForeignKey(
            entity = ComicEntity::class,
            parentColumns = ["id"],
            childColumns = ["comicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("comicId")]
)
data class ComicPanelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val comicId: Long,
    val panelNumber: Int,
    val title: String,
    val caption: String,
    val dialogueJson: String,
    val sfx: String,
    val scenePrompt: String,
    val imagePath: String?,
    val artError: String?
)

data class ComicWithPanels(
    @Embedded val comic: ComicEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "comicId"
    )
    val panels: List<ComicPanelEntity>
)

@Dao
interface ComicDao {
    @Transaction
    @Query("SELECT * FROM comics ORDER BY createdAt DESC")
    fun observeAllComics(): Flow<List<ComicWithPanels>>

    @Transaction
    @Query("SELECT * FROM comics WHERE id = :comicId")
    fun observeComic(comicId: Long): Flow<ComicWithPanels?>

    @Transaction
    @Query("SELECT * FROM comics WHERE id = :comicId")
    suspend fun getComic(comicId: Long): ComicWithPanels?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComic(comic: ComicEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPanels(panels: List<ComicPanelEntity>)

    @Update
    suspend fun updatePanel(panel: ComicPanelEntity)

    @Query("UPDATE comic_panels SET imagePath = :imagePath, artError = :artError WHERE id = :panelId")
    suspend fun updatePanelArt(panelId: Long, imagePath: String?, artError: String?)

    @Query("UPDATE comic_panels SET artError = :artError WHERE id = :panelId")
    suspend fun updatePanelError(panelId: Long, artError: String?)

    @Query("SELECT imagePath FROM comic_panels WHERE comicId = :comicId AND imagePath IS NOT NULL")
    suspend fun getPanelImagePaths(comicId: Long): List<String>

    @Query("DELETE FROM comics WHERE id = :comicId")
    suspend fun deleteComic(comicId: Long)
}

@Database(
    entities = [ComicEntity::class, ComicPanelEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ComicDatabase : RoomDatabase() {
    abstract fun comicDao(): ComicDao

    companion object {
        @Volatile
        private var INSTANCE: ComicDatabase? = null

        fun getInstance(context: Context): ComicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ComicDatabase::class.java,
                    "pagepanel_comics.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object ComicJsonCodec {
    fun encodeCharacters(characters: List<ComicCharacter>): String {
        val arr = JSONArray()
        characters.forEach { ch ->
            arr.put(
                JSONObject()
                    .put("name", ch.name)
                    .put("role", ch.role)
                    .put("visualDescription", ch.visualDescription)
            )
        }
        return arr.toString()
    }

    fun decodeCharacters(json: String): List<ComicCharacter> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            ComicCharacter(
                name = obj.optString("name", "Character"),
                role = obj.optString("role", ""),
                visualDescription = obj.optString("visualDescription", "")
            )
        }
    }.getOrDefault(emptyList())

    fun encodeDialogue(dialogue: List<DialogueLine>): String {
        val arr = JSONArray()
        dialogue.forEach { line ->
            arr.put(
                JSONObject()
                    .put("speaker", line.speaker)
                    .put("text", line.text)
                    .put("style", line.style)
            )
        }
        return arr.toString()
    }

    fun decodeDialogue(json: String): List<DialogueLine> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            DialogueLine(
                speaker = obj.optString("speaker", ""),
                text = obj.optString("text", ""),
                style = obj.optString("style", "speech")
            )
        }
    }.getOrDefault(emptyList())
}

private fun ComicWithPanels.toDomain(): ComicIssue = ComicIssue(
    id = comic.id,
    title = comic.title,
    subtitle = comic.subtitle,
    genre = comic.genre,
    summary = comic.summary,
    style = ComicStyle.fromId(comic.styleId),
    tone = ComicTone.fromId(comic.toneId),
    sourceName = comic.sourceName,
    sourceType = SourceType.fromId(comic.sourceTypeId),
    characters = ComicJsonCodec.decodeCharacters(comic.charactersJson),
    createdAt = comic.createdAt,
    panels = panels.sortedBy { it.panelNumber }.map { p ->
        ComicPanel(
            id = p.id,
            comicId = p.comicId,
            panelNumber = p.panelNumber,
            title = p.title,
            caption = p.caption,
            dialogue = ComicJsonCodec.decodeDialogue(p.dialogueJson),
            sfx = p.sfx,
            scenePrompt = p.scenePrompt,
            imagePath = p.imagePath,
            artError = p.artError
        )
    }
)

class ComicRepository(private val context: Context) {
    private val dao = ComicDatabase.getInstance(context).comicDao()
    private val panelsDir: File by lazy {
        File(context.filesDir, "comic_panels").apply { mkdirs() }
    }

    fun observeAllComics(): Flow<List<ComicIssue>> =
        dao.observeAllComics().map { list -> list.map { it.toDomain() } }

    fun observeComic(comicId: Long): Flow<ComicIssue?> =
        dao.observeComic(comicId).map { it?.toDomain() }

    suspend fun getComic(comicId: Long): ComicIssue? =
        dao.getComic(comicId)?.toDomain()

    suspend fun saveNewComic(issue: ComicIssue): Long = withContext(Dispatchers.IO) {
        val comicId = dao.insertComic(
            ComicEntity(
                title = issue.title,
                subtitle = issue.subtitle,
                genre = issue.genre,
                summary = issue.summary,
                styleId = issue.style.id,
                toneId = issue.tone.id,
                sourceName = issue.sourceName,
                sourceTypeId = issue.sourceType.id,
                charactersJson = ComicJsonCodec.encodeCharacters(issue.characters),
                createdAt = issue.createdAt
            )
        )
        val panelEntities = issue.panels.mapIndexed { idx, panel ->
            ComicPanelEntity(
                comicId = comicId,
                panelNumber = if (panel.panelNumber > 0) panel.panelNumber else idx + 1,
                title = panel.title,
                caption = panel.caption,
                dialogueJson = ComicJsonCodec.encodeDialogue(panel.dialogue),
                sfx = panel.sfx,
                scenePrompt = panel.scenePrompt,
                imagePath = panel.imagePath,
                artError = panel.artError
            )
        }
        dao.insertPanels(panelEntities)
        comicId
    }

    suspend fun savePanelBitmap(comicId: Long, panelId: Long, panelNumber: Int, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val file = File(panelsDir, "comic_${comicId}_p${panelNumber}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            val absolute = file.absolutePath
            dao.updatePanelArt(panelId, absolute, null)
            absolute
        }

    suspend fun setPanelArtError(panelId: Long, errorMessage: String) = withContext(Dispatchers.IO) {
        dao.updatePanelError(panelId, errorMessage)
    }

    suspend fun updatePanelText(panel: ComicPanel) = withContext(Dispatchers.IO) {
        dao.updatePanel(
            ComicPanelEntity(
                id = panel.id,
                comicId = panel.comicId,
                panelNumber = panel.panelNumber,
                title = panel.title,
                caption = panel.caption,
                dialogueJson = ComicJsonCodec.encodeDialogue(panel.dialogue),
                sfx = panel.sfx,
                scenePrompt = panel.scenePrompt,
                imagePath = panel.imagePath,
                artError = panel.artError
            )
        )
    }

    suspend fun deleteComic(comicId: Long) = withContext(Dispatchers.IO) {
        val paths = dao.getPanelImagePaths(comicId)
        dao.deleteComic(comicId)
        paths.forEach { path ->
            runCatching { File(path).delete() }
        }
    }
}
