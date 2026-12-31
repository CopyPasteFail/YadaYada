package app.hushpod.ui.route.oobe

import androidx.annotation.StringRes
import app.hushpod.R
import app.hushpod.automute.engine.WorkerMode

/**
 * Steps in the M3E Out-Of-Box Experience (OOBE) wizard.
 */
enum class OobeStep(@param:StringRes val titleRes: Int) {
    WELCOME(R.string.oobe_step_welcome),
    AI_MODE(R.string.oobe_step_ai_mode),
    MODEL_DOWNLOAD(R.string.oobe_step_models),
    CONTENT_FILTERS(R.string.oobe_step_filters),
    PODCAST_AND_PERMISSIONS(R.string.oobe_step_shows),
    SCANNER(R.string.oobe_step_scanner)
}

/**
 * Plain-language AI processing modes offered during OOBE.
 */
enum class OobeAiMode {
    ON_DEVICE,
    OWN_COMPUTER
}

/**
 * Snapshot of OOBE state used by [OobeStepNavigator] to determine step progression
 * and button enablement. Pure Kotlin so it can be unit-tested on the JVM.
 */
data class OobeStateSnapshot(
    val currentStep: OobeStep = OobeStep.WELCOME,
    val selectedAiMode: OobeAiMode? = null,
    val modelsReady: Boolean = false,
    val modelDownloadSkipped: Boolean = false,
    /** The download is queued or running in the background (it keeps going after the wizard). */
    val modelDownloadQueued: Boolean = false,
    val workerUrl: String = "",
    val workerVerified: Boolean = false
)

object OobeStepNavigator {

    fun initialAiMode(
        workerMode: WorkerMode,
        selfHostedUrlSet: Boolean,
    ): OobeAiMode? = when (workerMode) {
        WorkerMode.SELF_HOSTED -> if (selfHostedUrlSet) OobeAiMode.OWN_COMPUTER else OobeAiMode.ON_DEVICE
        WorkerMode.OFF -> OobeAiMode.ON_DEVICE
    }

    /** The processing mode a choice in the wizard stands for. */
    fun workerModeFor(aiMode: OobeAiMode): WorkerMode = when (aiMode) {
        OobeAiMode.ON_DEVICE -> WorkerMode.OFF
        OobeAiMode.OWN_COMPUTER -> WorkerMode.SELF_HOSTED
    }

    /**
     * Returns the ordered list of steps for the given [aiMode].
     * On-device model download is inline inside [OobeStep.AI_MODE].
     */
    fun visibleSteps(aiMode: OobeAiMode?): List<OobeStep> = listOf(
        OobeStep.WELCOME,
        OobeStep.AI_MODE,
        OobeStep.CONTENT_FILTERS,
        OobeStep.PODCAST_AND_PERMISSIONS,
        OobeStep.SCANNER
    )

    /**
     * Returns the next step after [current], or `null` if [current] is the final step.
     */
    fun nextStep(current: OobeStep, aiMode: OobeAiMode?): OobeStep? {
        val steps = visibleSteps(aiMode)
        val index = steps.indexOf(current)
        if (index == -1 || index >= steps.lastIndex) return null
        return steps[index + 1]
    }

    /**
     * Returns the previous step before [current], or `null` if [current] is the first step.
     */
    fun previousStep(current: OobeStep, aiMode: OobeAiMode?): OobeStep? {
        val steps = visibleSteps(aiMode)
        val index = steps.indexOf(current)
        if (index <= 0) return null
        return steps[index - 1]
    }

    /** 1-based position of [current] among the visible steps, for "Step x of y". */
    fun stepNumber(current: OobeStep, aiMode: OobeAiMode?): Int =
        visibleSteps(aiMode).indexOf(current) + 1

    /**
     * Returns a 0f..1f progress fraction for the top `LinearWavyProgressIndicator`.
     */
    fun progressFraction(current: OobeStep, aiMode: OobeAiMode?): Float {
        val steps = visibleSteps(aiMode)
        val index = steps.indexOf(current)
        if (index == -1 || steps.isEmpty()) return 0f
        return (index + 1).toFloat() / steps.size.toFloat()
    }

    /**
     * Returns whether the primary Next/Continue button should be enabled on [state].
     */
    fun canProceed(state: OobeStateSnapshot): Boolean = when (state.currentStep) {
        OobeStep.WELCOME -> true
        OobeStep.AI_MODE -> when (state.selectedAiMode) {
            null -> false
            OobeAiMode.ON_DEVICE -> true
            OobeAiMode.OWN_COMPUTER -> state.workerUrl.isNotBlank() && state.workerVerified
        }
        OobeStep.MODEL_DOWNLOAD -> state.modelsReady || state.modelDownloadSkipped || state.modelDownloadQueued
        OobeStep.CONTENT_FILTERS -> true
        OobeStep.PODCAST_AND_PERMISSIONS -> true
        OobeStep.SCANNER -> true
    }
}
