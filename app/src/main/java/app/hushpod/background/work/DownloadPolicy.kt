package app.hushpod.background.work

import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.engine.DownloadAnalysisMethod
import app.hushpod.scanner.StationPortabilityManager

internal fun downloadAnalysisMethod(
    requested: DownloadAnalysisMethod,
    disabled: Boolean,
    adMode: AdPolicyMode,
    wordMuting: Boolean,
    privateFeed: Boolean,
): DownloadAnalysisMethod =
    when {
        disabled || (adMode == AdPolicyMode.OFF && !wordMuting) -> DownloadAnalysisMethod.SKIP_ANALYSIS
        requested == DownloadAnalysisMethod.SKIP_ANALYSIS -> requested
        privateFeed -> DownloadAnalysisMethod.ON_DEVICE
        else -> requested
    }

internal fun canSendMediaLinks(vararg links: String): Boolean =
    links.filter(String::isNotBlank).all {
        it.startsWith("https://", ignoreCase = true) && !StationPortabilityManager.isPrivateFeedUrl(it)
    }
