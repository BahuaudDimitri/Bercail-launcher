package io.github.bahuauddimitri.bercail.core.domain.companion

/**
 * What a Claude Code session on the PC is doing, as the PC sends it. [wire] is the word of the contract; [word] is
 * what the screen saver says, none for [Off], which turns the screen dark.
 */
enum class CompanionState(val wire: String, val word: String?) {
    Work("work", "travaille"),
    Wait("wait", "t'attend"),
    Done("done", "a fini"),
    Fail("fail", "a échoué"),
    Off("off", null)
}

/** What a working session on the PC is doing right now, when the PC tells. */
enum class CompanionWork(val wire: String) {
    Read("read"),
    Think("think"),
    Code("code")
}

/**
 * One line from the PC: [id] is the start of the SHA-256 of the session, [name] the name of its folder, cut to
 * [MAX_NAME_LENGTH] characters. [work] is the current activity while [state] is [CompanionState.Work], and
 * [subagents] the number of active subagents (up to [MAX_SUBAGENTS]). Never a prompt, a piece of code or a full path.
 */
data class CompanionMessage(
    val id: String,
    val name: String,
    val state: CompanionState,
    val work: CompanionWork? = null,
    val subagents: Int = 0
)

/** Longest line read: the whole list of sessions fits well under it; anything longer is not from the PC. */
const val MAX_LINE_LENGTH = 1024

/** Longest folder name shown. */
const val MAX_NAME_LENGTH = 12

/** Most sessions read from one line: more would not fit as witnesses under the face. */
const val MAX_SESSIONS = 6

/** Most active subagents kept for one session. */
const val MAX_SUBAGENTS = 9

private val ID = Regex("[0-9a-fA-F]{8}")

/**
 * Reads one session of the contract: a flat JSON object whose values are strings. Anything else (a broken line, an
 * unknown state, an id that is not 8 hexadecimal characters, a missing field) gives nothing.
 */
fun companionMessageOf(line: String): CompanionMessage? =
    line.takeIf { it.length <= MAX_LINE_LENGTH }?.let { Json(it).read() }?.let(::messageOf)

/**
 * Reads one line of the PC: the list of its open sessions, `{"sessions":[{"id","name","state"}, …]}`, the most
 * recent first. The PC keeps the list, the phone only shows it: an empty list means no session is open. A line of a
 * single session (the first contract) gives a list of one, or an empty list for « off ». A session whose state is
 * « off » is left out; past [MAX_SESSIONS], the oldest are. Anything else, or one broken session, gives nothing.
 */
fun companionSessionsOf(line: String): List<CompanionMessage>? {
    val read = line.takeIf { it.length <= MAX_LINE_LENGTH }?.let { Json(it).read() }
    val sessions = messageOf(read)?.let(::listOf) ?: listOf(read).sessions()
    return sessions?.filter { it.state != CompanionState.Off }?.take(MAX_SESSIONS)
}

/** The sessions of `{"sessions":[…]}`, or null if the line is not that, or if one of them is broken. */
private fun List<Any?>.sessions(): List<CompanionMessage>? {
    val items = (single() as? Map<*, *>)?.takeIf { it.keys == setOf(SESSIONS) }?.get(SESSIONS) as? List<*>
    val messages = items?.mapNotNull(::messageOf)
    return messages?.takeIf { it.size == items.size }
}

private const val SESSIONS = "sessions"

private fun messageOf(value: Any?): CompanionMessage? {
    val fields = (value as? Map<*, *>)?.takeIf { map -> map.values.all { it is String } }
    val id = (fields?.get("id") as? String)?.takeIf(ID::matches)
    val name = (fields?.get("name") as? String)?.take(MAX_NAME_LENGTH)
    val state = CompanionState.entries.firstOrNull { it.wire == fields?.get("state") }
    val work = if (state == CompanionState.Work) {
        CompanionWork.entries.firstOrNull { it.wire == fields?.get("work") }
    } else {
        null
    }
    val subagents = if (state == CompanionState.Work) {
        (fields?.get("subs") as? String)?.toIntOrNull()?.coerceIn(0, MAX_SUBAGENTS) ?: 0
    } else {
        0
    }
    return if (id != null && name != null && state != null) {
        CompanionMessage(id, name, state, work, subagents)
    } else {
        null
    }
}

/**
 * A reader for the little JSON of the contract: objects whose values are strings, objects or arrays of them, and
 * nothing else (no number, no boolean, no null). Gives null at the first oddity.
 */
private class Json(private val text: String) {
    private var at = 0

    fun read(): Any? = try {
        obj().takeIf { skipSpaces() == text.length }
    } catch (_: Malformed) {
        null
    }

    private fun value(): Any {
        skipSpaces()
        return when (text.getOrNull(at)) {
            '{' -> obj()
            '[' -> array()
            else -> string()
        }
    }

    private fun obj(): Map<String, Any> {
        val fields = mutableMapOf<String, Any>()
        expect('{')
        if (!take('}')) {
            do {
                val key = string()
                expect(':')
                fields[key] = value()
            } while (take(','))
            expect('}')
        }
        return fields
    }

    private fun array(): List<Any> {
        val items = mutableListOf<Any>()
        expect('[')
        if (!take(']')) {
            do items += value() while (take(','))
            expect(']')
        }
        return items
    }

    private fun expect(char: Char) {
        if (!take(char)) throw Malformed()
    }

    private fun take(char: Char): Boolean {
        skipSpaces()
        return (at < text.length && text[at] == char).also { if (it) at++ }
    }

    private fun skipSpaces(): Int {
        while (at < text.length && text[at].isWhitespace()) at++
        return at
    }

    private fun string(): String {
        expect('"')
        val value = StringBuilder()
        while (true) {
            when (val char = next()) {
                '"' -> return value.toString()
                '\\' -> value.append(escaped())
                else -> value.append(char)
            }
        }
    }

    private fun next(): Char = if (at < text.length) text[at++] else throw Malformed()

    private fun escaped(): Char = when (val char = next()) {
        '"', '\\', '/' -> char
        'n' -> '\n'
        't' -> '\t'
        'r' -> '\r'
        'b' -> '\b'
        'f' -> '\u000C'
        'u' -> unicode()
        else -> throw Malformed()
    }

    private fun unicode(): Char {
        val digits = text.substring(at, minOf(at + HEX_DIGITS, text.length))
        val code = digits.takeIf { it.length == HEX_DIGITS && it.all(Char::isHexDigit) }?.toInt(radix = 16)
        at += HEX_DIGITS
        return code?.toChar() ?: throw Malformed()
    }

    /** Thrown at the first character that does not fit; [read] turns it into null. */
    private class Malformed : Exception()

    private companion object {
        const val HEX_DIGITS = 4
    }
}

private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
