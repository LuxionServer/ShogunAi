package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.FlutterPubGet
import app.luxion.shogunai.domain.model.NodeDependencies
import app.luxion.shogunai.domain.model.PythonEnvironment

fun preparationLines(podsLines: List<String>, flutter: FlutterPubGet?, node: NodeDependencies?, python: PythonEnvironment?): List<String> =
    podsLines + listOfNotNull(flutter?.let(::flutterPubGetLine), node?.let(::nodeDependenciesLine), python?.let(::pythonEnvironmentLine))
