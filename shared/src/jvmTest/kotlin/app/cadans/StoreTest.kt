package app.cadans

import app.cadans.model.Metric
import app.cadans.model.WaterLog
import app.cadans.store.HybridClock
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.sync.Backup
import app.cadans.sync.NotABackupException
import app.cadans.sync.WrongSecretException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoreTest {
    private val now = TestNow()
    private val store = RecordStore(userDriver(), now)
    private val shelves = Shelves(now)

    private fun water(id: String, ml: Int) = WaterLog(id, now.today(), ml, now.ms())

    @Test
    fun clocksKeepRisingWhenTheWallClockJumpsBack() {
        val clock = HybridClock(now, "aaaaaaaa")
        val first = clock.tick()
        now.time -= 60_000
        val second = clock.tick()
        assertTrue(second > first)
        clock.observe("999999999999999-0000-bbbbbbbb")
        val afterwards = HybridClock.parse(clock.tick())!!.first
        assertTrue(afterwards < now.time + 3_600_000, "A clock from the far future must not take over")
    }

    @Test
    fun aClockSurvivesARestart() {
        val driver = userDriver()
        RecordStore(driver, now).save(shelves.water, water("1", 200))
        val before = RecordStore(driver, now).snapshot().single().clock
        now.time -= 3_600_000
        RecordStore(driver, now).save(shelves.water, water("1", 300))
        assertTrue(RecordStore(driver, now).snapshot().single().clock > before)
    }

    @Test
    fun deletedItemsCanBeRestoredForThirtyDays() {
        store.save(shelves.water, water("1", 200))
        store.delete(shelves.water, "1")
        assertNull(store.get(shelves.water, "1"))
        assertEquals(1, store.trash().size)
        store.restore("water_log", "1")
        assertEquals(200, store.get(shelves.water, "1")?.millilitres)
        store.delete(shelves.water, "1")
        now.advanceDays(31)
        assertTrue(store.trash().isEmpty())
    }

    @Test
    fun cleaningUpNeverDropsDeletionsThatWereNotSyncedYet() {
        store.save(shelves.water, water("1", 200))
        store.delete(shelves.water, "1")
        now.advanceDays(40)
        store.cleanUp()
        assertEquals(1, store.snapshot().size)
        store.confirm(store.pending(10))
        store.cleanUp()
        assertEquals(0, store.snapshot().size)
    }

    @Test
    fun confirmingAnOldVersionKeepsTheNewOnePending() {
        store.save(shelves.water, water("1", 200))
        val uploading = store.pending(10)
        store.save(shelves.water, water("1", 250))
        store.confirm(uploading)
        assertEquals(1, store.pendingCount())
    }

    @Test
    fun theRevisionRisesOnEveryChange() {
        val before = store.revision.value
        store.save(shelves.water, water("1", 200))
        store.delete(shelves.water, "1")
        assertEquals(before + 2, store.revision.value)
    }

    @Test
    fun backupsRestoreOnAnotherDeviceAndRepeatHarmlessly() = runTest {
        store.save(shelves.water, water("1", 200))
        store.save(shelves.water, water("2", 300))
        store.delete(shelves.water, "2")
        val file = Backup(store).create("correct horse")
        assertFalse("water" in file || "200" in file.substringBefore("body"), "Contents must not be readable")

        val other = RecordStore(userDriver(), now)
        assertEquals(2, Backup(other).restore(file, "correct horse").added)
        assertEquals(200, other.get(shelves.water, "1")?.millilitres)
        assertNull(other.get(shelves.water, "2"))
        assertEquals(2, Backup(other).restore(file, "correct horse").alreadyThere)
    }

    @Test
    fun restoringAnOldBackupKeepsNewerData() = runTest {
        store.save(shelves.water, water("1", 200))
        val file = Backup(store).create("correct horse")
        store.save(shelves.water, water("1", 999))
        assertEquals(1, Backup(store).restore(file, "correct horse").keptNewer)
        assertEquals(999, store.get(shelves.water, "1")?.millilitres)
    }

    @Test
    fun damagedOrForeignBackupsAreRefused() = runTest {
        store.save(shelves.water, water("1", 200))
        val file = Backup(store).create("correct horse")
        assertFailsWith<WrongSecretException> { Backup(store).restore(file, "wrong horse!") }
        val body = file.substringAfter("\"body\":\"").substringBefore('"')
        val flipped = body.replaceRange(40, 41, if (body[40] == 'A') "B" else "A")
        assertFailsWith<WrongSecretException> { Backup(store).restore(file.replace(body, flipped), "correct horse") }
        assertFailsWith<NotABackupException> { Backup(store).restore("{\"hello\":1}", "correct horse") }
        assertFailsWith<NotABackupException> { Backup(store).restore("not json", "correct horse") }
        assertFailsWith<IllegalArgumentException> { Backup(store).create("short") }
    }

    @Test
    fun theExportIsReadableAndLeavesOutTheTrash() {
        val core = core(now)
        core.health.add(Metric.Weight, 81.5, now.today())
        val gone = core.health.add(Metric.Waist, 90.0, now.today())
        core.health.delete(gone.id)
        val text = core.backup.export()
        assertTrue("81.5" in text && "Waist" !in text)
    }
}
