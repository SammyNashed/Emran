package io.github.sammynashed.emran.data.khatmah

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupKhatmahTest {

    private val ali = Member("AB123", "Ali", 3)
    private val sara = Member("CD345", "Sara", 7)
    private val omar = Member("EF567", "Omar", 1)

    private fun base() = GroupKhatmah("g1", "Family").withMember(ali).withMember(sara).withMember(omar)

    // ---- ownership: a taken juz is theirs ------------------------------------------------

    @Test
    fun taken_juz_cannot_be_taken_by_someone_else() {
        val g = base().take(5, ali.id, 100)!!
        assertNull("Sara can not take Ali's juz", g.take(5, sara.id, 200))
        assertNull("nor mark it finished", g.finish(5, sara.id, 200))
        assertNull("nor discard it", g.discard(5, sara.id, 200))
        assertEquals(ali.id, g.holder(5)?.by)
    }

    @Test
    fun finished_juz_stays_with_its_owner_and_cannot_be_taken() {
        val g = base().take(5, ali.id, 100)!!.finish(5, ali.id, 300)!!
        assertTrue(g.isDone(5))
        assertNull(g.take(5, sara.id, 400))
        assertNull(g.mark(5, JuzState.READING, sara.id, 400))
        assertEquals(ali.id, g.holder(5)?.by)
        assertEquals(1, g.doneBy(ali.id))
    }

    @Test
    fun owner_can_discard_and_then_someone_else_can_take_it() {
        val g = base().take(5, ali.id, 100)!!.discard(5, ali.id, 200)!!
        assertEquals(JuzState.NONE, g.state(5))
        assertTrue(g.canTake(5))
        val s = g.take(5, sara.id, 300)!!
        assertEquals(sara.id, s.holder(5)?.by)
    }

    @Test
    fun owner_can_discard_a_finished_juz_too() {
        val g = base().take(5, ali.id, 100)!!.finish(5, ali.id, 200)!!.discard(5, ali.id, 300)!!
        assertEquals(0, g.doneCount)
        assertTrue(g.canTake(5))
    }

    @Test
    fun a_new_take_never_removes_anyones_stats() {
        var g = base().take(1, ali.id, 10)!!.finish(1, ali.id, 20)!!.take(2, ali.id, 30)!!
        g = g.take(3, sara.id, 40)!!
        // Sara tries to grab everything Ali holds: nothing changes
        for (j in 1..2) assertNull(g.take(j, sara.id, 50))
        assertEquals(1, g.doneBy(ali.id))
        assertEquals(1, g.readingBy(ali.id))
        assertEquals(1, g.readingBy(sara.id))
    }

    // ---- merging two phones --------------------------------------------------------------

    @Test
    fun merge_keeps_every_members_own_claims() {
        val a = base().take(1, ali.id, 100)!!
        val b = base().take(2, sara.id, 110)!!
        val m = a.merge(b)
        assertEquals(ali.id, m.holder(1)?.by)
        assertEquals(sara.id, m.holder(2)?.by)
        assertEquals(m, b.merge(a))
    }

    @Test
    fun two_members_took_the_same_juz_offline_the_earlier_one_keeps_it() {
        val a = base().take(7, ali.id, 100)!!
        val b = base().take(7, sara.id, 150)!!
        val m = a.merge(b)
        assertEquals(ali.id, m.holder(7)?.by)
        assertEquals("order of merging does not matter", m.holder(7), b.merge(a).holder(7))
        // Sara's phone then drops her lost claim, so it can not come back if Ali discards
        val sarasPhone = m.withoutLostClaims(sara.id, 200)
        assertEquals(JuzState.NONE, sarasPhone.claims[7]!![sara.id]!!.state)
        val aliDiscards = sarasPhone.discard(7, ali.id, 300)!!
        assertTrue("juz 7 is free again, not silently Sara's", aliDiscards.canTake(7))
    }

    @Test
    fun a_late_claim_does_not_beat_an_earlier_one_even_if_it_arrives_last() {
        val ali1 = base().take(9, ali.id, 100)!!
        val sara1 = base().take(9, sara.id, 500)!!
        assertEquals(ali.id, sara1.merge(ali1).holder(9)?.by)
        assertEquals(ali.id, ali1.merge(sara1).holder(9)?.by)
    }

    @Test
    fun release_then_claim_by_someone_else_is_respected_whatever_the_merge_order() {
        // Ali took at 100, discarded at 200, Sara took at 300.
        val aliPhone = base().take(4, ali.id, 100)!!.discard(4, ali.id, 200)!!
        val saraPhone = aliPhone.take(4, sara.id, 300)!!
        val stale = base().take(4, ali.id, 100)!! // a copy from before the discard
        for (m in listOf(stale.merge(saraPhone), saraPhone.merge(stale), aliPhone.merge(saraPhone).merge(stale))) {
            assertEquals(sara.id, m.holder(4)?.by)
        }
    }

    @Test
    fun a_members_own_newest_change_wins() {
        val a = base().take(3, ali.id, 100)!!
        val b = a.finish(3, ali.id, 200)!!
        assertEquals(JuzState.DONE, a.merge(b).state(3))
        assertEquals(JuzState.DONE, b.merge(a).state(3))
        val c = b.discard(3, ali.id, 300)!!
        assertEquals(JuzState.NONE, b.merge(c).state(3))
    }

    @Test
    fun since_survives_reading_turning_into_finished() {
        val g = base().take(6, ali.id, 100)!!.finish(6, ali.id, 900)!!
        assertEquals(100L, g.claims[6]!![ali.id]!!.since)
        // Sara took it at 500 (offline), after Ali's real first claim: Ali's finished juz still wins
        val m = g.merge(base().take(6, sara.id, 500)!!)
        assertEquals(ali.id, m.holder(6)?.by)
        assertTrue(m.isDone(6))
    }

    // ---- leaving ---------------------------------------------------------------------------

    @Test
    fun a_member_who_left_is_not_listed_but_finished_juz_stay_finished() {
        val g = base().take(1, omar.id, 10)!!.finish(1, omar.id, 20)!!.take(2, omar.id, 30)!!.withLeft(omar.id)
        assertFalse(g.activeMembers.any { it.id == omar.id })
        assertEquals(listOf(ali.id, sara.id), g.activeMembers.map { it.id })
        assertTrue("finished juz stays finished", g.isDone(1))
        assertEquals("the unfinished juz is free again", JuzState.NONE, g.state(2))
        assertTrue(g.canTake(2))
    }

    @Test
    fun leaving_survives_a_merge_with_an_old_copy() {
        val old = base().take(2, omar.id, 30)!!
        val now = old.withLeft(omar.id)
        assertFalse(old.merge(now).activeMembers.any { it.id == omar.id })
        assertFalse(now.merge(old).activeMembers.any { it.id == omar.id })
        assertTrue(now.merge(old).canTake(2))
    }

    @Test
    fun a_member_who_left_can_not_take_juz() {
        assertNull(base().withLeft(omar.id).take(8, omar.id, 100))
    }

    // ---- statistics: group vs me -----------------------------------------------------------

    @Test
    fun statistics_are_per_person_and_per_group() {
        var g = base()
        g = g.take(1, ali.id, 1)!!.finish(1, ali.id, 2)!!
        g = g.take(2, ali.id, 3)!!
        g = g.take(3, sara.id, 4)!!.finish(3, sara.id, 5)!!
        g = g.take(4, sara.id, 6)!!
        g = g.take(5, sara.id, 7)!!
        assertEquals(2, g.doneCount)
        assertEquals(3, g.readingCount)
        assertEquals(25, g.freeCount)
        assertEquals(1, g.doneBy(ali.id)); assertEquals(1, g.readingBy(ali.id))
        assertEquals(1, g.doneBy(sara.id)); assertEquals(2, g.readingBy(sara.id))
        assertEquals(0, g.doneBy(omar.id)); assertEquals(0, g.readingBy(omar.id))
        assertEquals(listOf(1, 2), g.heldBy(ali.id))
    }

    @Test
    fun complete_when_all_thirty_are_finished() {
        var g = base()
        for (j in 1..30) {
            val who = if (j % 2 == 0) ali.id else sara.id
            g = g.take(j, who, j.toLong())!!.finish(j, who, 100L + j)!!
        }
        assertTrue(g.isComplete)
        assertEquals(15, g.doneBy(ali.id))
    }

    // ---- share code ------------------------------------------------------------------------

    @Test
    fun code_round_trips_with_claims_and_leavers() {
        val g = base().take(1, ali.id, 10)!!.finish(1, ali.id, 20)!!.take(2, sara.id, 30)!!.take(3, omar.id, 40)!!.withLeft(omar.id)
        val back = GroupKhatmahCode.decode(GroupKhatmahCode.encode(g)).getOrThrow()
        assertEquals(g, back)
    }

    @Test
    fun an_older_code_without_since_still_decodes() {
        val body = "g|g1|Family\nm|AB123|Ali|3\nj|1|1|500|AB123\nj|2|2|600|AB123"
        val crc = java.util.zip.CRC32().also { it.update(body.toByteArray()) }.value
        val code = "EK1:$body~" + "%08x".format(crc)
        val g = GroupKhatmahCode.decode(code).getOrThrow()
        assertTrue(g.isDone(1))
        assertEquals(JuzState.READING, g.state(2))
        assertEquals(500L, g.claims[1]!!["AB123"]!!.since)
    }

    @Test
    fun a_damaged_code_is_refused() {
        val code = GroupKhatmahCode.encode(base().take(1, ali.id, 1)!!)
        assertNotNull(GroupKhatmahCode.decode(code).getOrNull())
        assertNull(GroupKhatmahCode.decode(code.replace("Ali", "Alx")).getOrNull())
        assertNull(GroupKhatmahCode.decode("hello").getOrNull())
    }

    @Test
    fun members_with_the_same_name_get_told_apart() {
        val g = GroupKhatmah("g", "x").withMember(Member("AAAAA", "Sam", 1)).withMember(Member("BBBBB", " sam", 2)).withMember(Member("CCCCC", "Zed", 3))
        val n = g.displayNames()
        assertEquals("Sam · AAAAA", n["AAAAA"]); assertEquals(" sam · BBBBB", n["BBBBB"]); assertEquals("Zed", n["CCCCC"])
    }
}
