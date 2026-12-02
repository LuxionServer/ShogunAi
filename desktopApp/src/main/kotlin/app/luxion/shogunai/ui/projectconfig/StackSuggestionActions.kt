package app.luxion.shogunai.ui.projectconfig

import app.luxion.shogunai.domain.model.SuggestedProvider

fun ProjectConfigViewModel.acceptSuggestion(provider: SuggestedProvider) {
    when (provider) {
        SuggestedProvider.GRADLE -> setGradleEnabled(true)
        SuggestedProvider.EMULATOR -> setEmulatorEnabled(true)
        SuggestedProvider.IOS_SIMULATOR -> setIosSimulatorEnabled(true)
        SuggestedProvider.XCODE -> setXcodeEnabled(true)
        SuggestedProvider.MAVEN -> setMavenEnabled(true)
        SuggestedProvider.DOCKER_COMPOSE -> setDockerComposeEnabled(true)
        SuggestedProvider.FLUTTER -> setFlutterEnabled(true)
        SuggestedProvider.NODE -> setNodeEnabled(true)
        SuggestedProvider.PYTHON -> setPythonEnabled(true)
    }
}
