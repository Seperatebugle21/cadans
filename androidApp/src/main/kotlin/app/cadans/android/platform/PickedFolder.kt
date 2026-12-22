package app.cadans.android.platform

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import app.cadans.app.AppCore
import app.cadans.sync.BackupFolder

/** A folder that the user picked in the file picker of Android, on the phone, a card or in an app that offers folders. */
class PickedFolder(context: Context, private val tree: Uri) : BackupFolder {
    private val resolver = context.contentResolver
    private val root get() = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    private val children get() = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    val name: String get() = attempt { resolver.query(root, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } } ?: tree.lastPathSegment.orEmpty()

    override fun names(): List<String>? = attempt { list { it.getString(1) } }

    override fun write(name: String, text: String): Boolean = attempt {
        // With a type that Android does not know, it leaves the name as it is.
        val file = DocumentsContract.createDocument(resolver, root, "application/octet-stream", name) ?: return@attempt false
        val bytes = text.encodeToByteArray()
        resolver.openOutputStream(file, "wt")?.use { it.write(bytes) }
        val good = resolver.openInputStream(file)?.use { it.readBytes() }.contentEquals(bytes)
        if (!good) DocumentsContract.deleteDocument(resolver, file)
        good
    } ?: false

    override fun delete(name: String): Boolean = attempt {
        val id = list { row -> row.getString(0).takeIf { row.getString(1) == name } }?.firstNotNullOfOrNull { it } ?: return@attempt false
        DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
    } ?: false

    private fun <R> list(read: (Cursor) -> R): List<R>? =
        resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null)?.use { rows -> buildList { while (rows.moveToNext()) add(read(rows)) } }

    /** Other apps answer here, so anything can go wrong: a card that was taken out, a permission that was withdrawn, a full disk. */
    private fun <R> attempt(action: () -> R): R? = try {
        action()
    } catch (_: Exception) {
        null
    }

    companion object {
        /** Asks Android to remember the permission, also after a restart. */
        fun keep(context: Context, tree: Uri) =
            context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

        fun release(context: Context, tree: Uri) {
            val held = context.contentResolver.persistedUriPermissions.any { it.uri == tree }
            if (held) context.contentResolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }
}

suspend fun AppCore.backUp(context: Context): Boolean = autoBackup.state?.let { autoBackup.run(PickedFolder(context, it.folder.toUri())) } ?: false
