package app.luxion.shogunai.domain.io

import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.SdkLocation

interface AndroidSdk {

    fun locate(repositoryPath: String): SdkLocation

    suspend fun listAvds(sdk: SdkLocation): List<String>

    suspend fun deviceStates(sdk: SdkLocation): Map<String, EmulatorState> = emulatorStates(sdk, attachedDevices(sdk))

    suspend fun deviceStates(sdk: SdkLocation, serials: Set<String>): Map<String, EmulatorState> =
        emulatorStates(sdk, attachedDevices(sdk).filterKeys { it in serials })

    suspend fun attachedDevices(sdk: SdkLocation): Map<String, String>

    suspend fun emulatorStates(sdk: SdkLocation, attached: Map<String, String>): Map<String, EmulatorState>

    suspend fun deviceProperties(sdk: SdkLocation, serial: String): Map<String, String>?

    fun startEmulator(sdk: SdkLocation, avd: String, consolePort: Int, noWindow: Boolean, audio: Boolean): EmulatorProcess

    suspend fun cloneAvd(base: String, worktreePath: String): String

    fun worktreeAvds(worktreePath: String): List<String>

    fun deleteAvd(name: String)

    suspend fun stopEmulator(sdk: SdkLocation, serial: String)
}

interface EmulatorProcess {

    val isAlive: Boolean

    fun lastLogLines(count: Int): String
}
