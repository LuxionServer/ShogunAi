package dev.taxilane.domain

import dev.taxilane.domain.io.HerdrConfigSource

class FakeHerdrConfigSource(private val root: String = "/home/dev/.herdr/worktrees") : HerdrConfigSource {

    override fun worktreesRoot(): String = root
}
