package lk.rupeepulse.app.core.time

import java.time.ZoneId

interface AppClock {
    fun now(): Long

    fun zone(): ZoneId
}

class SystemAppClock : AppClock {
    override fun now(): Long = System.currentTimeMillis()

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
