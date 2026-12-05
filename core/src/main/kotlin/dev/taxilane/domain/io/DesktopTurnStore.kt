package dev.taxilane.domain.io

import dev.taxilane.domain.model.DesktopTurn

interface DesktopTurnStore {

    fun read(): DesktopTurn?

    fun write(turn: DesktopTurn?)
}
