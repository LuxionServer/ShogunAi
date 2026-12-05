package dev.taxilane.infrastructure

import java.nio.file.Files
import java.nio.file.Path

class NioTrash(private val home: String, private val now: () -> Long = System::currentTimeMillis) {

    fun move(path: String) {
        val source = Path.of(path)
        val trash = Files.createDirectories(Path.of(home, ".Trash"))
        val name = source.fileName.toString()
        val target = trash.resolve(name).takeIf { !Files.exists(it) } ?: trash.resolve("${name.substringBeforeLast(".app")} ${now()}.app")
        Files.move(source, target)
    }
}
