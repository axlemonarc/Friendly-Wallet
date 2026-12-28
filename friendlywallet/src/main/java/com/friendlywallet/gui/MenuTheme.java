package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

/**
 * Shared visual grammar for all 6x9 FriendlyWallet chest menus:
 * - Black stained glass background
 * - Alternating cyan & light-blue glass border matching #5CE1FF -> #1E90FF
 * - Fixed nav slots: 45 Back, 48 Prev, 49 Close, 50 Next
 */
public final class MenuTheme {

    public static final int SLOT_BACK = 45;
    public static final int SLOT_PREV = 48;
    public static final int SLOT_CLOSE = 49;
    public static final int SLOT_NEXT = 50;

    public static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public static NamespacedKey actionKey(FriendlyWallet plugin) {
        return new NamespacedKey(plugin, "fw_menu_action");
    }

    private MenuTheme() {
    }

    public static void decorate(Inventory inv, Player viewer, boolean showBack, boolean showPrev, boolean showNext) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        ItemStack fill = glass(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack borderCyan = glass(Material.CYAN_STAINED_GLASS_PANE);
        ItemStack borderBlue = glass(Material.LIGHT_BLUE_STAINED_GLASS_PANE);

        for (int i = 0; i < 54; i++) {
            int row = i / 9;
            int col = i % 9;
            boolean border = (row == 0 || row == 5 || col == 0 || col == 8);
            if (border) {
                inv.setItem(i, ((row + col) % 2 == 0) ? borderCyan : borderBlue);
            } else {
                inv.setItem(i, fill);
            }
        }

        if (showBack) {
            inv.setItem(SLOT_BACK, button(plugin, Material.ARROW,
                    TextUtil.label(viewer, "← back", "#7DF9FF", true),
                    List.of(TextUtil.label(viewer, "return to previous menu", "#B0BEC5", false)),
                    "BACK"));
        }
        if (showPrev) {
            inv.setItem(SLOT_PREV, button(plugin, Material.SPECTRAL_ARROW,
                    TextUtil.label(viewer, "◀ previous", "#5CE1FF", true),
                    List.of(TextUtil.label(viewer, "go to previous page", "#B0BEC5", false)),
                    "PAGE_PREV"));
        }
        inv.setItem(SLOT_CLOSE, button(plugin, Material.BARRIER,
                TextUtil.label(viewer, "✖ close", "#FF6B6B", true),
                List.of(TextUtil.label(viewer, "close menu", "#B0BEC5", false)),
                "CLOSE"));
        if (showNext) {
            inv.setItem(SLOT_NEXT, button(plugin, Material.SPECTRAL_ARROW,
                    TextUtil.label(viewer, "next ▶", "#5CE1FF", true),
                    List.of(TextUtil.label(viewer, "go to next page", "#B0BEC5", false)),
                    "PAGE_NEXT"));
        }
    }

    public static ItemStack glass(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack button(FriendlyWallet plugin, Material material, Component name,
                                   List<Component> lore, String action) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            if (lore != null) meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            if (action != null && !action.isBlank()) {
                meta.getPersistentDataContainer().set(actionKey(plugin), PersistentDataType.STRING, action);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack playerHead(FriendlyWallet plugin, UUID uuid, String displayName,
                                       Component name, List<Component> lore, String action) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            OfflinePlayer op = uuid != null ? Bukkit.getOfflinePlayer(uuid) : null;
            if (op != null) {
                meta.setOwningPlayer(op);
            }
            meta.displayName(name);
            if (lore != null) meta.lore(lore);
            if (action != null && !action.isBlank()) {
                meta.getPersistentDataContainer().set(actionKey(plugin), PersistentDataType.STRING, action);
            }
            head.setItemMeta(meta);
        }
        return head;
    }

    public static Component menuTitle(Player viewer, String pageTitle) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        String start = plugin.getConfig().getString("branding.title-gradient-start", "#5CE1FF");
        String end = plugin.getConfig().getString("branding.title-gradient-end", "#1E90FF");
        return Component.empty()
                .append(TextUtil.gradient(viewer, "FRIENDLY WALLET", start, end, true))
                .append(TextUtil.text(" · ", "#5CE1FF"))
                .append(TextUtil.label(viewer, pageTitle, "#FFFFFF", false));
    }
}
