package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How a finished session feels, from its recent history. */
enum class CompanionDoneFeel {
    /** Short work without subagents: a calm nod and wink. */
    Quick,

    /** Long work or work with subagents: a full celebration. */
    Sprint,

    /** Recovered from a previous failure: a sigh of relief. */
    Relief
}

/** Seconds of work before a finished session counts as a [CompanionDoneFeel.Sprint]. */
const val QUICK_WORK_SECONDS = 15

private val QUICK_WORK_LIMIT = QUICK_WORK_SECONDS.seconds

/** Per-session history used to pick [CompanionDoneFeel] when a session finishes. */
private class SessionTrace(
    var hadFail: Boolean = false,
    var hadSubagents: Boolean = false,
    var sprint: Boolean = false,
    var lastState: CompanionState? = null,
    var lastDoneFeel: CompanionDoneFeel = CompanionDoneFeel.Sprint
)

/** Tracks per-session work duration, subagents and recent failures inside a listening scope. */
internal class SessionMemory(private val scope: CoroutineScope) {
    private val traces = mutableMapOf<String, SessionTrace>()
    private val sprintJobs = mutableMapOf<String, Job>()

    fun apply(sessions: List<CompanionMessage>): CompanionScreen {
        if (sessions.isEmpty()) {
            clear()
            return CompanionScreen.Listening
        }
        prune(sessions.map { it.id }.toSet())
        sessions.forEach(::record)
        val base = CompanionScreen.Sessions(sessions)
        val doneFeel = if (base.lead.state == CompanionState.Done) {
            traces[base.lead.id]?.lastDoneFeel ?: CompanionDoneFeel.Sprint
        } else {
            CompanionDoneFeel.Sprint
        }
        return base.copy(doneFeel = doneFeel)
    }

    fun clear() {
        sprintJobs.values.forEach(Job::cancel)
        sprintJobs.clear()
        traces.clear()
    }

    private fun prune(alive: Set<String>) {
        traces.keys.retainAll(alive)
        val stale = sprintJobs.keys.filterNot { it in alive }
        stale.forEach { id -> sprintJobs.remove(id)?.cancel() }
    }

    private fun record(message: CompanionMessage) {
        val trace = traces.getOrPut(message.id) { SessionTrace() }
        when (message.state) {
            CompanionState.Fail -> {
                cancelSprint(message.id)
                trace.hadFail = true
                trace.sprint = false
                trace.hadSubagents = false
            }

            CompanionState.Work -> {
                if (message.subagents > 0) trace.hadSubagents = true
                if (!trace.sprint && message.id !in sprintJobs) startSprint(message.id, trace)
            }

            CompanionState.Wait -> cancelSprint(message.id)

            CompanionState.Done -> {
                cancelSprint(message.id)
                if (trace.lastState != CompanionState.Done) {
                    trace.lastDoneFeel = doneFeelOf(trace)
                    trace.hadFail = false
                    trace.hadSubagents = false
                    trace.sprint = false
                }
            }

            CompanionState.Off -> Unit
        }
        trace.lastState = message.state
    }

    private fun startSprint(id: String, trace: SessionTrace) {
        sprintJobs[id] = scope.launch {
            delay(QUICK_WORK_LIMIT)
            trace.sprint = true
            sprintJobs.remove(id)
        }
    }

    private fun cancelSprint(id: String) {
        sprintJobs.remove(id)?.cancel()
    }

    private fun doneFeelOf(trace: SessionTrace): CompanionDoneFeel = when {
        trace.lastState == null -> CompanionDoneFeel.Sprint

        trace.hadFail -> CompanionDoneFeel.Relief

        trace.sprint || trace.hadSubagents -> CompanionDoneFeel.Sprint

        else -> CompanionDoneFeel.Quick
    }
}
