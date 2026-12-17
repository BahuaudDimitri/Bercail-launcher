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

/**
 * One line from the PC: [id] is the start of the SHA-256 of the session, [name] the name of its folder, cut to
 * [MAX_NAME_LENGTH] characters. Never a prompt, a piece of code or a full path.
 */
data class CompanionMessage(val id: String, val name: String, val state: CompanionState)

/** Longest line read: the contract fits in a hundred characters; anything longer is not from the PC. */
const val MAX_LINE_LENGTH = 512

/** Longest folder name shown. */
const val MAX_NAME_LENGTH = 12

private val ID = Regex("[0-9a-fA-F]{8}")

/**
 * Reads one line of the contract: a flat JSON object whose values are strings. Anything else (a broken line, an
 * unknown state, an id that is not 8 hexadecimal characters, a missing field) gives nothing.
 */
fun companionMessageOf(line: String): CompanionMessage? {
    val fields = line.takeIf { it.length <= MAX_LINE_LENGTH }?.let { FlatJson(it).read() }
    val id = fields?.get("id")?.takeIf(ID::matches)
    val name = fields?.get("name")?.take(MAX_NAME_LENGTH)
    val state = CompanionState.entries.firstOrNull { it.wire == fields?.get("state") }
    return if (id != null && name != null && state != null) CompanionMessage(id, name, state) else null
}

/** A reader for one flat JSON object of strings, `{"key":"value", …}`, which gives null at the first oddity. */
private class FlatJson(private val text: String) {
    private var at = 0

    fun read(): Map<String, String>? = try {
        obj().takeIf { skipSpaces() == text.length }
    } catch (_: Malformed) {
        null
    }

    private fun obj(): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        expect('{')
        if (!take('}')) {
            do {
                val key = string()
                expect(':')
                fields[key] = string()
            } while (take(','))
            expect('}')
        }
        return fields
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
