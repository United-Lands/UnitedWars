package org.unitedlands.wars.listeners;

import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.unitedlands.classes.infoscreen.InfoScreen;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.infoscreens.WarDeclaredInfoScreen;
import org.unitedlands.wars.classes.infoscreens.WarEndInfoScreen;
import org.unitedlands.wars.classes.infoscreens.WarStartInfoScreen;
import org.unitedlands.wars.events.WarEndEvent;
import org.unitedlands.wars.events.WarPreRegisterEvent;
import org.unitedlands.wars.events.WarRegisteredEvent;
import org.unitedlands.wars.events.WarScoreEvent;
import org.unitedlands.wars.events.WarStartEvent;

import net.kyori.adventure.audience.Audience;

public class WarEventsListener implements Listener {

    @EventHandler
    public void OnWarPreRegister(WarPreRegisterEvent event) {

    }

    @EventHandler
    public void OnWarRegistered(WarRegisteredEvent event) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_6, 1.0f, 1.0f);
        }

        broadcastScreen(viewer -> new WarDeclaredInfoScreen(event.getWar(), viewer));
    }

    @EventHandler
    public void OnWarStart(WarStartEvent event) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_7, 1.0f, 1.0f);
        }

        broadcastScreen(viewer -> new WarStartInfoScreen(event.getWar(), viewer));
    }

    @EventHandler
    public void OnWarEnd(WarEndEvent event) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_2, 1.0f, 1.0f);
        }

        broadcastScreen(viewer -> new WarEndInfoScreen(event.getWar(), viewer));
    }

    private void broadcastScreen(Function<Audience, InfoScreen> screenFactory) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            screenFactory.apply(player).send(player);
        }

        var console = Bukkit.getConsoleSender();
        screenFactory.apply(console).send(console);
    }

    @EventHandler
    public void OnWarScore(WarScoreEvent event) {

        var silent = false;
        var message = "score-default";

        var notificationSettings = UnitedWarsConfig.get().notificationSettings().get(event.getType().toString());
        if (notificationSettings != null) {
            silent = notificationSettings.silent();
            message = notificationSettings.message();
        }

        // TODO: generate record

        event.getFaction().addScore(event.getFinalScore());

        if (!silent && event.getPlayer() != null) {
            United.messenger().send(event.getPlayer(), message, String.valueOf(event.getFinalScore()));
        }

    }
}
