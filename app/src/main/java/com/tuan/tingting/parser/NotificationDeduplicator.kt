package com.tuan.tingting.parser

class NotificationDeduplicator(
    private val windowMs: Long = 10_000L,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val nowProvider: () -> Long = clockMs
) {
    private val lock = Any()
    private val recent = LinkedHashMap<String, Long>()

    fun isDuplicate(packageName: String, amountVnd: Long, normalizedText: String): Boolean {
        val now = nowProvider()
        val key = "$packageName|$amountVnd|${normalize(normalizedText)}"

        synchronized(lock) {
            val iterator = recent.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now - entry.value >= windowMs) {
                    iterator.remove()
                }
            }

            val lastSeen = recent[key]
            if (lastSeen != null && now - lastSeen < windowMs) {
                return true
            }

            recent[key] = now
            return false
        }
    }

    private fun normalize(text: String): String {
        return text.trim().lowercase().replace(Regex("""\s+"""), " ")
    }
}
