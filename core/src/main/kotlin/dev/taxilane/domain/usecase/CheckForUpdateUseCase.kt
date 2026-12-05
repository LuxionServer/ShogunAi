package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.ReleaseSource
import dev.taxilane.domain.io.UpdatePreferenceRepository
import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.HostArchitecture
import dev.taxilane.domain.model.UpdateCheck
import dev.taxilane.domain.model.UpdateCheckMode
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.updateAction

class CheckForUpdateUseCase(
    private val source: ReleaseSource,
    private val preferences: UpdatePreferenceRepository,
    private val detectChannel: DetectInstallChannelUseCase,
    runningVersion: String,
    private val architecture: HostArchitecture,
) {
    private val running: AppVersion = AppVersion.parse(runningVersion) ?: AppVersion.DEVELOPMENT

    suspend operator fun invoke(mode: UpdateCheckMode): Result<UpdateCheck> {
        val settings = preferences.load()
        if (mode == UpdateCheckMode.AUTOMATIC && !(settings.checkAutomatically && running != AppVersion.DEVELOPMENT)) {
            return Result.success(UpdateCheck.NotDue)
        }
        return source.published().mapCatching { releases ->
            val release = releases.maxByOrNull { it.version }
                ?: throw WorktreeError.UpdateCheckFailed("No published release")
            val skipped = mode == UpdateCheckMode.AUTOMATIC && settings.skippedVersion?.let { release.version <= it } == true
            if (release.version <= running || skipped) {
                UpdateCheck.UpToDate(running)
            } else {
                val channel = detectChannel()
                val notes = releases.filter { it.version > running }.sortedByDescending { it.version }.map { it.versionNotes() }
                UpdateCheck.Available(running, release, channel, channel.updateAction(release, architecture), notes)
            }
        }
    }
}
