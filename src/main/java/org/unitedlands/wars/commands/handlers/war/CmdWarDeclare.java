package org.unitedlands.wars.commands.handlers.war;

import java.util.List;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.commands.CmdWar;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.utils.GeopolUtils;
import org.unitedlands.wars.utils.WarBookUtils;

@UnitedSubCommand(parent = CmdWar.class, name = "declare", description = "Declares a war", usage = "/war declare", playerOnly = true)
public class CmdWarDeclare implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        var player = (Player) sender;

        var heldItem = player.getInventory().getItemInMainHand();
        if (heldItem == null || !heldItem.getType().equals(Material.WRITTEN_BOOK) || !WarBookUtils.isWarBook(heldItem)) {
            United.messenger().send(sender, "player.war.declare.no-war-book");
            return;
        }

        var warBookData = WarBookUtils.getWarBookData(heldItem);
        if (warBookData == null) {
            United.messenger().send(sender, "player.war.declare.no-war-book");
            return;
        }

        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null) {
            United.messenger().send(sender, "errors.no-citizen-data");
            return;
        }

        var warGoalId = (String) warBookData.get("wargoal");
        var declarerId = (String) warBookData.get("declarerId");
        var targetId = (String) warBookData.get("targetId");
        if (warGoalId == null || declarerId == null || targetId == null) {
            United.messenger().send(sender, "player.war.declare.no-war-book");
            return;
        }

        var warGoal = WarManager.instance().getWarGoal(warGoalId);
        if (warGoal == null) {
            United.messenger().send(sender, "player.war.book.unknown-war-goal", warGoalId);
            return;
        }

        var goalSettings = warGoal.getSettings();
        if (goalSettings == null) {
            United.messenger().send(sender, "errors.generic");
            return;
        }

        GeopolObject declarer = GeopolUtils.getGeopolObject(UUID.fromString(declarerId));
        GeopolObject target = GeopolUtils.getGeopolObject(UUID.fromString(targetId));

        if (declarer == null || target == null) {
            United.messenger().send(sender, "errors.generic");
            return;
        }

        if (!WarManager.instance().canDeclareFor(citizen, declarer, goalSettings.requiredRank())) {
            United.messenger().send(sender, "player.war.declare.not-declarer", declarer.getDisplayName());
            return;
        }

        var availabilityResult = WarManager.instance().validateWarZoneAvailability(declarer, target);
        if (!availabilityResult.valid()) {
            United.messenger().send(sender, "player.war.book.validation-error", availabilityResult.message());
            return;
        }

        // Do validation (internal & external)
        var validationResult = warGoal.validate(declarer, target);
        if (!validationResult.valid()) {
            United.messenger().send(sender, "player.war.book.validation-error", validationResult.message());
            return;
        }

        var warName = WarBookUtils.getWarName(heldItem);
        if (!WarManager.instance().isValidWarTitle(warName)) {
            United.messenger().send(sender, "player.war.declare.title-invalid");
            return;
        }
        if (!WarManager.instance().isWarTitleAvailable(warName, null)) {
            United.messenger().send(sender, "player.war.declare.title-in-use", warName);
            return;
        }

        var warDescription = WarBookUtils.getWarDescription(heldItem);

        War war = War.create(warGoal, declarer, target, warName, warDescription);
        if (war == null) {
            United.messenger().send(sender, "player.war.book.validation-error", United.messenger().get("errors.war-setup-failed"));
            return;
        }

        var registrationResult = WarManager.instance().registerWar(war);
        if (!registrationResult.valid()) {
            United.messenger().send(sender, "player.war.declare.registration-failed", registrationResult.message());
            return;
        }

        player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.AIR));
    }

}
