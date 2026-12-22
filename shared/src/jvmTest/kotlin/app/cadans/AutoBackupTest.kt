package app.cadans

import app.cadans.store.Days
import app.cadans.sync.AutoBackup
import app.cadans.sync.Backup
import app.cadans.sync.BackupFolder
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MemoryFolder : BackupFolder {
    val files = sortedMapOf<String, String>()
    var reachable = true
    override fun names() = files.keys.toList().takeIf { reachable }
    override fun write(name: String, text: String) = reachable.also { if (it) files[name] = text }
    override fun delete(name: String) = files.remove(name) != null
}

class AutoBackupTest {
    private val now = TestNow()
    private val core = core(now, TestPlatform())
    private val auto = core.autoBackup
    private val folder = MemoryFolder()

    private fun drink() = core.nutrition.addWater(200, core.store.now.today())

    @Test
    fun aDayWithChangesGetsOneBackupThatOpensWithThePassword() = runTest {
        drink()
        assertFalse(auto.due(), "It is off until the user turns it on")
        auto.turnOn("correct horse", "folder", "Backups")
        assertTrue(auto.due())
        assertTrue(auto.run(folder))
        assertFalse(auto.due())
        drink()
        assertFalse(auto.due(), "Once a day is enough")

        now.time += DAY
        assertTrue(auto.due(), "Yesterday something changed after the backup")
        auto.run(folder)
        now.time += DAY
        assertFalse(auto.due(), "Nothing changed since")
        assertEquals(2, folder.files.size)

        val other = core(now, TestPlatform())
        assertTrue(other.backup.restore(folder.files.values.last(), "correct horse").added > 0)
        assertEquals(400, other.nutrition.water(Days.shift(core.store.now.today(), -2)))
        assertFalse("correct horse" in folder.files.values.last())
    }

    @Test
    fun oldFilesGoButOneForEachMonthAndFilesOfOthersStay() = runTest {
        folder.files["holiday.jpg"] = "x"
        folder.files["cadans-2026-01-01.cadans"] = "made by hand"
        folder.files["cadans-auto-0ther123-2020-01-01T10-00.cadans"] = "another device"
        auto.turnOn("correct horse", "folder", "Backups")
        repeat(100) {
            drink()
            assertTrue(auto.run(folder))
            now.time += DAY
        }
        val mine = folder.files.keys.filter { core.store.node in it }
        fun months(files: List<String>) = files.map { it.substringAfter("${core.store.node}-").take(7) }.toSet()
        assertTrue(months(mine).size >= 4, "Each month still has a file: ${mine.joinToString()}")
        assertEquals(AutoBackup.DAYS + (months(mine) - months(mine.takeLast(AutoBackup.DAYS))).size, mine.size, mine.joinToString())
        assertEquals(3, folder.files.size - mine.size)
    }

    @Test
    fun aFolderThatDisappearedIsToldAndTriedAgainLater() = runTest {
        drink()
        auto.turnOn("correct horse", "folder", "Backups")
        auto.run(folder)
        now.time += DAY
        drink()
        folder.reachable = false
        assertFalse(auto.run(folder))
        assertTrue(auto.state!!.failing)
        assertEquals(1, folder.files.size, "The old backup is still there")
        assertFalse(auto.due(), "Not again right away")
        now.time += 2 * HOUR
        assertTrue(auto.due())
        folder.reachable = true
        assertTrue(auto.run(folder))
        assertFalse(auto.state!!.failing)
    }

    @Test
    fun turningItOffForgetsTheKeyAndErasingTheDeviceTurnsItOff() = runTest {
        assertFailsWith<IllegalArgumentException> { auto.turnOn("short", "folder", "Backups") }
        assertNull(auto.state)
        auto.turnOn("correct horse", "folder", "Backups")
        auto.move("other", "Card")
        assertEquals("Card", auto.state?.folderName)
        core.eraseThisDevice()
        assertNull(auto.state)
        assertFalse(auto.run(folder))
        assertTrue(folder.files.isEmpty())
        assertEquals(10, Backup.MIN_PASSWORD)
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
