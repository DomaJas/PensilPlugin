package org.domaja;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;
import org.domaja.commands.GiveStickCommand;
import org.domaja.listeners.StickListener;

public final class roflPensil extends JavaPlugin {

    private NamespacedKey stickKey;

    @Override
    public void onEnable() {
        stickKey = new NamespacedKey(this, "rofl_pensil");

        getCommand("rofl").setExecutor(new GiveStickCommand(stickKey));
        getServer().getPluginManager().registerEvents(new StickListener(this, stickKey), this);
    }

    @Override
    public void onDisable() {
    }
}