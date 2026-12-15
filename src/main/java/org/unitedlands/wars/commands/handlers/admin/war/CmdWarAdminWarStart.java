package org.unitedlands.wars.commands.handlers.admin.war;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminWar.class,
    name = "start",
    description = "Force-starts a pending war, skipping the rest of its warmup",
    usage = "/uwa war start <war>",
    catchAll = true
)
public class CmdWarAdminWarStart implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getPendingWarTitles();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (Boolean.TRUE.equals(war.isActive()) || Boolean.TRUE.equals(war.hasEnded())) {
            United.messenger().send(sender, "admin.war.start.not-pending", war.getCleanTitle());
            return;
        }

        var result = WarManager.instance().forceStartWar(war);
        if (!result.valid()) {
            United.messenger().send(sender, "admin.war.start.validation-error", result.message());
            return;
        }

        United.logger().info(String.format("%s force-started war '%s'.", sender.getName(), war.getTitle()), "UnitedWars");
        United.messenger().send(sender, "admin.war.start.success", war.getCleanTitle());
    }

}
