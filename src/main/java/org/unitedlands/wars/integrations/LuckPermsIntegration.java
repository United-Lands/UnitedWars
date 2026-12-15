package org.unitedlands.wars.integrations;

import org.bukkit.entity.Player;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.Node;

public class LuckPermsIntegration {

    private LuckPerms luckPerms;

    public LuckPermsIntegration() {
        luckPerms = LuckPermsProvider.get();
    }

    public void addTransientPermission(Player player, String permission) {
        var user = luckPerms.getUserManager().getUser(player.getUniqueId());
        if (user != null)
            user.transientData().add(Node.builder(permission).build());
    }

    public void removeTransientPermission(Player player, String permission) {
        var user = luckPerms.getUserManager().getUser(player.getUniqueId());
        if (user != null)
            user.transientData().remove(Node.builder(permission).build());
    }

}
