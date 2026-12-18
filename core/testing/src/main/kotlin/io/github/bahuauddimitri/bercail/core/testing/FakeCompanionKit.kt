package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionKit

/** A PC companion kit that only counts how many times it was shared. */
class FakeCompanionKit : CompanionKit {
    var shared: Int = 0
        private set

    override fun share() {
        shared++
    }
}
