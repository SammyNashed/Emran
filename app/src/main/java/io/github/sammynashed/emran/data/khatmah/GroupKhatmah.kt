package io.github.sammynashed.emran.data.khatmah

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.CRC32

/**
 * A friends' khatmah: the 30 juz are shared out between the members of a group.
 *
 * Rules (they are the whole point of this file):
 *  - A juz belongs to whoever took it first. Once taken (reading or finished) nobody else can take it,
 *    until its owner discards it. Finishing a juz never frees it.
 *  - Every member writes only their own claims, so two phones can never overwrite each other.
 *    Copies merge per member per juz (newest change of that member wins), and the owner of a juz is
 *    worked out from all claims: the earliest [Claim.since] among the live ones. If two members took
 *    the same juz while offline, the earlier one keeps it and the other's claim is dropped
 *    ([withoutLostClaims]).
 *  - Leaving is permanent: the member disappears from the group's list, their reading juz go back to
 *    free, the juz they finished stay finished.
 *
 * Offline-first: the whole group travels as a share code (copy/paste) or through the sync relay.
 * Pure Kotlin on purpose: no Android imports, so it is unit-testable on the JVM.
 */
data class Member(
    /** Short random id, [ID_LENGTH] chars from [ID_ALPHABET]. Never changes. */
    val id: String,
    val name: String,
    /** Index into the colour set, 0 until [AVATAR_COUNT] (kept as "avatar" so old codes still decode). */
    val avatar: Int,
) {
    init {
        require(id.length == ID_LENGTH) { "bad member id" }
        require(avatar in 0 until AVATAR_COUNT) { "avatar out of range: $avatar" }
    }

    companion object {
        const val AVATAR_COUNT = 12
        const val ID_LENGTH = 5
        const val ID_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    }
}

/** Where a juz is: nobody on it, someone reading it, or finished. */
enum class JuzState { NONE, READING, DONE }

/** One member's own mark on one juz. Only that member ever writes it. */
data class Claim(
    val state: JuzState,
    /** Epoch millis of this member's latest change. The newest of a member's own changes wins in a merge. */
    val at: Long,
    /** When this member first took the juz (kept while reading turns into finished). The earliest decides who owns it. */
    val since: Long,
)

/** Who holds a juz right now and how far they are. */
data class Holder(val by: String, val state: JuzState, val at: Long)

data class GroupKhatmah(
    val id: String,
    val name: String,
    /** Key = [Member.id]. Includes members who left (their finished juz keep a name); use [activeMembers] for lists. */
    val members: Map<String, Member> = emptyMap(),
    /** juz number 1..30 -> (member id -> that member's claim). */
    val claims: Map<Int, Map<String, Claim>> = emptyMap(),
    /** Members who left for good. */
    val left: Set<String> = emptySet(),
) {
    /** Members still in the group, in the order they joined the map. */
    val activeMembers: List<Member> get() = members.values.filter { it.id !in left }

    /** The member who holds [juz], or null when it is free. */
    fun holder(juz: Int): Holder? {
        val mine = claims[juz] ?: return null
        val live = mine.filter { (who, c) ->
            c.state != JuzState.NONE && !(who in left && c.state == JuzState.READING) // a leaver's unfinished juz is free again
        }
        val best = live.entries.minWithOrNull(compareBy<Map.Entry<String, Claim>>({ it.value.since }, { it.key })) ?: return null
        return Holder(best.key, best.value.state, best.value.at)
    }

    fun state(juz: Int): JuzState = holder(juz)?.state ?: JuzState.NONE

    fun isDone(juz: Int): Boolean = state(juz) == JuzState.DONE

    val doneCount: Int get() = JUZ_RANGE.count { isDone(it) }

    val readingCount: Int get() = JUZ_RANGE.count { state(it) == JuzState.READING }

    val freeCount: Int get() = JUZ_COUNT - doneCount - readingCount

    val isComplete: Boolean get() = doneCount == JUZ_COUNT

    /** Juz [memberId] holds and has finished. */
    fun doneBy(memberId: String): Int = JUZ_RANGE.count { holder(it)?.let { h -> h.by == memberId && h.state == JuzState.DONE } == true }

    /** Juz [memberId] holds and is still reading. */
    fun readingBy(memberId: String): Int = JUZ_RANGE.count { holder(it)?.let { h -> h.by == memberId && h.state == JuzState.READING } == true }

    /** Juz [memberId] holds, finished or not. */
    fun heldBy(memberId: String): List<Int> = JUZ_RANGE.filter { holder(it)?.by == memberId }

    /** True when [memberId] may take [juz] (it is free). */
    fun canTake(juz: Int): Boolean = juz in JUZ_RANGE && holder(juz) == null

    /**
     * Sets [juz] to [state] for [memberId]. Allowed only when the juz is free or already theirs; otherwise null
     * (somebody else's juz can never be taken over). [JuzState.NONE] discards a juz they hold.
     */
    fun mark(juz: Int, state: JuzState, memberId: String, now: Long): GroupKhatmah? {
        if (juz !in JUZ_RANGE || memberId in left) return null
        val h = holder(juz)
        if (h != null && h.by != memberId) return null
        val mine = claims[juz]?.get(memberId)
        val since = if (h == null || mine == null || mine.state == JuzState.NONE) now else mine.since
        if (h == null && state == JuzState.NONE) return this // nothing to discard
        return withClaim(juz, memberId, Claim(state, now, since))
    }

    fun take(juz: Int, memberId: String, now: Long) = if (canTake(juz)) mark(juz, JuzState.READING, memberId, now) else null
    fun finish(juz: Int, memberId: String, now: Long) = mark(juz, JuzState.DONE, memberId, now)
    fun discard(juz: Int, memberId: String, now: Long) = mark(juz, JuzState.NONE, memberId, now)

    private fun withClaim(juz: Int, memberId: String, claim: Claim): GroupKhatmah =
        copy(claims = claims + (juz to ((claims[juz] ?: emptyMap()) + (memberId to claim))))

    /**
     * After a merge: any claim of mine on a juz that someone else holds (we both took it while offline and they were
     * first) is dropped, so it can not come back as "mine" if the other person later discards it.
     */
    fun withoutLostClaims(memberId: String, now: Long): GroupKhatmah {
        var g = this
        for (juz in JUZ_RANGE) {
            val mine = g.claims[juz]?.get(memberId) ?: continue
            if (mine.state == JuzState.NONE) continue
            val h = g.holder(juz)
            if (h != null && h.by != memberId) g = g.withClaim(juz, memberId, mine.copy(state = JuzState.NONE, at = now))
        }
        return g
    }

    /** [memberId] leaves for good: out of the list, their unfinished juz are free again, their finished juz stay. */
    fun withLeft(memberId: String): GroupKhatmah = copy(left = left + memberId)

    /**
     * What to show as each member's name. Usually just the name; when two members share a
     * name (case and spacing ignored), each of them gets " · <id>" so they can be told apart.
     */
    fun displayNames(): Map<String, String> {
        val counts = members.values.groupingBy { it.name.trim().lowercase() }.eachCount()
        return members.values.associate { m ->
            val clash = (counts[m.name.trim().lowercase()] ?: 0) > 1
            m.id to if (clash) "${m.name} · ${m.id}" else m.name
        }
    }

    fun withMember(member: Member): GroupKhatmah = copy(members = members + (member.id to member))

    /** Per member per juz: the newer change wins; members and the "left" list are united. Both sides must be the same group. */
    fun merge(other: GroupKhatmah): GroupKhatmah {
        require(other.id == id) { "different groups: $id vs ${other.id}" }
        val merged = HashMap<Int, Map<String, Claim>>()
        for (juz in claims.keys + other.claims.keys) {
            val a = claims[juz].orEmpty()
            val b = other.claims[juz].orEmpty()
            merged[juz] = (a.keys + b.keys).associateWith { who ->
                val x = a[who]
                val y = b[who]
                when {
                    x == null -> y!!
                    y == null -> x
                    else -> newer(x, y)
                }
            }
        }
        val mergedName = if (name.isBlank()) other.name else name
        return GroupKhatmah(id, mergedName, other.members + members, merged, left + other.left)
    }

    companion object {
        const val JUZ_COUNT = 30
        val JUZ_RANGE = 1..JUZ_COUNT

        /** Deterministic tie-break between two versions of the SAME member's claim: later change, then further along, then earlier start. */
        internal fun newer(a: Claim, b: Claim): Claim {
            if (a.at != b.at) return if (a.at > b.at) a else b
            if (a.state != b.state) return if (a.state.ordinal > b.state.ordinal) a else b
            return if (a.since <= b.since) a else b
        }
    }
}

/**
 * Share code format:  `EK1:<body>~<crc32 hex, 8 chars>`
 * body = records joined by '\n'; a record = fields joined by '|'. Text values are
 * URL-encoded, so raw '\n' '|' '~' never appear inside a value. Records:
 *   g|<groupId>|<groupName>                                  (always first)
 *   m|<memberId>|<memberName>|<avatar>                       (one per member)
 *   l|<memberId>                                             (one per member who left)
 *   j|<juz>|<state 0 none, 1 done, 2 reading>|<at>|<memberId>|<since>   (one per member claim)
 * An older 5-field `j` record (no `since`) still decodes: since = at.
 * The CRC catches a mistyped or half-pasted code before it can corrupt a group.
 */
object GroupKhatmahCode {
    private const val PREFIX = "EK1:"

    fun encode(group: GroupKhatmah): String {
        val records = mutableListOf("g|${enc(group.id)}|${enc(group.name)}")
        for (m in group.members.values.sortedBy { it.id }) {
            records += "m|${enc(m.id)}|${enc(m.name)}|${m.avatar}"
        }
        for (who in group.left.sorted()) records += "l|${enc(who)}"
        for (juz in group.claims.keys.sorted()) {
            for ((who, c) in group.claims.getValue(juz).entries.sortedBy { it.key }) {
                val s = when (c.state) { JuzState.DONE -> 1; JuzState.READING -> 2; JuzState.NONE -> 0 }
                records += "j|$juz|$s|${c.at}|${enc(who)}|${c.since}"
            }
        }
        val body = records.joinToString("\n")
        return PREFIX + body + "~" + crc(body)
    }

    /** Returns the group, or a failure saying why the code is not usable. */
    fun decode(code: String): Result<GroupKhatmah> = runCatching {
        // An invite carries the group's sync key after '#' (KhatmahSync); the code itself is what comes before it.
        val trimmed = code.trim().substringBefore('#').trim()
        require(trimmed.startsWith(PREFIX)) { "not a khatmah code" }
        val rest = trimmed.removePrefix(PREFIX)
        val cut = rest.lastIndexOf('~')
        require(cut >= 0) { "code is cut off" }
        val body = rest.substring(0, cut)
        require(rest.substring(cut + 1).equals(crc(body), ignoreCase = true)) {
            "code is damaged: check it was copied in full"
        }
        // Records split on '\n', fields on '|'. Raw '\n' and '|' never occur inside a value (URL-encoded).
        val records = body.split('\n')
        val head = records.firstOrNull()?.split('|') ?: error("empty code")
        require(head.size == 3 && head[0] == "g") { "code has no group" }
        val id = dec(head[1])
        val name = dec(head[2])
        val members = HashMap<String, Member>()
        val claims = HashMap<Int, MutableMap<String, Claim>>()
        val left = HashSet<String>()
        for (f in records.drop(1)) {
            val v = f.split('|')
            when (v[0]) {
                "m" -> {
                    require(v.size == 4) { "bad member entry" }
                    val m = Member(dec(v[1]), dec(v[2]), v[3].toInt())
                    members[m.id] = m
                }
                "l" -> {
                    require(v.size == 2) { "bad left entry" }
                    left += dec(v[1])
                }
                "j" -> {
                    require(v.size == 5 || v.size == 6) { "bad juz entry" }
                    val juz = v[1].toInt()
                    require(juz in GroupKhatmah.JUZ_RANGE) { "juz out of range: $juz" }
                    val state = when (v[2]) { "1" -> JuzState.DONE; "2" -> JuzState.READING; else -> JuzState.NONE }
                    val at = v[3].toLong()
                    val since = if (v.size == 6) v[5].toLong() else at
                    claims.getOrPut(juz) { HashMap() }[dec(v[4])] = Claim(state, at, since)
                }
                else -> error("unknown entry")
            }
        }
        GroupKhatmah(id, name, members, claims, left)
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    private fun dec(s: String): String = URLDecoder.decode(s, "UTF-8")

    private fun crc(s: String): String {
        val c = CRC32()
        c.update(s.toByteArray(Charsets.UTF_8))
        return "%08x".format(c.value)
    }
}
