package com.serg.mafia.model

/** Команди гри: червона та чорна. */
enum class Faction { RED, BLACK }

enum class Role(
    val titleKey: String,
    val faction: Faction,
    val checksAs: Faction = faction,
) {
    CIVILIAN("role_civilian", Faction.RED),
    SHERIFF("role_sheriff", Faction.RED),
    DOCTOR("role_doctor", Faction.RED),
    AVENGER("role_avenger", Faction.RED),
    BUTTERFLY_RED("role_butterfly_red", Faction.RED),
    MAFIA("role_mafia", Faction.BLACK),
    DON("role_don", Faction.BLACK),
    BUTTERFLY_BLACK("role_butterfly_black", Faction.BLACK),
    BUTTERFLY_MAFIA("role_butterfly_mafia", Faction.BLACK);

    val isBlack: Boolean get() = faction == Faction.BLACK
    val isButterfly: Boolean
        get() = this == BUTTERFLY_RED || this == BUTTERFLY_BLACK || this == BUTTERFLY_MAFIA

    val hintKey: String
        get() = when (this) {
            CIVILIAN -> "hint_civilian"
            SHERIFF -> "hint_sheriff"
            DOCTOR -> "hint_doctor"
            AVENGER -> "hint_avenger"
            BUTTERFLY_RED -> "hint_butterfly_red"
            MAFIA -> "hint_mafia"
            DON -> "hint_don"
            BUTTERFLY_BLACK -> "hint_butterfly_black"
            BUTTERFLY_MAFIA -> "hint_butterfly_mafia"
        }
}

/** Офіційні константи турнірних правил ФІІМ (редакція від 1 лютого 2026 р.). */
object FiimRules {
    const val PLAYER_COUNT = 10
    const val DAY_SPEECH_SECONDS = 60
    const val LAST_SPEECH_SECONDS = 60
    const val REVOTE_SPEECH_SECONDS = 30
    const val REDUCED_FOUL_SPEECH_SECONDS = 30
    const val MAFIA_TALK_SECONDS = 60
    const val OTHER_ROLES_SECONDS = 10
    const val FREE_SEATING_SECONDS = 30
    const val BEST_MOVE_SECONDS = 20
    const val FOULS_SKIP_SPEECH = 3
    const val FOULS_REMOVE = 4
    const val DRAW_IDLE_NIGHTS = 3
    const val BEST_MOVE_MAX_PICKS = 3
}

/** Режим вибору першого мовця дня (в класичному режимі завжди CLASSIC_SHIFT). */
enum class DayStartOrder(val titleKey: String) {
    CLASSIC_SHIFT("day_start_classic"),
    RANDOM_FIRST_THEN_SHIFT("day_start_random_first"),
    RANDOM_EVERY_DAY("day_start_random_every"),
}

/** Налаштування тривалості таймерів (узагальнені для мафії та інших активних ролей). */
data class TimerConfig(
    val day1SpeechSeconds: Int = FiimRules.DAY_SPEECH_SECONDS,
    val daySpeechSeconds: Int = FiimRules.DAY_SPEECH_SECONDS,
    val revoteSpeechSeconds: Int = FiimRules.REVOTE_SPEECH_SECONDS,
    val lastSpeechSeconds: Int = FiimRules.LAST_SPEECH_SECONDS,
    val reducedFoulSeconds: Int = FiimRules.REDUCED_FOUL_SPEECH_SECONDS,
    val freeSeatingSeconds: Int = FiimRules.FREE_SEATING_SECONDS,
    val mafiaTalkSeconds: Int = FiimRules.MAFIA_TALK_SECONDS,
    val otherRolesSeconds: Int = FiimRules.OTHER_ROLES_SECONDS,
    val bestMoveSeconds: Int = FiimRules.BEST_MOVE_SECONDS,
    val daySoundEnabled: Boolean = true,
    val nightSoundEnabled: Boolean = false,
) : java.io.Serializable {
    fun forFirstNight(step: FirstNightStep): Int = when (step) {
        FirstNightStep.MAFIA_INTRO -> mafiaTalkSeconds
        FirstNightStep.FREE_SEATING -> freeSeatingSeconds
        else -> otherRolesSeconds
    }

    fun forNight(step: NightStepRole): Int = when (step) {
        NightStepRole.MAFIA_SHOOT -> mafiaTalkSeconds
        NightStepRole.FREE_SEATING -> freeSeatingSeconds
        else -> otherRolesSeconds
    }
}

/** Склад столу: у класичному режимі строго ФІІМ (10 гравців), у некласичному — гнучкий. */
data class Setup(
    val names: List<String> = defaultNames(FiimRules.PLAYER_COUNT),
    val lang: String = defaultLang(),
    val timers: TimerConfig = TimerConfig(),
    val nonClassic: Boolean = false,
    val dayStartOrder: DayStartOrder = DayStartOrder.CLASSIC_SHIFT,
    val totalPlayers: Int = FiimRules.PLAYER_COUNT,
    val mafiaCount: Int = 2,
    val hasSheriff: Boolean = true,
    val hasDonCheck: Boolean = true,
    val hasDoctor: Boolean = false,
    val hasAvenger: Boolean = false,
    val hasButterflyRed: Boolean = false,
    val hasButterflyBlack: Boolean = false,
    val hasButterflyMafia: Boolean = false,
) : java.io.Serializable {
    val activeMafiaCount: Int
        get() = if (nonClassic) mafiaCount.coerceIn(0, (totalPlayers / 2).coerceAtLeast(0)) else 2

    val fixedNonCivCount: Int
        get() = if (!nonClassic) {
            4
        } else {
            1 + // Дон завжди 1
                activeMafiaCount +
                (if (hasSheriff) 1 else 0) +
                (if (hasDoctor) 1 else 0) +
                (if (hasAvenger) 1 else 0) +
                (if (hasButterflyRed) 1 else 0) +
                (if (hasButterflyBlack) 1 else 0) +
                (if (hasButterflyMafia) 1 else 0)
        }

    val playerCount: Int
        get() = if (nonClassic) totalPlayers.coerceAtLeast(fixedNonCivCount.coerceAtLeast(2)) else FiimRules.PLAYER_COUNT

    val maxMafia: Int
        get() = (playerCount / 2).coerceAtLeast(0)

    val civilianCount: Int
        get() = (playerCount - fixedNonCivCount).coerceAtLeast(0)

    val seatNames: List<String>
        get() {
            val n = playerCount
            return List(n) { i ->
                names.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Гравець ${i + 1}"
            }
        }

    val roleCounts: Map<Role, Int>
        get() = if (!nonClassic) {
            linkedMapOf(
                Role.DON to 1,
                Role.MAFIA to 2,
                Role.SHERIFF to 1,
                Role.CIVILIAN to 6,
            )
        } else {
            linkedMapOf<Role, Int>().apply {
                put(Role.DON, 1)
                if (activeMafiaCount > 0) put(Role.MAFIA, activeMafiaCount)
                if (hasSheriff) put(Role.SHERIFF, 1)
                if (hasDoctor) put(Role.DOCTOR, 1)
                if (hasAvenger) put(Role.AVENGER, 1)
                if (hasButterflyRed) put(Role.BUTTERFLY_RED, 1)
                if (hasButterflyBlack) put(Role.BUTTERFLY_BLACK, 1)
                if (hasButterflyMafia) put(Role.BUTTERFLY_MAFIA, 1)
                put(Role.CIVILIAN, civilianCount)
            }
        }

    /** Привести кількість гравців і мафій у коректні межі після зміни будь-якої опції. */
    fun normalized(): Setup {
        if (!nonClassic) return this
        val baseFixed = 1 +
            (if (hasSheriff) 1 else 0) +
            (if (hasDoctor) 1 else 0) +
            (if (hasAvenger) 1 else 0) +
            (if (hasButterflyRed) 1 else 0) +
            (if (hasButterflyBlack) 1 else 0) +
            (if (hasButterflyMafia) 1 else 0)
        val newTotal = totalPlayers.coerceAtLeast(baseFixed.coerceAtLeast(3))
        val clampedMafia = mafiaCount.coerceIn(0, (newTotal / 2).coerceAtLeast(0))
            .coerceAtMost((newTotal - baseFixed).coerceAtLeast(0))
        val finalTotal = newTotal.coerceAtLeast(baseFixed + clampedMafia)
        val resizedNames = List(finalTotal) { i ->
            names.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Гравець ${i + 1}"
        }
        return copy(totalPlayers = finalTotal, mafiaCount = clampedMafia, names = resizedNames)
    }

    fun deal(): List<Role> {
        val pool = ArrayList<Role>(playerCount)
        roleCounts.forEach { (role, count) -> repeat(count) { pool += role } }
        pool.shuffle()
        return pool
    }
}

fun defaultNames(n: Int = FiimRules.PLAYER_COUNT, pattern: String = "Гравець %d"): List<String> =
    (1..n).map { String.format(pattern, it) }

private fun defaultLang(): String = "uk"
