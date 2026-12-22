package app.cadans.android

import android.content.Context
import android.content.pm.ProviderInfo
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import app.cadans.android.platform.PickedFolder
import app.cadans.android.platform.backUp
import app.cadans.android.ui.Route
import app.cadans.text.T
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.Robolectric
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An app that offers one folder, as the file picker of Android does. The folder can disappear, like a card that is taken out. */
class FolderProvider : DocumentsProvider() {
    override fun onCreate() = true
    override fun queryRoots(projection: Array<out String>?) = MatrixCursor(arrayOf("root_id"))
    override fun isChildDocument(parentDocumentId: String, documentId: String) = true
    override fun queryDocument(documentId: String, projection: Array<out String>?) = rows(projection, listOf(file(documentId)))
    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?) = rows(projection, file(parentDocumentId).listFiles()!!.toList())
    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor = ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode))
    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String) = displayName.also { File(file(parentDocumentId), it).createNewFile() }
    override fun deleteDocument(documentId: String) { file(documentId).delete() }

    private fun file(id: String): File = if (id == "Backups") folder else File(folder, id)

    private fun rows(projection: Array<out String>?, files: List<File>) = MatrixCursor(projection ?: arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)).apply {
        for (file in files) newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, file.name)
            add(Document.COLUMN_DISPLAY_NAME, if (file == folder) "Backups" else file.name)
        }
    }

    companion object {
        const val AUTHORITY = "app.cadans.test.files"
        lateinit var folder: File
    }
}

class AutoBackupTest : AppTest() {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uri = DocumentsContract.buildTreeDocumentUri(FolderProvider.AUTHORITY, "Backups")
    private val files get() = FolderProvider.folder.list().orEmpty().sorted()

    private fun offerFolder() {
        FolderProvider.folder = Files.createTempDirectory("backups").toFile()
        val info = ProviderInfo().apply {
            authority = FolderProvider.AUTHORITY
            exported = true
            grantUriPermissions = true
            readPermission = android.Manifest.permission.MANAGE_DOCUMENTS
            writePermission = android.Manifest.permission.MANAGE_DOCUMENTS
        }
        Robolectric.buildContentProvider(FolderProvider::class.java).create(info)
    }

    @Test
    fun aBackupInAPickedFolderCanBeRestored() = runBlocking {
        offerFolder()
        val app = Harness().apply { fill() }
        val auto = app.core.autoBackup
        assertEquals("Backups", PickedFolder(context, uri).name)
        auto.turnOn("correct horse", uri.toString(), "Backups")
        assertTrue(app.core.backUp(context))
        assertTrue(files.single().startsWith("cadans-auto-"))
        val restored = Harness().core.backup.restore(File(FolderProvider.folder, files.single()).readText(), "correct horse")
        assertTrue(restored.added + restored.alreadyThere > 100)

        FolderProvider.folder.deleteRecursively()
        app.now.time += 24 * 3_600_000
        assertFalse(app.core.backUp(context), "The folder is gone, and that has to be told")
        assertNull(PickedFolder(context, uri).names())
        app.show(Route.Backup)
        ui.onNodeWithText(app.core.texts()[T.AutoBackupFails]).assertIsDisplayed()
        shoot("backup-auto")
    }

    @Test
    fun oldFilesInThePickedFolderAreRemoved() = runBlocking {
        offerFolder()
        val app = Harness()
        app.core.autoBackup.turnOn("correct horse", uri.toString(), "Backups")
        File(FolderProvider.folder, "holiday.jpg").writeText("x")
        repeat(9) {
            assertTrue(app.core.backUp(context))
            app.now.time += 60_000
        }
        assertEquals(8, files.size, files.joinToString())
        assertTrue("holiday.jpg" in files)
    }
}
