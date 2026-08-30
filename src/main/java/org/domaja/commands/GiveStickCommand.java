package org.domaja.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class GiveStickCommand implements CommandExecutor {

    private final NamespacedKey stickKey;

    public GiveStickCommand(NamespacedKey stickKey) {
        this.stickKey = stickKey;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Только в игре.");
            return true;
        }

        if (!player.hasPermission("roflpensil.use")) {
            player.sendMessage(Component.text("Нет прав.", NamedTextColor.RED));
            return true;
        }

        ItemStack stick = new ItemStack(Material.STICK);
        ItemMeta meta = stick.getItemMeta();
        meta.displayName(Component.text("Пенсил Судьбы", NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(
                Component.text("ПКМ по блоку —", NamedTextColor.GRAY),
                Component.text("и что-то прилетит...", NamedTextColor.GRAY)
        ));
        meta.getPersistentDataContainer().set(stickKey, PersistentDataType.BYTE, (byte) 1);
        stick.setItemMeta(meta);

        player.getInventory().addItem(stick);
        player.sendMessage(Component.text("Вы получили Пенсил Судьбы!", NamedTextColor.GREEN));
        return true;
    }
}