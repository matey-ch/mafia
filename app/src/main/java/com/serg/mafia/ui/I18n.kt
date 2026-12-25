package com.serg.mafia.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** Поки що підтримується лише українська мова інтерфейсу. */
enum class Lang(val code: String, val label: String) {
    UK("uk", "Українська"),
    ;

    companion object {
        fun defaultLang(): Lang = UK
        fun of(code: String?): Lang = UK
    }
}

val LocalLang = staticCompositionLocalOf { Lang.UK }

/** Рядок за ключем (підстановки — String.format). */
@Composable
@ReadOnlyComposable
fun t(key: String, vararg args: Any?): String = tr(LocalLang.current, key, *args)

/** Сирий шаблон без підстановки. */
fun rawString(lang: Lang, key: String): String =
    STRINGS[lang]?.get(key) ?: key

/** Те саме поза композицією (журнал, тексти для логів). */
fun tr(lang: Lang, key: String, vararg args: Any?): String {
    val template = STRINGS[lang]?.get(key) ?: key
    return if (args.isEmpty()) template else String.format(template, *args)
}

private val UK = mapOf(
    // музика
    "music_library" to "Бібліотека треків",
    "music_lib_empty" to "Список порожній: додай файли або цілу папку",
    "add_files" to "Додати файли",
    "add_folder" to "Додати папку",
    "clear_library" to "Очистити список",
    "phase_music" to "Музика по фазах",
    "mode_silence" to "тиша",
    "mode_builtin" to "вбудований",
    "mode_library" to "свої: %d",
    "choose_for" to "Музика для фази «%s»",
    "pick_silence" to "Тиша",
    "pick_builtin" to "Вбудований трек",
    "from_library" to "З бібліотеки:",
    "music_default_hint" to "За замовчуванням звучить лише ніч",
    "music_toggle_on" to "Увімкнути музику",
    "music_toggle_off" to "Вимкнути музику",
    "play_music" to "Грати музику",
    "next_track" to "Наступний трек",
    "music" to "Музика",
    "music_off" to "музику вимкнено",
    "music_builtin" to "%s · вбудований",
    "track_night" to "Ніч",
    "track_day" to "День",
    "track_vote" to "Голосування",

    // загальне
    "app_name" to "Мафія",
    "ok" to "Готово",
    "cancel" to "Скасувати",
    "close" to "Закрити",
    "back" to "Назад",
    "next" to "Далі",
    "remove" to "Зняти",
    "add" to "Додати",
    "reset" to "Скинути",
    "start" to "Старт",
    "pause" to "Пауза",

    // налаштування (ФІІМ)
    "setup_title" to "Нова партія",
    "fiim_setup_sub" to "Офіційні правила ФІІМ (10 гравців)",
    "composition" to "Склад столу",
    "fiim_table_note" to "7 червоних проти 3 чорних · ролі вибулих не розкриваються",
    "fiim_rules_summary_title" to "Основні правила (ред. 02.2026)",
    "fiim_rule_night1" to "Ніч 1: договірка мафії (60 с), Шериф (10 с), вільна посадка (30 с)",
    "fiim_rule_day" to "День: по 60 с кожному · 1 виставлення, без дублів",
    "fiim_rule_fouls" to "Фоли: 3 — пропуск (30 с при 3–4 гравцях) · 4 — вилучення без останнього слова",
    "fiim_rule_vote" to "Нічия → перестрілка (30 с) → підйом (крім усіх або 3 при 9)",
    "fiim_rule_best_move" to "Найкращий хід у 2-гу ніч: 20 с, до 3 номерів (якщо до цього вибуло < 2)",
    "fiim_rule_draw" to "3 ночі поспіль без зміни кількості живих — нічия",
    "set_names" to "Задати імена гравців",
    "hide_names" to "Згорнути імена",
    "player_n" to "Гравець %d",
    "deal_roles" to "Роздати ролі",

    // роздача
    "deal_title" to "Роздача ролей",
    "deal_sub" to "Гравець %d з %d · телефон іде по колу",
    "role_hidden" to "Роль прихована",
    "hold_to_see" to "Тримай палець на картці,\nщоб побачити свою роль",
    "release_hides" to "відпустиш — роль знову сховається",
    "look_first" to "Спершу подивись роль",
    "memorized" to "Я запам'ятав, передаю далі",
    "show_role" to "Показати роль",

    // перша ніч (договірка)
    "intro_step" to "Крок %d з %d · перша ніч",
    "opens_eyes_one" to "Розплющує очі:",
    "opens_eyes_many" to "Розплющують очі:",
    "city_wakes" to "Місто прокидається",
    "chief" to "дон",
    "intro_mafia" to "Договірка мафії",
    "intro_mafia_q" to "Чорна команда знайомиться й призначає порядок відстрілів (60 с).",
    "intro_sheriff" to "Шериф",
    "intro_sheriff_q" to "Шериф жестом позначає себе для судді (10 с).",
    "free_seating_title" to "Вільна посадка",
    "free_seating_q" to "Усі дотримуються нічної поведінки, руки над столом (30 с).",

    // день і промови
    "day_title" to "День %d",
    "day_sub" to "Промова %d с · можна виставити одного гравця",
    "day_sub_no_vote" to "Голосування сьогодні скасовано через вилучення",
    "vote_cancelled_banner" to "Увага: через вилучення за фолом/дискваліфікацією голосування пропускається",
    "speaks" to "Говорить",
    "fouls_of" to "фолів: %d",
    "reduced_speech_note" to "3 фоли при 3–4 гравцях — скорочена промова 30 с",
    "foul3_skip_title" to "Пропуск хвилини (3 фоли)",
    "foul3_skip_hint" to "Гравець не говорить, але може виставити одну кандидатуру",
    "speeches_left" to "Залишилось промов: %d",
    "speech_done" to "Промову завершено",
    "nominate" to "Виставити",
    "who_nominated_short" to "Усі виставлення",
    "on_vote" to "На голосуванні (у порядку виставлення):",
    "nobody_nominated" to "Поки нікого не виставили",
    "nominated_by" to "виставив: %s",
    "who_nominates" to "Кого виставляє %s?",
    "nomination_table" to "Виставлення дня",
    "nomination_table_hint_fiim" to "Кожен може виставити лише одного гравця, дублікати заборонені.",
    "nobody" to "нікого",
    "arrow_to" to "→ %s",
    "round_done" to "Коло завершено",
    "all_spoke" to "Усі висловились",

    // перестрілка і підйом
    "revote_title" to "Перестрілка",
    "revote_sub" to "Промова %d з %d · по 30 с",
    "revote_speaks" to "Виправдовується",
    "to_revote" to "До повторного голосування",
    "revote_vote_title" to "Повторне голосування",
    "to_revote_speeches" to "Перестрілка (по 30 с)",
    "to_raise_vote" to "Голосувати за підйом",
    "tie_to_night" to "Підйом заборонено — у ніч",
    "raise_vote_title" to "Підйом кандидатів",
    "raise_vote_sub" to "Потрібно ≥ %d з %d голосів «за»",
    "raise_vote_question" to "Хто за те, щоб залишили стіл: %s?",
    "raise_vote_hint" to "Якщо «за» менше %d або порівну — усі залишаються",
    "raise_vote_out" to "Підняти всіх",
    "raise_vote_stay" to "Залишити всіх",

    // голосування
    "vote_title" to "Голосування",
    "vote_sub" to "День %d · живих %d",
    "put_votes" to "Постав голоси проти кандидатів",
    "assign_remaining_votes" to "Решту (%d) — в останнього (№%d)",
    "tie" to "Нічия: ",
    "expel" to "Вивести: %s",
    "nobody_out" to "Ніхто не вибуває",
    "nobody_out_confirm_title" to "Завершити без вибування?",
    "nobody_out_confirm_body" to "Голосування закінчиться, ніхто не покине стіл.",
    "vote_minus" to "Менше голосів: %s",
    "vote_plus" to "Більше голосів: %s",

    // фоли, DQ, ППК
    "fouls_title" to "Фоли і суддівство",
    "fouls_rule_fiim" to "3 — пропуск хвилини (30 с при 3–4) · 4 — вилучення без останнього слова",
    "foul_minus" to "− фол",
    "foul_skip" to "3 фоли (пропуск)",
    "foul_out" to "вилучено за фолами",
    "fouls_mark" to "фоли: %d",
    "out_mark" to "вибув",
    "foul_out_confirm_title" to "%d-й фол — вилучення",
    "foul_out_confirm_body_fiim" to "Гравець %s негайно залишає стіл без останнього слова. Підтвердити?",
    "foul3_confirm_yes" to "Вилучити",
    "dq_player" to "Дискваліфікувати",
    "dq_confirm_title" to "Дискваліфікація гравця",
    "dq_confirm_body" to "Вилучити %s без останнього слова (дискваліфікуючий фол)?",
    "ppk_label" to "Поразка протилежній команді (ППК):",
    "ppk_red" to "ППК червоним",
    "ppk_black" to "ППК чорним",
    "ppk_confirm_title" to "Присудити ППК?",
    "ppk_confirm_body" to "Гру буде негайно завершено перемогою суперників (порушення команди: %s).",
    "ppk_confirm_yes" to "Завершити гру",
    "ppk_result_note" to "Результат визначено за ППК (поразка протилежній команді)",

    // ніч 2+
    "night_title" to "Ніч %d",
    "night_step" to "Крок %d з %d",
    "blacks_alive" to "чорних за столом: %d",
    "mark_miss" to "Зафіксувати промах",
    "miss_selected" to "Промах зафіксовано (натисни, щоб скасувати)",
    "miss_banner_fiim" to "Мафія промахнулася — цієї ночі жертви не буде",
    "night_finish" to "Завершити ніч",
    "is_sheriff" to "Це Шериф!",
    "not_sheriff" to "Не Шериф",
    "check_result" to "%s — %s",
    "badge_own" to "свій",
    "badge_sheriff" to "шериф",
    "role_dead_night" to "Роль вибула з гри",
    "role_dead_night_hint" to "Зробіть паузу, щоб не видати вибулого, та йдіть далі",

    // найкращий хід
    "best_move_title" to "Найкращий хід",
    "best_move_sub" to "Гравець №%d %s · 20 секунд",
    "best_move_prompt" to "Оберіть до %d номерів, яких убитий вважає чорними (%d/%d)",
    "best_move_picked" to "Обрані номери: %s",
    "best_move_badge" to "ХІД",
    "best_move_accept" to "Прийнято",
    "best_move_result" to "Найкращий хід (%s): %s · вгадано чорних: %d (%s)",

    // ранок
    "morning_title" to "Ранок",
    "morning_sub" to "Підсумки ночі %d",
    "all_survived" to "Цієї ночі промах — усі вижили",
    "idle_nights_mark" to "Ночей без вибування поспіль: %d з %d",
    "city_lost" to "Цієї ночі вбито",
    "role_not_revealed" to "Роль не розкривається",
    "alive_count" to "Живих за столом: %d",
    "start_day" to "Почати день",
    "to_last_speech" to "До останнього слова",

    // останнє слово
    "last_speech_title" to "Останнє слово",
    "last_speech_sub" to "Гравець %d з %d · 60 с",
    "last_speech_label" to "Останнє слово (60 с)",
    "game_ended_after_speech" to "Після цієї промови гру буде завершено",
    "back_to_last_speech" to "Назад до останнього слова",

    // фінал
    "game_over" to "Гру завершено",
    "win_red" to "Перемогло місто",
    "win_black" to "Перемогла мафія",
    "win_draw" to "Нічия",
    "survived" to "вижив",
    "new_game_same" to "Нова партія тим самим складом",

    // шпаргалка і вихід
    "cheatsheet" to "Шпаргалка судді",
    "cheatsheet_hint" to "Тільки для тебе. Не показуй столу.",
    "journal" to "Журнал",
    "journal_title" to "Журнал партії",
    "roles" to "Ролі",
    "to_setup" to "До налаштувань",
    "exit_title" to "Повернутися до налаштувань?",
    "exit_body" to "Поточна партія перерветься, ролі буде роздано наново. Імена збережуться.",
    "exit_yes" to "Перервати партію",
    "exit_no" to "Граємо далі",

    // фракції і ролі (ФІІМ)
    "faction_red" to "червоний",
    "faction_black" to "чорний",
    "role_civilian" to "Мирний житель",
    "role_sheriff" to "Шериф",
    "role_mafia" to "Мафія",
    "role_don" to "Дон",
    "hint_civilian" to "Ти в червоній команді. Шукай мафію та допомагай Шерифу.",
    "hint_sheriff" to "Ти Шериф. Уночі перевіряєш гравців (червоний чи чорний).",
    "hint_mafia" to "Ти в чорній команді. Уночі стріляєш за домовленістю з Доном.",
    "hint_don" to "Ти Дон мафії. Призначаєш відстріли й уночі шукаєш Шерифа.",

    // кроки ночі
    "step_mafia" to "Мафія виходить на полювання",
    "step_mafia_q" to "Обери жертву або зафіксуй промах",
    "step_don" to "Прокидається Дон",
    "step_don_q" to "Кого Дон перевіряє на Шерифа? (10 с)",
    "step_sheriff" to "Прокидається Шериф",
    "step_sheriff_q" to "Кого Шериф перевіряє? (10 с)",

    // журнал
    "log_game_started" to "Партія почалася: %d гравців (ФІІМ)",
    "log_night" to "— Ніч %d —",
    "log_day" to "— День %d —",
    "log_no_victims" to "Ніч %d: промах",
    "log_killed" to "Ніч %d: убито %s",
    "log_best_move" to "Найкращий хід (%s): %s",
    "log_skip_speech" to "%s пропускає хвилину (3 фоли)",
    "log_foul3_reduced" to "%s отримує скорочену промову 30 с (3 фоли)",
    "log_foul_warn" to "%s: фол %d",
    "log_skip_speech_set" to "%s: фол %d — пропустить найближчу хвилину",
    "log_foul_out" to "%s: 4-й фол — вилучено без останнього слова",
    "log_dq_out" to "%s: дискваліфіковано без останнього слова",
    "log_foul_removed" to "%s: фол знято (лишилось %d)",
    "log_ppk" to "ППК: %s",
    "log_nominate" to "%s виставляє %s",
    "log_nomination_cleared" to "%s знімає виставлення %s",
    "log_vote_out" to "Голосуванням вибуває: %s",
    "log_vote_nobody" to "Голосування: ніхто не вибув",
    "log_vote_skipped_removal" to "Голосування пропущено через вилучення",
    "log_day1_single_nom" to "День 1: одна кандидатура (%s) — без голосування",
    "log_no_nominations" to "Нікого не виставили — ніч",
    "log_revote" to "Перестрілка: %s",
    "log_raise_forbidden" to "Підйом заборонено — ніч",
    "log_raise_failed" to "Підйом не набрав більшості — ніч",
    "death_night" to "убитий уночі",
    "death_fouls" to "4 фоли",
    "death_dq" to "дискваліфікація",
    "death_vote" to "голосування",
    // детальний лог
    "log_roles_header" to "— Розподіл ролей —",
    "log_deal_role" to "№%d %s — %s",
    "log_first_night_intro" to "Договірка мафії, позначення Шерифа та вільна посадка (30 с)",
    "log_don_found" to "Дон перевірив №%d %s: це Шериф!",
    "log_don_miss" to "Дон перевірив №%d %s: не Шериф",
    "log_sheriff_check" to "Шериф перевірив №%d %s: %s",
    "log_vote_tally" to "Голосування: %s",
    "log_revote_tally" to "Повторне голосування: %s",
    "log_raise_tally" to "Підйом: за — %d з %d",
    // голосування — лічильник
    "vote_sub_counts" to "День %d · голосів %d / %d",
    // список гравців, розсадка, таблиця, історія, протокол
    "roster_btn" to "Гравці",
    "standings_btn" to "Таблиця",
    "history_btn" to "Історія",
    "seating_title" to "Розсадка (1–10)",
    "seat_change" to "змінити",
    "shuffle_seats" to "Випадкова розсадка",
    "pick_seat_title" to "Місце №%d",
    "new_player_name" to "Нове ім'я / нік",
    "roster_pick_hint" to "Або обери зі списку:",
    "roster_empty_hint" to "Список поки порожній — введи ім'я вище, і воно збережеться.",
    "already_seated" to "вже за столом",
    "seat_clear" to "Очистити",
    "roster_title" to "Список гравців",
    "rename" to "Перейменувати",
    "rename_player" to "Перейменувати гравця",
    "standings_title" to "Турнірна таблиця",
    "standings_hint" to "Бали за ФІІМ: +1.3 перемога, +0.3 поразка/нічия, НХ (+0.7/+0.5), суддя, компенсація, штрафи",
    "standings_empty" to "Ще немає завершених партій.",
    "standings_row_sub" to "Ігор: %d · П/Пр/Н: %d/%d/%d",
    "st_total" to "Усього балів",
    "st_games" to "Ігри (П/Пр/Н)",
    "st_base" to "Основні бали",
    "st_bm" to "Найкращий хід",
    "st_judge" to "Дод. бали судді",
    "st_comp" to "Компенсація (Ci)",
    "st_penalties" to "Штрафи",
    "st_don_sheriff_wins" to "Перемог Доном/Шерифом",
    "st_night1_kills" to "Убивств у 1-шу відстрільну ніч",
    "history_title" to "Історія партій",
    "history_empty" to "Історія поки порожня.",
    "history_bm" to "НХ (%s): %s",
    "history_log_btn" to "Лог партії",
    "protocol_btn" to "Протокол і бали",
    "delete_game_title" to "Видалити партію?",
    "delete_game_body" to "Партію буде видалено з історії та перераховано турнірну таблицю.",
    "delete_yes" to "Видалити",
    "protocol_title" to "Протокол партії",
    "protocol_judge_sum" to "Дод. балів від судді: %s / 2.8",
    "proto_judge_bonus" to "Дод. бал судді (+0.1)",
    "proto_judge_blocked" to "Недозволено при нічиїй (за столом) або ППК",
    "proto_small_penalty" to "Малі штрафи (−0.3)",
    "proto_large_penalty" to "Великі штрафи (−0.5)",
    "proto_disc_penalty" to "Дисципл. штраф",
    "proto_ppk_offender" to "Винуватець ППК (−1.0)",
    // UI-покращення
    "show_rules" to "Показати правила",
    "hide_rules" to "Сховати правила",
    "step_label_shoot" to "Стрільба",
    "step_label_don" to "Дон",
    "step_label_sheriff" to "Шериф",
    "step_label_mafia_intro" to "Договірка",
    "step_label_seating" to "Посадка",
    "tie_next_revote" to "Буде перестрілка по 30 с між лідерами",
    "tie_next_raise" to "Повторна нічия — голосуємо за підйом",
    "tie_next_night" to "Повторна нічия — підйом заборонено, ніч",
    // UX-покращення
    "nominated_chip" to "Виставлено: №%d",
    "night_shoot_next" to "Постріл у №%d",
    "night_miss_next" to "Промах — далі",
    "night_skip_check" to "Без перевірки — далі",
    "night_check_next" to "Далі (№%d)",
    "night_finish_with" to "Завершити ніч (№%d)",
    "night_finish_skip" to "Завершити (без перев.)",
    "seat_unavailable_self" to "мовець",
    "seat_unavailable_dup" to "вже є",
    "seat_dead" to "вибув",
    "raise_progress" to "За: %d · потрібно: %d з %d",
)

val STRINGS: Map<Lang, Map<String, String>> = mapOf(Lang.UK to UK)
