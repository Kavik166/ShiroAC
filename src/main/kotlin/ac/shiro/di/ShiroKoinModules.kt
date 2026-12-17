/*
 * This file is part of Shard - https://github.com/KaelusAI/Shard
 * Copyright (C) 2026 KaelusAI
 *
 * Shard is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Shard is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ac.shiro.di

import ac.shiro.PacketEventsLoader
import ac.shiro.Shiro
import ac.shiro.ShiroCore
import ac.shiro.ShiroReloader
import ac.shiro.ai.label.LabelCatalog
import ac.shiro.alert.AlertManager
import ac.shiro.alert.NetworkPublisher
import ac.shiro.api.alert.AlertService
import ac.shiro.api.detection.DetectionService
import ac.shiro.api.exemption.ExemptionService
import ac.shiro.api.history.HistoryService
import ac.shiro.api.impl.AlertServiceImpl
import ac.shiro.api.impl.ApiTasks
import ac.shiro.api.impl.DetectionServiceImpl
import ac.shiro.api.impl.ExemptionServiceImpl
import ac.shiro.api.impl.HistoryServiceImpl
import ac.shiro.api.impl.MitigationServiceImpl
import ac.shiro.api.impl.NetworkServiceImpl
import ac.shiro.api.impl.PlayerServiceImpl
import ac.shiro.api.impl.PunishmentServiceImpl
import ac.shiro.api.impl.Sessions
import ac.shiro.api.impl.ShiroImpl
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.api.mitigation.MitigationService
import ac.shiro.api.network.NetworkService
import ac.shiro.api.player.PlayerService
import ac.shiro.api.punishment.PunishmentService
import ac.shiro.command.CommandManager
import ac.shiro.command.CommandRegister
import ac.shiro.command.ShiroCommand
import ac.shiro.command.TargetResolver
import ac.shiro.command.commands.admin.AlertsCommand
import ac.shiro.command.commands.admin.BrandsCommand
import ac.shiro.command.commands.admin.BufferCommand
import ac.shiro.command.commands.admin.CollectCommand
import ac.shiro.command.commands.admin.DummyCommand
import ac.shiro.command.commands.admin.ConnectCommand
import ac.shiro.command.commands.admin.EditorCommand
import ac.shiro.command.commands.admin.ExemptCommand
import ac.shiro.command.commands.admin.MitigationsCommand
import ac.shiro.command.commands.admin.PunishCommand
import ac.shiro.command.commands.admin.ReloadCommand
import ac.shiro.command.commands.admin.SetupCommand
import ac.shiro.command.commands.admin.SuspiciousCommand
import ac.shiro.command.commands.info.HelpCommand
import ac.shiro.command.commands.info.HistoryCommand
import ac.shiro.command.commands.info.LogsCommand
import ac.shiro.command.commands.info.MonitorCommand
import ac.shiro.command.commands.info.MonitorInfoCommand
import ac.shiro.command.commands.info.MonitorOutputSelector
import ac.shiro.command.commands.info.MonitorSettingsCommand
import ac.shiro.command.commands.info.ProfileCommand
import ac.shiro.command.commands.info.StatsCommand
import ac.shiro.command.commands.info.ViewCommand
import ac.shiro.command.handler.ShiroCommandFailureHandler
import ac.shiro.config.ConfigManager
import ac.shiro.config.LocaleManager
import ac.shiro.config.yaml.YamlFileStore
import ac.shiro.connect.ConnectService
import ac.shiro.connect.CredentialsStore
import ac.shiro.connect.DeviceFlowPoller
import ac.shiro.data.CollectManager
import ac.shiro.data.DatasetUploader
import ac.shiro.database.DatabaseManager
import ac.shiro.debug.DebugManager
import ac.shiro.detection.AiSnapshotStore
import ac.shiro.detection.InferenceServices
import ac.shiro.detection.PersistentBufferService
import ac.shiro.detection.Predictions
import ac.shiro.detection.SuspicionPolicy
import ac.shiro.editor.EditorApply
import ac.shiro.editor.EditorSessionStore
import ac.shiro.editor.EditorSnapshotBuilder
import ac.shiro.editor.ResultGuard
import ac.shiro.editor.SessionKind
import ac.shiro.http.ShiroHttp
import ac.shiro.integration.WorldGuardManager
import ac.shiro.mitigation.HitStamps
import ac.shiro.mitigation.MitigationLogStore
import ac.shiro.mitigation.MitigationRuntime
import ac.shiro.mitigation.MitigationScoreStore
import ac.shiro.mitigation.MitigationScorer
import ac.shiro.mitigation.MitigationSettingsSource
import ac.shiro.mitigation.MitigationSkip
import ac.shiro.mitigation.RuleEngine
import ac.shiro.monitor.MonitorServices
import ac.shiro.monitor.core.ComponentCache
import ac.shiro.monitor.core.MonitorSampler
import ac.shiro.monitor.core.MonitorSettingsService
import ac.shiro.monitor.core.ScoreboardPacketBridge
import ac.shiro.monitor.core.ScoreboardSlotObserver
import ac.shiro.monitor.core.ScoreboardSlotRegistry
import ac.shiro.monitor.hud.MonitorFrameBuilder
import ac.shiro.monitor.hud.MonitorHudService
import ac.shiro.monitor.hud.MonitorLiveChatListener
import ac.shiro.monitor.hud.MonitorOutput
import ac.shiro.monitor.hud.MonitorOutputFailureSink
import ac.shiro.monitor.hud.MonitorOutputFailures
import ac.shiro.monitor.hud.MonitorOutputGuard
import ac.shiro.monitor.hud.MonitorOutputRegistry
import ac.shiro.monitor.hud.MonitorRuntime
import ac.shiro.monitor.hud.MonitorTargetIndex
import ac.shiro.monitor.hud.MonitorTargetsService
import ac.shiro.monitor.hud.output.ActionBarOutput
import ac.shiro.monitor.hud.output.BossBarOutput
import ac.shiro.monitor.hud.output.ChatOutput
import ac.shiro.monitor.hud.output.ChatSink
import ac.shiro.monitor.hud.output.SidebarOutput
import ac.shiro.monitor.hud.output.TabListOutput
import ac.shiro.monitor.view.MonitorViewService
import ac.shiro.network.NetworkAlertService
import ac.shiro.network.NetworkServices
import ac.shiro.network.NetworkSuspiciousService
import ac.shiro.network.RedisManager
import ac.shiro.packet.ClientActions
import ac.shiro.packet.ClientBrandHandler
import ac.shiro.packet.FlyingProcessor
import ac.shiro.packet.PacketListener
import ac.shiro.packet.PacketSendListener
import ac.shiro.panel.PanelClient
import ac.shiro.panel.PanelSessionService
import ac.shiro.panel.PendingLinkStore
import ac.shiro.panel.ServerLink
import ac.shiro.panel.SessionRunner
import ac.shiro.platform.scheduler.PlatformScheduler
import ac.shiro.platform.scheduler.PlatformSchedulerFactory
import ac.shiro.player.ExemptManager
import ac.shiro.player.PlayerDataManager
import ac.shiro.player.PlayerDirectory
import ac.shiro.player.PlayerPersistence
import ac.shiro.player.PlayerThreadRefreshListener
import ac.shiro.player.ShiroPlayerFactory
import ac.shiro.punishment.PunishmentManager
import ac.shiro.punishment.cloud.PunishmentSync
import ac.shiro.region.RegionProvider
import ac.shiro.scheduler.SchedulerService
import ac.shiro.training.TrainingDummies
import ac.shiro.sender.Sender
import ac.shiro.sender.SenderFactory
import ac.shiro.server.AIServerProvider
import ac.shiro.telemetry.TelemetryService
import ac.shiro.utils.Messages
import ac.shiro.utils.WallClock
import java.util.logging.Logger
import kotlin.random.Random
import net.kyori.adventure.platform.bukkit.BukkitAudiences
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.incendo.cloud.SenderMapper
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

fun shiroModules(plugin: Shiro, packetEvents: PacketEventsLoader) =
  listOf(
    module { single { packetEvents } },
    coreModule(plugin),
    monitorModule(),
    apiModule(),
    commandModule(),
    checkModule(),
  )

@Suppress("LongMethod")
private fun coreModule(plugin: Shiro) = module {
  single { plugin }
  single { BukkitAudiences.create(plugin) }
  single<Logger> { plugin.logger }
  single<Server> { plugin.server }
  single<PlatformScheduler> { PlatformSchedulerFactory.create() }
  singleOf(::ShiroEvents)
  singleOf(::Predictions)
  singleOf(::ShiroHttp)
  singleOf(::Messages)

  singleOf(::SchedulerService)
  singleOf(::CredentialsStore)
  singleOf(::ConfigManager)
  singleOf(::ConnectService)
  singleOf(::DeviceFlowPoller)
  singleOf(::PanelClient)
  singleOf(::PanelSessionService)
  single { PendingLinkStore(plugin.dataFolder) }
  singleOf(::ServerLink)
  single {
    val folder = plugin.dataFolder
    SessionRunner(
      plugin = plugin,
      reloader = get(),
      sessions = get(),
      snapshots = EditorSnapshotBuilder(folder),
      apply = EditorApply(folder, YamlFileStore(folder, plugin.logger)),
      guard = ResultGuard(),
      scheduler = get(),
      stores =
        mapOf(
          SessionKind.SETUP to EditorSessionStore(folder, SessionKind.SETUP),
          SessionKind.EDITOR to EditorSessionStore(folder, SessionKind.EDITOR),
        ),
    )
  }
  singleOf(::PunishmentSync)
  singleOf(::TelemetryService)
  singleOf(::LocaleManager)
  singleOf(::DatabaseManager)
  singleOf(::DebugManager)
  singleOf(::AIServerProvider)
  singleOf(::AlertManager)
  singleOf(::RedisManager)
  singleOf(::NetworkAlertService) bind NetworkPublisher::class
  singleOf(::NetworkSuspiciousService)
  singleOf(::SuspicionPolicy)
  single { ComponentCache() }
  singleOf(::MonitorSampler)
  singleOf(::ScoreboardPacketBridge)
  singleOf(::ScoreboardSlotRegistry)
  singleOf(::ScoreboardSlotObserver)
  singleOf(::MonitorSettingsService)
  singleOf(::MonitorViewService)
  singleOf(::ExemptManager)
  singleOf(::DatasetUploader)
  singleOf(::CollectManager)
  singleOf(::TrainingDummies)
  singleOf(::PersistentBufferService)
  singleOf(::WorldGuardManager)
  single<RegionProvider> { get<WorldGuardManager>() }

  single<WallClock> { WallClock.SYSTEM }
  single<Random> { Random.Default }
  single {
    val config = get<ConfigManager>()
    MitigationSettingsSource { config.mitigationSettings }
  }
  singleOf(::HitStamps)
  singleOf(::MitigationScorer)
  singleOf(::MitigationSkip)
  singleOf(::RuleEngine)
  singleOf(::MitigationScoreStore)
  singleOf(::MitigationLogStore)
  singleOf(::AiSnapshotStore)
  singleOf(::MitigationRuntime)

  singleOf(::SenderFactory).bind<SenderMapper<CommandSender, Sender>>()

  singleOf(::ShiroCommandFailureHandler)

  singleOf(::PlayerPersistence)
  singleOf(::PlayerDataManager)
  singleOf(::FlyingProcessor)
  singleOf(::ClientActions)
  singleOf(::PacketListener)
  singleOf(::PacketSendListener)

  singleOf(::NetworkServices)
  singleOf(::ShiroReloader)
  singleOf(::ShiroCore)
}

private fun monitorModule() = module {
  singleOf(::MonitorServices)
  single<LabelCatalog> { get<ConfigManager>().labelCatalog }
  singleOf(::MonitorFrameBuilder)
  singleOf(::MonitorTargetIndex)
  singleOf(::MonitorTargetsService)
  singleOf(::MonitorOutputSelector)
  single { MonitorOutputFailures() } bind MonitorOutputFailureSink::class
  single<ChatSink> {
    val messages = get<Messages>()
    ChatSink { viewer, raw -> messages.sendMessage(viewer, messages.format(raw)) }
  }
  singleOf(::ActionBarOutput)
  singleOf(::BossBarOutput)
  singleOf(::SidebarOutput)
  singleOf(::ChatOutput)
  singleOf(::TabListOutput)
  single {
    val logger = get<Logger>()
    val failures = get<MonitorOutputFailureSink>()
    val outputs =
      listOf<MonitorOutput>(
        get<ActionBarOutput>(),
        get<BossBarOutput>(),
        get<SidebarOutput>(),
        get<ChatOutput>(),
        get<TabListOutput>(),
      )
    MonitorOutputRegistry(outputs.map { MonitorOutputGuard(it, logger, failures) })
  }
  singleOf(::MonitorHudService)
  singleOf(::MonitorLiveChatListener)
  singleOf(::MonitorRuntime)
}

private fun apiModule() = module {
  singleOf(::Sessions)
  singleOf(::ApiTasks)
  singleOf(::PlayerServiceImpl).bind<PlayerService>()
  singleOf(::DetectionServiceImpl).bind<DetectionService>()
  singleOf(::PunishmentServiceImpl).bind<PunishmentService>()
  singleOf(::MitigationServiceImpl).bind<MitigationService>()
  singleOf(::ExemptionServiceImpl).bind<ExemptionService>()
  singleOf(::AlertServiceImpl).bind<AlertService>()
  singleOf(::HistoryServiceImpl).bind<HistoryService>()
  singleOf(::NetworkServiceImpl).bind<NetworkService>()
  singleOf(::ShiroImpl)
}

private fun commandModule() = module {
  includes(adminCommandsModule(), infoCommandsModule())

  single { CommandRegister(get(), getAll(), get(), get()) }
  singleOf(::CommandManager)
}

private fun adminCommandsModule() = module {
  singleOf(::AlertsCommand).bind<ShiroCommand>()
  singleOf(::BrandsCommand).bind<ShiroCommand>()
  singleOf(::ConnectCommand).bind<ShiroCommand>()
  singleOf(::CollectCommand).bind<ShiroCommand>()
  singleOf(::DummyCommand).bind<ShiroCommand>()
  singleOf(::EditorCommand).bind<ShiroCommand>()
  singleOf(::MitigationsCommand).bind<ShiroCommand>()
  singleOf(::SetupCommand).bind<ShiroCommand>()
  singleOf(::ExemptCommand).bind<ShiroCommand>()
  singleOf(::PunishCommand).bind<ShiroCommand>()
  singleOf(::BufferCommand).bind<ShiroCommand>()
  singleOf(::ReloadCommand).bind<ShiroCommand>()
  singleOf(::SuspiciousCommand).bind<ShiroCommand>()
}

private fun infoCommandsModule() = module {
  singleOf(::HelpCommand).bind<ShiroCommand>()
  singleOf(::HistoryCommand).bind<ShiroCommand>()
  singleOf(::LogsCommand).bind<ShiroCommand>()
  singleOf(::MonitorCommand).bind<ShiroCommand>()
  singleOf(::MonitorSettingsCommand).bind<ShiroCommand>()
  singleOf(::MonitorInfoCommand).bind<ShiroCommand>()
  singleOf(::ProfileCommand).bind<ShiroCommand>()
  singleOf(::StatsCommand).bind<ShiroCommand>()
  singleOf(::ViewCommand).bind<ShiroCommand>()
}

private fun checkModule() = module {
  singleOf(::PunishmentManager)
  singleOf(::InferenceServices)
  singleOf(::ClientBrandHandler)
  singleOf(::ShiroPlayerFactory)
  singleOf(::PlayerThreadRefreshListener)
  singleOf(::PlayerDirectory)
  singleOf(::TargetResolver)
}
