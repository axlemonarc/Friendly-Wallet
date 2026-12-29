package com.friendlywallet.listener;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyBackend;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.currency.DenominationCalculator;
import com.friendlywallet.currency.NoteInfo;
import com.friendlywallet.util.ExperienceUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Handles stackable banknote redemption (Right-Click = 1, Shift+Right-Click = full stack),
 * splitting 1 note down into smaller bills (Sneak+Left-Click), and blocking note placement.
 */
public final class NoteListener implements Listener {

    private final FriendlyWallet plugin;

    public NoteListener(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.getNoteValidator().isAnyNoteMarker(event.getItemInHand())) {
            event.setCancelled(true);
            TextUtil.send(event.getPlayer(), "Banknotes cannot be placed down. Right-click to redeem.", "#FF6B6B");
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) return;

        Optional<NoteInfo> infoOpt = plugin.getNoteValidator().validate(held);
        if (infoOpt.isEmpty()) {
            if (plugin.getNoteValidator().isAnyNoteMarker(held)
                    && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
                TextUtil.send(player, "This note failed verification and was rejected.", "#FF6B6B");
                event.setCancelled(true);
            }
            return;
        }

        NoteInfo info = infoOpt.get();
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (!plugin.getConfig().getBoolean("notes.right-click-deposit", true)) return;
            event.setCancelled(true);
            int qty = player.isSneaking() ? held.getAmount() : 1;
            redeemStack(plugin, player, info, held, qty);
            return;
        }

        if (player.isSneaking()
                && (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            if (!plugin.getConfig().getBoolean("notes.allow-splitting", true)) return;
            event.setCancelled(true);
            splitOneNote(player, info, held);
        }
    }

    public static boolean redeemStack(FriendlyWallet plugin, Player player, NoteInfo info,
                                      ItemStack itemStack, int requestedCount) {
        if (plugin.getNoteValidator().isExpired(info)) {
            player.getInventory().removeItem(itemStack);
            TextUtil.send(player, "That banknote has expired and was removed.", "#FF6B6B");
            return false;
        }

        int count = Math.max(1, Math.min(itemStack.getAmount(), requestedCount));
        CurrencyConfig currency = info.currency();
        if (!currency.isWorldAllowed(player.getWorld().getName())) {
            TextUtil.send(player, "You cannot redeem " + currency.name() + " notes in this world.", "#FF6B6B");
            return false;
        }
        if (!plugin.getEconomyBridge().isAvailable(currency)) {
            TextUtil.send(player, currency.name() + " backend is currently unavailable.", "#FF6B6B");
            return false;
        }

        long gross = (long) info.value() * count;
        long tax = currency.tax().applyOnDeposit() ? currency.tax().calculateTax(info.value()) * count : 0L;
        long net = Math.max(0L, gross - tax);

        double before = plugin.getEconomyBridge().getBalance(player, currency);
        String prefix = count > 1 ? count + "×" : "";
        String reason = tax > 0
                ? "Redeemed " + prefix + currency.format(info.value()) + " (-" + currency.format(tax) + " tax)"
                : "Redeemed " + prefix + currency.format(info.value());

        // Remove items first so simultaneous clicks/packets cannot double-redeem
        itemStack.setAmount(itemStack.getAmount() - count);

        plugin.getTagRegistry().tag(player.getUniqueId(), "FriendlyWallet", reason, Map.of(
                "internal_transfer", "true",
                "gross", String.valueOf(gross),
                "tax_amount", String.valueOf(tax),
                "note_count", String.valueOf(count)
        ));
        boolean deposited;
        try {
            deposited = plugin.getEconomyBridge().deposit(player, currency, net);
        } finally {
            if (currency.backend() == CurrencyBackend.XP || !plugin.getEventBridge().isHookedExcellentEconomy()) {
                plugin.getTagRegistry().clearTag(player.getUniqueId());
            }
        }

        if (!deposited) {
            ItemStack refund = plugin.getNoteFactory().createNote(player, currency, info.value(), count);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(refund);
            overflow.values().forEach(s -> player.getWorld().dropItemNaturally(player.getLocation(), s));
            TextUtil.send(player, "Deposit failed — your notes were returned.", "#FF6B6B");
            return false;
        }

        if (currency.backend() == CurrencyBackend.XP || !plugin.getEventBridge().isHookedExcellentEconomy()) {
            double after = currency.backend() == CurrencyBackend.XP
                    ? ExperienceUtil.getTotalExperience(player) : before + net;
            plugin.getDatabase().logTransactionAsync(
                    player.getUniqueId().toString(), player.getName(), currency.id(),
                    net, tax, before, after, "FriendlyWallet", reason, "",
                    "internal_transfer=true; gross=" + gross + "; tax=" + tax + "; count=" + count);
        }

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }

        if (tax > 0) {
            TextUtil.send(player, "Redeemed " + prefix + currency.format(info.value())
                    + " (-" + currency.format(tax) + " tax) → +" + currency.format(net), "#55FF88");
        } else {
            TextUtil.send(player, "Redeemed +" + currency.format(net)
                    + (count > 1 ? " (" + count + " notes)" : ""), "#55FF88");
        }
        return true;
    }

    public static void redeemAllInInventory(FriendlyWallet plugin, Player player) {
        int stacks = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;
            Optional<NoteInfo> info = plugin.getNoteValidator().validate(item);
            if (info.isEmpty()) continue;
            if (redeemStack(plugin, player, info.get(), item, item.getAmount())) stacks++;
        }
        if (stacks == 0) {
            TextUtil.send(player, "No valid banknotes found in your inventory.", "#FFD166");
        }
    }

    private void splitOneNote(Player player, NoteInfo info, ItemStack held) {
        Map<Integer, Integer> breakdown = DenominationCalculator.splitDown(info.value(), info.currency().denominations());
        if (breakdown.isEmpty()) {
            TextUtil.send(player, "This note cannot be split any further.", "#FFD166");
            return;
        }
        int totalNew = DenominationCalculator.totalNoteCount(breakdown);
        held.setAmount(held.getAmount() - 1);

        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int remaining = entry.getValue();
            while (remaining > 0) {
                int stackSize = Math.min(64, remaining);
                ItemStack sub = plugin.getNoteFactory().createNote(player, info.currency(), entry.getKey(), stackSize);
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(sub);
                overflow.values().forEach(s -> player.getWorld().dropItemNaturally(player.getLocation(), s));
                remaining -= stackSize;
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.0f);
        TextUtil.send(player, "Split " + info.currency().format(info.value()) + " into " + totalNew + " smaller notes.", "#5CE1FF");
    }
}
