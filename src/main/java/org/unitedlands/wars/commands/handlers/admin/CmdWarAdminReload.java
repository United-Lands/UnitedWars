package org.unitedlands.wars.commands.handlers.admin;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.registrars.messages.UnitedMessagesRegistrar;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.commands.CmdWarAdmin;
import org.unitedlands.wars.schedulers.WarScheduler;

@UnitedSubCommand(
    parent = CmdWarAdmin.class, 
    name = "reload", 
    description = "Reloads config", 
    usage = "/uwa reload"
)

public class CmdWarAdminReload implements UnitedCommandExecutor {

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        WarScheduler.instance().shutdown();

        UnitedWars.instance().reloadConfig();
        UnitedWarsConfig.get().reload();
        UnitedMessagesRegistrar.reload(UnitedWars.instance());
        UnitedWars.instance().registerGeopolAttributes();

        WarScheduler.instance().initialize();

        United.messenger().send(sender, "reload");
    }

    

}
