package app.hushpod.ui.component.media

import app.hushpod.R
import app.hushpod.ui.hushcast.HushCastAnalyze

/** The confirmation for an audio-check [outcome] (translated; HushCastAnalyze.message is English only). */
fun audioCheckMessageRes(outcome: HushCastAnalyze.Outcome): Int =
    when (outcome) {
        HushCastAnalyze.Outcome.SENT_TO_WORKER -> R.string.lineup_check_sent_to_worker
        HushCastAnalyze.Outcome.STARTED_ON_DEVICE -> R.string.lineup_check_started_on_device
        HushCastAnalyze.Outcome.WAITING_FOR_CHARGER -> R.string.lineup_check_waiting_for_charger
        HushCastAnalyze.Outcome.NEEDS_DOWNLOAD -> R.string.lineup_check_started_on_device
    }

fun audioCheckRetryMessageRes(outcome: HushCastAnalyze.Outcome): Int =
    when (outcome) {
        HushCastAnalyze.Outcome.NEEDS_DOWNLOAD -> R.string.playback_check_downloading_first
        HushCastAnalyze.Outcome.WAITING_FOR_CHARGER -> R.string.playback_check_waiting_for_charger
        else -> audioCheckMessageRes(outcome)
    }
