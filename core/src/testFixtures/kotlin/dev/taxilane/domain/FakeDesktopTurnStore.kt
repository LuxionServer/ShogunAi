package dev.taxilane.domain

import dev.taxilane.domain.io.DesktopTurnStore
import dev.taxilane.domain.model.DesktopTurn

class FakeDesktopTurnStore(var turn: DesktopTurn? = null) : DesktopTurnStore {

    override fun read(): DesktopTurn? = turn

    override fun write(turn: DesktopTurn?) {
        this.turn = turn
    }
}
