package dev.taxilane.cli

import dev.taxilane.domain.model.FlutterPubGet
import dev.taxilane.domain.model.NodeDependencies
import dev.taxilane.domain.model.PythonEnvironment

fun preparationLines(podsLines: List<String>, flutter: FlutterPubGet?, node: NodeDependencies?, python: PythonEnvironment?): List<String> =
    podsLines + listOfNotNull(flutter?.let(::flutterPubGetLine), node?.let(::nodeDependenciesLine), python?.let(::pythonEnvironmentLine))
