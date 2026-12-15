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
    name = "duration",
    description = "Shows or sets the remaining duration of a war, counted from its start if it is still pending",
    usage = "/uwa war duration <war> [minutes]",
    catchAll = true
)
public class CmdWarAdminWarDuration implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarTitles();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length < 1 || args.length > 2) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var isActive = Boolean.TRUE.equals(war.isActive());
        var durationStart = isActive ? System.currentTimeMillis() : war.getScheduledBeginTime();

        if (args.length == 1) {
            var remaining = Math.max(0, war.getScheduledEndTime() - durationStart);
            United.messenger().send(sender, isActive ? "admin.war.duration.show-active" : "admin.war.duration.show-pending",
                    war.getCleanTitle(), United.formatter().formatDuration(remaining));
            return;
        }

        long minutes;
        try {
            minutes = Long.parseLong(args[1]);
        } catch (NumberFormatException ex) {
            minutes = -1;
        }
        if (minutes < 1) {
            United.messenger().send(sender, "admin.war.duration.invalid-value", args[1]);
            return;
        }

        war.setScheduledEndTime(durationStart + minutes * 60_000L);
        WarManager.instance().saveChangedData();

        United.logger().info(String.format("%s set the remaining duration of war '%s' to %d minute(s).", sender.getName(), war.getTitle(), minutes),
                "UnitedWars");
        United.messenger().send(sender, isActive ? "admin.war.duration.set-active" : "admin.war.duration.set-pending", war.getCleanTitle(),
                United.formatter().formatDuration(minutes * 60_000L));
    }

}
