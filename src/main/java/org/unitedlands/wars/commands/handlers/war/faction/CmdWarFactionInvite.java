package org.unitedlands.wars.commands.handlers.war.faction;

import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarValidator;

@UnitedSubCommand(
    parent = CmdWarFaction.class,
    name = "invite",
    description = "Invites a country or settlement to join the war faction",
    usage = "/war faction invite <faction_name> <target>",
    playerOnly = true,
    catchAll = true
)
public class CmdWarFactionInvite implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        switch (args.length) {
            case 1:
                return WarRegistry.instance().getLedFactionNames(sender);
            case 2:
                var options = UnitedLandsDataManager.instance().getCountryNames();
                options.addAll(UnitedLandsDataManager.instance().getSettlementNames());
                return options;
        }
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var player = (Player) sender;

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!faction.isFactionLeader(player.getUniqueId())) {
            United.messenger().send(sender, "player.faction.not-faction-leader");
            return;
        }

        var receiver = UnitedLandsDataManager.instance().getGeopolObject(args[1]);
        if (receiver == null) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        var result = WarValidator.instance().validateInvite(faction, receiver);
        if (!result.valid()) {
            United.messenger().send(sender, "player.invite.validation-error", result.message());
            return;
        }

        var receiverLeader = getReceiverLeader(receiver);
        var receiverPlayer = receiverLeader != null ? Bukkit.getPlayer(receiverLeader.getUuid()) : null;
        if (receiverPlayer == null || !receiverPlayer.isOnline()) {
            United.messenger().send(sender, "player.invite.receiver-leader-offline", receiver.getCleanName());
            return;
        }

        var inviterId = player.getUniqueId();
        var title = United.messenger().get("player.invite.confirm", player.getName(), receiver.getCleanName(), faction.getCleanName(),
                faction.getWar().getCleanTitle());

        new Confirmation("war-invite")
                .setValidator(() -> revalidate(faction, receiver, receiverLeader, receiverPlayer, inviterId))
                .setRunnable(() -> {
                    faction.getWar().getWarGoal().joinWar(receiver, faction);
                    United.messenger().broadcast("player.invite.joined", receiver.getDisplayName(), faction.getColoredName(),
                            faction.getWar().getCleanTitle());
                })
                .setTitle(title)
                .setSender(player)
                .setReceiver(receiverPlayer)
                .send();
    }

    private boolean revalidate(WarFaction faction, GeopolObject receiver, Citizen receiverLeader, Player receiverPlayer, UUID inviterId) {
        var inviter = Bukkit.getPlayer(inviterId);

        if (!faction.isFactionLeader(inviterId) || !isLeaderOf(receiverLeader, receiver)) {
            United.messenger().send(receiverPlayer, "player.invite.invite-invalid");
            return false;
        }

        var result = WarValidator.instance().validateInvite(faction, receiver);
        if (!result.valid()) {
            United.messenger().send(receiverPlayer, "player.invite.invite-invalid");
            United.messenger().send(receiverPlayer, "player.invite.validation-error", result.message());
            if (inviter != null)
                United.messenger().send(inviter, "player.invite.validation-error", result.message());
            return false;
        }

        return true;
    }

    private Citizen getReceiverLeader(GeopolObject receiver) {
        if (receiver instanceof Country country)
            return country.getLeader();
        if (receiver instanceof Settlement settlement)
            return settlement.getMayor();
        return null;
    }

    private boolean isLeaderOf(Citizen citizen, GeopolObject receiver) {
        if (receiver instanceof Country country)
            return country.equals(citizen.getCountry()) && citizen.isLeader();
        if (receiver instanceof Settlement settlement)
            return settlement.equals(citizen.getSettlement()) && citizen.isMayor();
        return false;
    }

}
