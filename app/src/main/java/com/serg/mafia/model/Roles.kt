package com.serg.mafia.model

/** Офіційні команди за правилами ФІІМ (10 гравців: 7 червоних проти 3 чорних). */
enum class Faction { RED, BLACK }

enum class Role(
    val titleKey: String,
    val faction: Faction,
    val checksAs: Faction = faction,
) {
    CIVILIAN("role_civilian", Faction.RED),
    SHERIFF("role_sheriff", Faction.RED),
    MAFIA("role_mafia", Faction.BLACK),
    DON("role_don", Faction.BLACK);

    val isBlack: Boolean get() = faction == Faction.BLACK

    val hintKey: String
        get() = when (this) {
            CIVILIAN -> "hint_civilian"
            SHERIFF -> "hint_sheriff"
            MAFIA -> "hint_mafia"
            DON -> "hint_don"
        }
}

/** Офіційні константи турнірних правил ФІІМ (редакція від 1 лютого 2026 р.). */
object FiimRules {
    const val PLAYER_COUNT = 10
    const val DAY_SPEECH_SECONDS = 60
    const val LAST_SPEECH_SECONDS = 60
    const val REVOTE_SPEECH_SECONDS = 30
    const val REDUCED_FOUL_SPEECH_SECONDS = 30
    const val MAFIA_INTRO_SECONDS = 60
    const val SHERIFF_INTRO_SECONDS = 10
    const val FREE_SEATING_SECONDS = 30
    const val NIGHT_SHOOT_SECONDS = 60
    const val DON_CHECK_SECONDS = 10
    const val SHERIFF_CHECK_SECONDS = 10
    const val BEST_MOVE_SECONDS = 20
    const val FOULS_SKIP_SPEECH = 3
    const val FOULS_REMOVE = 4
    const val DRAW_IDLE_NIGHTS = 3
    const val BEST_MOVE_MAX_PICKS = 3
}

/** Налаштування тривалості таймерів (дефолти відповідають правилам ФІІМ). */
data class TimerConfig(
    val day1SpeechSeconds: Int = FiimRules.DAY_SPEECH_SECONDS,
    val daySpeechSeconds: Int = FiimRules.DAY_SPEECH_SECONDS,
    val revoteSpeechSeconds: Int = FiimRules.REVOTE_SPEECH_SECONDS,
    val lastSpeechSeconds: Int = FiimRules.LAST_SPEECH_SECONDS,
    val reducedFoulSeconds: Int = FiimRules.REDUCED_FOUL_SPEECH_SECONDS,
    val mafiaIntroSeconds: Int = FiimRules.MAFIA_INTRO_SECONDS,
    val sheriffMarkSeconds: Int = FiimRules.SHERIFF_INTRO_SECONDS,
    val freeSeatingSeconds: Int = FiimRules.FREE_SEATING_SECONDS,
    val nightShootSeconds: Int = FiimRules.NIGHT_SHOOT_SECONDS,
    val donCheckSeconds: Int = FiimRules.DON_CHECK_SECONDS,
    val sheriffCheckSeconds: Int = FiimRules.SHERIFF_CHECK_SECONDS,
    val bestMoveSeconds: Int = FiimRules.BEST_MOVE_SECONDS,
) : java.io.Serializable {
    fun forFirstNight(step: FirstNightStep): Int = when (step) {
        FirstNightStep.MAFIA_INTRO -> mafiaIntroSeconds
        FirstNightStep.SHERIFF_MARK -> sheriffMarkSeconds
        FirstNightStep.FREE_SEATING -> freeSeatingSeconds
    }

    fun forNight(step: NightStepRole): Int = when (step) {
        NightStepRole.MAFIA_SHOOT -> nightShootSeconds
        NightStepRole.DON_CHECK -> donCheckSeconds
        NightStepRole.SHERIFF_CHECK -> sheriffCheckSeconds
        NightStepRole.FREE_SEATING -> freeSeatingSeconds
    }
}

/** Склад столу за ФІІМ: фіксовано 10 гравців (6 мирних, 1 шериф, 2 мафії, 1 дон). */
data class Setup(
    val names: List<String> = defaultNames(FiimRules.PLAYER_COUNT),
    val lang: String = defaultLang(),
    val timers: TimerConfig = TimerConfig(),
) : java.io.Serializable {
    val playerCount: Int get() = FiimRules.PLAYER_COUNT

    val roleCounts: Map<Role, Int>
        get() = linkedMapOf(
            Role.DON to 1,
            Role.MAFIA to 2,
            Role.SHERIFF to 1,
            Role.CIVILIAN to 6,
        )

    fun deal(): List<Role> {
        val pool = ArrayList<Role>(FiimRules.PLAYER_COUNT)
        roleCounts.forEach { (role, count) -> repeat(count) { pool += role } }
        pool.shuffle()
        return pool
    }
}

fun defaultNames(n: Int = FiimRules.PLAYER_COUNT, pattern: String = "Player %d"): List<String> =
    (1..n).map { String.format(pattern, it) }

private fun defaultLang(): String = "uk"
