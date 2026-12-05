package dev.taxilane.ui.worktree

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.classifyOrigin
import dev.taxilane.domain.usecase.formatEnvironment
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.DangerTextButton
import dev.taxilane.ui.components.DropdownSelector
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.IconAction
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.ProgressSize
import dev.taxilane.ui.components.SecondaryButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.machine.DesktopTurnWatch
import dev.taxilane.ui.machine.PhysicalDevicesWatch
import dev.taxilane.ui.worktree.inspector.AgentSection
import dev.taxilane.ui.worktree.inspector.EnvironmentSection
import dev.taxilane.ui.worktree.inspector.InspectorHeader
import dev.taxilane.ui.worktree.inspector.ProvisioningSection
import dev.taxilane.ui.worktree.inspector.ResourcesSection
import dev.taxilane.ui.worktree.inspector.runsWithLabel
import dev.taxilane.ui.worktree.inspector.StatusSection

@Composable
fun WorktreeDetailPane(
    worktree: Worktree,
    projectConfig: ProjectConfig,
    viewModel: ProjectWorktrees,
    modifier: Modifier = Modifier,
    projectName: String? = null,
    projectId: String? = null,
    desktopTurn: DesktopTurnWatch = DesktopTurnWatch.NONE,
    physicalDevices: PhysicalDevicesWatch = PhysicalDevicesWatch.NONE,
    openWithRequests: Int = 0,
) {
    val strings = LocalStrings.current
    val status = viewModel.statuses[worktree.path]
    val origin = classifyOrigin(worktree, projectConfig, viewModel.herdrWorktreesRoot, viewModel.orcaOrigins)
    LaunchedEffect(worktree.path) { viewModel.loadDetail(worktree) }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        InspectorHeader(worktree, origin, projectName, projectConfig.worktreesRoot, viewModel.home)
        WorktreeActionBar(viewModel, worktree, openWithRequests = openWithRequests)
        viewModel.actionErrors[worktree.path]?.let { failure ->
            ErrorNotice(
                error = failure,
                onDismiss = { viewModel.dismissActionError(worktree.path) },
                projectId = projectId,
                onRetry = viewModel.actionRetry(worktree.path),
            )
        }
        viewModel.releaseNotices[worktree.path]?.forEach { notice ->
            Notice(
                kind = NoticeKind.INFO,
                message = strings.releasedNotice(notice.kind, notice.released, notice.forWorktree),
                onDismiss = { viewModel.dismissReleaseNotices(worktree.path) },
            )
        }
        StatusSection(status, viewModel.mainBranch?.name)
        AgentSection(
            worktree,
            viewModel.agents,
            viewModel.agentsReadAt,
            runsWith = runsWithLabel(viewModel.agentFor(worktree).displayName, (viewModel.tools.defaultRunner ?: RunnerId.HERDR).displayName),
        )
        EnvironmentSection(
            viewModel.environments[worktree.path],
            viewModel.ports[worktree.path].orEmpty(),
            viewModel.observedPorts[worktree.path].orEmpty(),
        )
        ResourcesSection(worktree, viewModel, desktopTurn, physicalDevices)
        ProvisioningSection(
            worktree = worktree,
            state = viewModel.provisioning[worktree.path],
            isProvisioning = worktree.path in viewModel.provisioningInProgress,
            onProvision = { viewModel.provision(worktree) },
        )
    }
}
