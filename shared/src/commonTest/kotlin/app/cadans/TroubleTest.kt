package app.cadans

import app.cadans.app.Trouble
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TroubleTest {
    private fun broken(): Trouble = try {
        error("I weigh 74.6 kilos")
    } catch (e: IllegalStateException) {
        Trouble.of(RuntimeException("and slept badly", e), "Activity", "Cadans 0.2.0 (400), Test", stopped = true)
    }

    @Test
    fun saysWhereItWentWrongAndNotWhatSomebodyFilledIn() {
        val trouble = broken()
        assertEquals("RuntimeException < IllegalStateException", trouble.what)
        assertTrue(trouble.message.startsWith("[stopped] RuntimeException < IllegalStateException\nPage: Activity\n\n"), trouble.message)
        assertFalse("74" in trouble.message || "slept" in trouble.message, trouble.message)
        assertTrue(trouble.lines.isNotEmpty())
    }

    @Test
    fun anAdminReadsTheSameBack() {
        val trouble = broken()
        assertEquals(trouble, Trouble.ofMessage(trouble.message, trouble.about))
        assertEquals(trouble, Trouble.read(trouble.toJson(), "another version"))
        assertNull(Trouble.ofMessage("The app does not open", "Cadans"))
        assertNull(Trouble.read("something else", "Cadans"))
        assertNull(Trouble.read("{\"about\": 3", "Cadans"))
    }

    @Test
    fun readsWhatAnIPhoneWritesWhenNothingElseWorks() {
        val written = """
            signal 5
            place Today
            0   Cadans                              0x0000000104f2b1c4 _s6Cadans5StopsC4callyyF + 44
            1   libsystem_platform.dylib            0x00000001f0a1c4d4 _sigtramp + 56
            2   Cadans                              0x0000000104d03a10 ${'$'}s6Cadans11TodayScreenV4bodyQrvg + 1712
            3   SwiftUI                             0x00000001a5d1f1c0 ${'$'}s7SwiftUI11ViewGraphicsV + 92
            4   Cadans                              0x0000000105a11f34 kfun:app.cadans.health.ActivityNote#of(app.cadans.health.ActivityReport){}app.cadans.coach.CoachNote + 512
        """.trimIndent()
        val trouble = assertNotNull(Trouble.read(written, "Cadans 0.2.0 (400), iOS 26.2, iPhone17,1"))
        assertEquals("SIGTRAP", trouble.what)
        assertEquals("Today", trouble.place)
        assertEquals(4, trouble.lines.size, trouble.lines.toString())
        assertEquals("Cadans \$s6Cadans11TodayScreenV4bodyQrvg", trouble.lines[2])
        assertTrue(trouble.lines[3].startsWith("health.ActivityNote#of"), trouble.lines[3])
    }

    @Test
    fun staysWithinWhatTheServerTakes() {
        val frames = List(60) { "$it Cadans 0x0000000104f2b1c4 ${"a".repeat(400)}" }
        val message = Trouble.ofFrames("NSRangeException", frames, null, "Cadans").message
        assertTrue(message.length in 1000..2000, "${message.length}")
    }
}
