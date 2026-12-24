package com.malfreyt.alexandre.hamigo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.text.NumberFormat
import org.json.JSONObject

/** December follows the civil clock. Learning records keep their original 03:00 study day. */
internal fun wrappedYear(date: LocalDate): Int? = date.year.takeIf { date.monthValue == 12 }

internal data class WrappedRequest(val year: Int, val fromHome: Boolean = false)

internal data class Wrapped(
    val through: LocalDate,
    val xp: Long,
    val days: Int,
    val run: Int,
    val peak: LocalDate?,
    val peakXp: Long,
    val answers: Int,
    val correct: Int,
    val incomplete: Boolean,
    val runEnd: LocalDate? = null
) {
    companion object {
        fun read(state: JSONObject, now: Instant, zone: ZoneId): Wrapped {
            val end = StudyDay.date(now, zone)
            fun date(key: String) = runCatching { LocalDate.parse(key) }.getOrNull()
                ?.takeIf { it.year == end.year && it <= end }
            // XP has already been deduplicated across devices by CloudProgress.
            val daily = state.optJSONObject("dailyXp") ?: JSONObject()
            val dates = daily.keys().asSequence().mapNotNull { key ->
                date(key)?.takeIf { daily.optLong(key) > 0 }
            }.sorted().toList()
            var run = 0
            var longest = 0
            var runEnd: LocalDate? = null
            var peak: LocalDate? = null
            var total = 0L
            var best = 0L
            dates.forEachIndexed { index, day ->
                val points = daily.optLong(day.toString())
                total += points
                if (points > best) { best = points; peak = day }
                run = if (dates.getOrNull(index - 1) == day.minusDays(1)) run + 1 else 1
                if (run > longest) { longest = run; runEnd = day }
            }
            // Count even a second answer worth zero XP. Never distribute undated totals over years.
            var answers = 0
            var correct = 0
            val events = state.optJSONObject("syncEvents")
            var known = 0
            events?.keys()?.forEach { id ->
                val event = events.optJSONObject(id) ?: return@forEach
                if (event.optInt("answers") != 1 || event.optInt("correct", -1) !in 0..1) return@forEach
                val key = runCatching { StudyActivity.day(event, zone) }.getOrNull() ?: return@forEach
                val day = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@forEach
                known++
                if (day.year != end.year || day > end || event.optLong("at") > now.toEpochMilli()) return@forEach
                answers++
                correct += event.optInt("correct")
            }
            val missing = state.optLong("answers") > known ||
                (state.optLong("xp") > 0 && daily.length() == 0) ||
                (total > 0 && answers == 0)
            return Wrapped(end, total, dates.size, longest, peak, best, answers, correct, missing, runEnd)
        }
    }
}

internal enum class Track { COVER, ANSWERS, POWER, RUN, PEAK, STYLE, FINALE }
internal data class Story(val track: Track, val label: String, val headline: String, val caption: String, val note: String? = null)

internal fun Number.wrappedNumber(): String = NumberFormat.getIntegerInstance(Locale.FRANCE).format(this)
internal fun LocalDate.wrappedDate(): String = format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE))

internal fun Wrapped.stories(): List<Story> = buildList {
    val year = through.year
    val quiet = days == 0 && answers == 0
    // Select the explanation with the same thresholds as the award.
    val milestone = when {
        days >= 20 -> "au moins 20 jours avec XP"
        answers >= 100 -> "au moins 100 réponses"
        xp >= 300 -> "au moins 300 XP"
        else -> null
    }
    val busy = milestone != null
    val tiny = !busy && days <= 3 && answers <= 10 && !incomplete
    add(Story(Track.COVER, "Hamigo Wrapped", "$year", when {
        incomplete -> "Pico a remonté la bande avec les traces disponibles sur cet appareil."
        quiet -> "Pico a retrouvé la bande de ton année. Il vérifie encore si le micro était branché."
        tiny -> "Le best of de tes révisions. On avait prévu un double album. Un single devrait suffire."
        busy -> "Pico a voulu passer toutes tes révisions à la radio. On lui a proposé une émission quotidienne."
        else -> "Pico a rembobiné ton année radio. On se la repasse ensemble ?"
    }))
    if (answers > 0 || !incomplete) {
        add(Story(Track.ANSWERS, if (answers == 1) "Ta réponse" else "Tes réponses", answers.wrappedNumber(), when {
            answers == 0 -> "Aucune réponse enregistrée ici cette année. En revanche, quel magnifique silence studio."
            answers == 1 && tiny && correct == 1 -> "Une seule réponse, et la bonne. Tu as coupé le micro au sommet de ta carrière."
            answers == 1 && tiny -> "Une réponse. Ce n’était pas la bonne. Hamigo a quand même produit tout un générique."
            tiny -> "Pico connaît tes réponses par cœur. Il faut dire que la tournée a été courte."
            correct == answers -> "Tout juste ! Pico a vérifié deux fois."
            correct == 0 -> "Chaque essai te donne une piste à reprendre. Pico garde la fréquence ouverte."
            else -> if (busy) "Ça en fait, des occasions de progresser !" else "Et pour le reste, on a le droit de rembobiner."
        }))
    }
    if (xp > 0 || !incomplete) add(Story(Track.POWER, "XP de l’année", xp.wrappedNumber(), when {
        xp == 0L && quiet -> "Hamigo a conçu une jauge, un graphique et cet écran pour afficher un zéro. Rentable."
        xp == 0L -> "Aucun XP enregistré ici. Les réponses sans gain de points comptent aussi."
        tiny -> "On a failli faire un graphique. Puis on a vu qu’on pouvait tout raconter sur un timbre."
        days == 1 -> "Tout ça en une seule journée avec XP. Une vraie émission spéciale."
        else -> if (busy) "Tu as fait chauffer les circuits de Pico." else "Ta station prend son rythme."
    }))
    if (days > 0) add(Story(Track.RUN, "Meilleure série avec XP", "$run " + if (run == 1) "jour" else "jours", when {
        run == 1 && tiny -> "Le premier jour, tu étais là. Pour la suite, Hamigo a surtout travaillé son écoute."
        run == 1 -> if (days == 1 && peak != null) "Une seule date pour ce concert, le ${peak.wrappedDate()}. Une édition limitée !" else "Entre deux passages, Pico te garde une place sur la bande."
        run >= 7 -> "Sans lâcher la fréquence une seule journée. Même Pico a pris des notes."
        else -> "Des jours d’affilée à gagner des XP. C’est comme ça qu’une habitude s’installe."
    }))
    if (peak != null && days > 1) add(Story(Track.PEAK, "Pic de puissance", peak.wrappedDate(),
        if (busy) "Si ton antenne a rougi, on sait pourquoi." else "Le jour où tout s’est accordé."))
    val style = Story(Track.STYLE, "Ton style radio", when {
        quiet && incomplete -> "Bande incomplète"
        quiet -> "Silence radio"
        busy && run >= 7 -> "Onde continue"
        busy -> "Haute puissance"
        tiny -> "Émission flash"
        else -> "Fréquence libre"
    }, when {
        quiet && incomplete -> "Trop peu de traces datées pour attribuer un style. Reviens après la synchro."
        quiet -> "Ni réponse ni XP enregistrés ici. Même le souffle de l’antenne a pris des vacances."
        busy && run >= 7 -> "Tu cumules $milestone et une série d’au moins 7 jours. Du solide !"
        busy -> "Tu atteins $milestone, avec une série de moins de 7 jours. Quel signal !"
        tiny -> "Tu restes dans le format court, jusqu’à 10 réponses et 3 jours avec XP. Collector !"
        incomplete -> "Quelques traces datées, mais un historique partiel. Pico reste à l’écoute."
        else -> "Plus de 3 jours avec XP ou de 10 réponses, sans atteindre 20 jours, 100 réponses ou 300 XP."
    })
    add(style)
    add(style.copy(track = Track.FINALE, label = "Ton récap $year",
        note = if (incomplete) "Historique partiel" else null))
}

// Blank metrics remain unknown, rather than turning a missing history into a new zero.
internal fun Wrapped.recap(): List<Pair<String, String>> {
    val hasAnswers = answers > 0 || !incomplete
    val hasXp = days > 0 || !incomplete
    return listOf(
        "Réponses" to if (hasAnswers) answers.wrappedNumber() else "—",
        "Bonnes réponses" to if (hasAnswers) correct.wrappedNumber() else "—",
        "XP gagnés" to if (hasXp) xp.wrappedNumber() else "—",
        "Jours avec XP" to if (hasXp) days.wrappedNumber() else "—",
        "Meilleure série" to when {
            run == 0 -> "—"
            run == 1 -> "1 jour"
            runEnd == null -> "$run jours"
            else -> {
                val fmt = DateTimeFormatter.ofPattern("dd/MM",Locale.FRANCE)
                "$run j (${runEnd.minusDays(run-1L).format(fmt)} – ${runEnd.format(fmt)})"
            }
        },
        "Pic de puissance" to (peak?.let { "${it.wrappedDate()} (${peakXp.wrappedNumber()} XP)" } ?: "—")
    )
}
