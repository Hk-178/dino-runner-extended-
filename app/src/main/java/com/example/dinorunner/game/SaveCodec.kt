package com.example.dinorunner.game

/** Versioned, backward-compatible encoders for DataStore string values. */
object SaveCodec {
    /**
     * Achievement record v2:
     * id:level:progress:notifiedLevel:setBonusClaimed:earnedAtCSV:earnedStatCSV
     * Old v1.3 records are id:level:progress (extra fields optional).
     */
    fun encodeAchievements(list: List<AchievementProgress>): String =
        list.joinToString("|") { p ->
            val dates = if (p.earnedAt.isEmpty()) "-" else p.earnedAt.joinToString(",")
            val stats = if (p.earnedStat.isEmpty()) "-" else p.earnedStat.joinToString(",")
            "${p.id}:${p.level}:${p.progress}:${p.notifiedLevel}:${if (p.setBonusClaimed) 1 else 0}:$dates:$stats"
        }

    fun decodeAchievements(s: String, list: MutableList<AchievementProgress>) {
        for (part in s.split("|")) {
            val f = part.split(":")
            if (f.size < 3) continue
            val a = list.find { it.id == f[0] } ?: continue
            a.level = f[1].toIntOrNull()?.coerceIn(0, 5) ?: a.level
            a.progress = f[2].toIntOrNull() ?: a.progress
            a.notifiedLevel = f.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 5) ?: a.level
            a.setBonusClaimed = f.getOrNull(4)?.let { it == "1" || it.equals("true", true) } ?: false
            a.earnedAt.clear()
            val dates = f.getOrNull(5) ?: "-"
            if (dates != "-") {
                for (v in dates.split(",")) v.toLongOrNull()?.let { a.earnedAt.add(it) }
            }
            a.earnedStat.clear()
            val stats = f.getOrNull(6) ?: "-"
            if (stats != "-") {
                for (v in stats.split(",")) v.toIntOrNull()?.let { a.earnedStat.add(it) }
            }
        }
    }
}
