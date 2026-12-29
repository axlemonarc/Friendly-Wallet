package com.friendlywallet.sell;

import org.bukkit.Material;

import java.util.List;

/**
 * Config-backed sellable item and category definitions for FriendlyWallet's built-in Sell Shop.
 */
public final class SellManager {

    public record SellEntry(Material material, double unitPrice, String categoryId, boolean countsAsOre) {
        public String prettyName() {
            String[] words = material.name().toLowerCase().split("_");
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < words.length; i++) {
                if (words[i].isEmpty()) continue;
                if (i > 0) out.append(' ');
                out.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
            }
            return out.toString();
        }
    }

    public record SellCategory(String id, String displayName, Material icon, String color,
                               boolean countsAsOre, List<SellEntry> entries) {
    }

    private final com.friendlywallet.FriendlyWallet plugin;
    private final java.util.Map<String, SellCategory> categories = new java.util.LinkedHashMap<>();
    private final java.util.Map<Material, SellEntry> byMaterial = new java.util.EnumMap<>(Material.class);

    public SellManager(com.friendlywallet.FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    public void load() {
        categories.clear();
        byMaterial.clear();

        java.io.File file = new java.io.File(plugin.getDataFolder(), "sell.yml");
        if (!file.exists()) {
            plugin.saveResource("sell.yml", false);
        }
        org.bukkit.configuration.file.YamlConfiguration cfg =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);

        org.bukkit.configuration.ConfigurationSection root = cfg.getConfigurationSection("categories");
        if (root == null) return;

        for (String catId : root.getKeys(false)) {
            org.bukkit.configuration.ConfigurationSection s = root.getConfigurationSection(catId);
            if (s == null) continue;
            String displayName = s.getString("display-name", catId);
            String iconName = s.getString("icon", "DIAMOND");
            Material icon = Material.matchMaterial(iconName);
            if (icon == null) icon = Material.DIAMOND;
            String color = s.getString("color", "#5CE1FF");
            boolean countsAsOre = s.getBoolean("counts-as-ore", false);

            List<SellEntry> entries = new java.util.ArrayList<>();
            org.bukkit.configuration.ConfigurationSection itemsSec = s.getConfigurationSection("items");
            if (itemsSec != null) {
                for (String matName : itemsSec.getKeys(false)) {
                    Material mat = Material.matchMaterial(matName);
                    double price = itemsSec.getDouble(matName, 0.0);
                    if (mat == null || mat.isAir() || price <= 0.0) {
                        plugin.getLogger().warning("Skipping invalid sell.yml entry: " + matName);
                        continue;
                    }
                    SellEntry entry = new SellEntry(mat, price, catId, countsAsOre);
                    entries.add(entry);
                    byMaterial.put(mat, entry);
                }
            }
            categories.put(catId, new SellCategory(catId, displayName, icon, color, countsAsOre,
                    java.util.Collections.unmodifiableList(entries)));
        }
    }

    public java.util.List<SellCategory> getCategories() {
        return new java.util.ArrayList<>(categories.values());
    }

    public SellCategory getCategory(String id) {
        if (id != null && categories.containsKey(id)) return categories.get(id);
        return categories.values().stream().findFirst().orElse(null);
    }

    public SellCategory nextCategory(String currentId) {
        java.util.List<SellCategory> list = getCategories();
        if (list.isEmpty()) return null;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equalsIgnoreCase(currentId)) {
                return list.get((i + 1) % list.size());
            }
        }
        return list.get(0);
    }

    public SellEntry getEntry(Material mat) {
        return mat == null ? null : byMaterial.get(mat);
    }

    public boolean isSellablePlainItem(org.bukkit.inventory.ItemStack item) {
        if (item == null || item.getType().isAir() || item.getAmount() <= 0) return false;
        if (plugin.getNoteValidator().isAnyNoteMarker(item)) return false;
        // Skip renamed/custom-lore items so players never accidentally sell tools or keys
        if (item.hasItemMeta()) {
            org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
            if (meta != null && (meta.hasDisplayName() || meta.hasLore() || !meta.getEnchants().isEmpty())) {
                return false;
            }
        }
        return byMaterial.containsKey(item.getType());
    }

    public int countMaterial(org.bukkit.entity.Player player, Material mat) {
        int total = 0;
        for (org.bukkit.inventory.ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == mat && isSellablePlainItem(item)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    /**
     * Removes matching plain items first, credits Aurels via ExcellentEconomy/Vault,
     * refunds immediately on failure, and updates SQLite ledger + sales stats.
     */
    public boolean sellMaterial(org.bukkit.entity.Player player, Material mat) {
        SellEntry entry = getEntry(mat);
        if (entry == null) {
            com.friendlywallet.util.TextUtil.send(player, "That item cannot be sold here.", "#FFD166");
            return false;
        }
        return sellFiltered(player, mat, "Sold " + entry.prettyName());
    }

    public boolean sellHand(org.bukkit.entity.Player player) {
        org.bukkit.inventory.ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir() || !isSellablePlainItem(hand)) {
            com.friendlywallet.util.TextUtil.send(player, "Hold a plain sellable ore or drop in your main hand.", "#FFD166");
            return false;
        }
        SellEntry entry = getEntry(hand.getType());
        if (entry == null) return false;

        int qty = hand.getAmount();
        double payout = round2(entry.unitPrice() * qty);
        org.bukkit.inventory.ItemStack removed = hand.clone();
        player.getInventory().setItemInMainHand(null);

        return finalizeSale(player, java.util.List.of(removed), payout,
                entry.countsAsOre() ? qty : 0, qty,
                "Sold " + qty + "× " + hand.getType().name());
    }

    public boolean sellAll(org.bukkit.entity.Player player) {
        return sellFiltered(player, null, null);
    }

    private boolean sellFiltered(org.bukkit.entity.Player player, Material onlyMaterial, String ignoredLabel) {
        com.friendlywallet.currency.CurrencyConfig coins = plugin.getCurrencyManager().getDefault();
        if (coins == null || !plugin.getEconomyBridge().isAvailable(coins)) {
            com.friendlywallet.util.TextUtil.send(player, "Economy backend is currently unavailable.", "#FF6B6B");
            return false;
        }

        org.bukkit.inventory.PlayerInventory inv = player.getInventory();
        org.bukkit.inventory.ItemStack[] storage = inv.getStorageContents();
        java.util.List<org.bukkit.inventory.ItemStack> removed = new java.util.ArrayList<>();
        java.util.Map<Material, Integer> counts = new java.util.LinkedHashMap<>();
        double totalPayout = 0.0;
        int oreCount = 0;
        int totalItems = 0;

        for (int i = 0; i < storage.length; i++) {
            org.bukkit.inventory.ItemStack stack = storage[i];
            if (stack == null || !isSellablePlainItem(stack)) continue;
            if (onlyMaterial != null && stack.getType() != onlyMaterial) continue;
            SellEntry entry = getEntry(stack.getType());
            if (entry == null) continue;

            int qty = stack.getAmount();
            removed.add(stack.clone());
            storage[i] = null;
            counts.merge(stack.getType(), qty, Integer::sum);
            totalPayout += entry.unitPrice() * qty;
            if (entry.countsAsOre()) oreCount += qty;
            totalItems += qty;
        }

        if (totalItems == 0 || totalPayout <= 0.0) {
            com.friendlywallet.util.TextUtil.send(player,
                    onlyMaterial != null ? "You don't have any plain " + onlyMaterial.name() + " to sell."
                            : "No sellable ores or drops found in your inventory.",
                    "#FFD166");
            return false;
        }

        inv.setStorageContents(storage);
        totalPayout = round2(totalPayout);

        String reason;
        if (counts.size() == 1) {
            java.util.Map.Entry<Material, Integer> first = counts.entrySet().iterator().next();
            reason = "Sold " + first.getValue() + "× " + first.getKey().name();
        } else {
            reason = "Sold " + totalItems + " items (" + counts.size() + " types)";
        }

        return finalizeSale(player, removed, totalPayout, oreCount, totalItems, reason);
    }

    private boolean finalizeSale(org.bukkit.entity.Player player,
                                 java.util.List<org.bukkit.inventory.ItemStack> removed,
                                 double payout, int oreCount, int totalItems, String reason) {
        com.friendlywallet.currency.CurrencyConfig coins = plugin.getCurrencyManager().getDefault();
        if (coins == null || !plugin.getEconomyBridge().isAvailable(coins)) {
            refundItems(player, removed);
            com.friendlywallet.util.TextUtil.send(player, "Economy unavailable — items returned.", "#FF6B6B");
            return false;
        }

        double before = plugin.getEconomyBridge().getBalance(player, coins);
        plugin.getTagRegistry().tag(player.getUniqueId(), "FriendlyWallet", reason,
                java.util.Map.of("sale_items", String.valueOf(totalItems), "ores_sold", String.valueOf(oreCount)));
        boolean ok;
        try {
            ok = plugin.getEconomyBridge().deposit(player, coins, payout);
        } finally {
            if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
                plugin.getTagRegistry().clearTag(player.getUniqueId());
            }
        }

        if (!ok) {
            refundItems(player, removed);
            com.friendlywallet.util.TextUtil.send(player, "Sale failed — your items were returned.", "#FF6B6B");
            return false;
        }

        if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
            plugin.getDatabase().logTransactionAsync(
                    player.getUniqueId().toString(), player.getName(), coins.id(),
                    payout, 0.0, before, before + payout, "FriendlyWallet", reason, "",
                    "sale_items=" + totalItems + "; ores=" + oreCount);
        }

        if (oreCount > 0) {
            plugin.getDatabase().recordSaleAsync(player.getUniqueId(), "ORE_SALE", oreCount, payout);
        } else {
            plugin.getDatabase().recordSaleAsync(player.getUniqueId(), "DROP_SALE", 0, payout);
        }

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
        }
        com.friendlywallet.util.TextUtil.send(player,
                reason + " → +" + coins.formatDouble(payout), "#55FF88");
        return true;
    }

    private void refundItems(org.bukkit.entity.Player player, java.util.List<org.bukkit.inventory.ItemStack> items) {
        for (org.bukkit.inventory.ItemStack stack : items) {
            java.util.Map<Integer, org.bukkit.inventory.ItemStack> overflow = player.getInventory().addItem(stack);
            overflow.values().forEach(s -> player.getWorld().dropItemNaturally(player.getLocation(), s));
        }
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
