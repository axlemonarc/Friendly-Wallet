package com.friendlywallet.listener;

import com.friendlywallet.FriendlyWallet;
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
 * Handles single-use banknote redemption (with atomic SQLite note-ID locking),
 * splitting into smaller unique-ID notes, and blocking note placement.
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
            redeemSingle(plugin, player, info, held);
            return;
        }

        if (player.isSneaking()
                && (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            if (!plugin.getConfig().getBoolean("notes.allow-splitting", true)) return;
            event.setCancelled(true);
            splitNote(player, info, held);
        }
    }

    public static boolean redeemSingle(FriendlyWallet plugin, Player player, NoteInfo info, ItemStack itemStack) {
        if (plugin.getNoteValidator().isExpired(info)) {
            player.getInventory().removeItem(itemStack);
            TextUtil.send(player, "That banknote has expired and was removed.", "#FF6B6B");
            return false;
        }

        CurrencyConfig currency = info.currency();
        if (!currency.isWorldAllowed(player.getWorld().getName())) {
            TextUtil.send(player, "You cannot redeem " + currency.name() + " notes in this world.", "#FF6B6B");
            return false;
        }
        if (!plugin.getEconomyBridge().isAvailable(currency)) {
            TextUtil.send(player, currency.name() + " backend is currently unavailable.", "#FF6B6B");
            return false;
        }

        int gross = info.value();
        long tax = currency.tax().applyOnDeposit() ? currency.tax().calculateTax(gross) : 0L;
        long net = Math.max(0L, gross - tax);

        // Atomic single-use claim in SQLite PK table
        boolean claimed = plugin.getDatabase().tryClaimNoteSync(
                info.noteId(), currency.id(), gross, (int) tax, (int) net,
                player.getUniqueId().toString(), "REDEEM");
        if (!claimed) {
            itemStack.setAmount(itemStack.getAmount() - 1);
            TextUtil.send(player, "Note " + info.noteId() + " has already been redeemed!", "#FF6B6B");
            return false;
        }

        double before = plugin.getEconomyBridge().getBalance(player, currency);
        String reason = tax > 0
                ? "Redeemed " + currency.format(gross) + " (-" + currency.format(tax) + " tax)"
                : "Redeemed " + currency.format(gross);

        plugin.getTagRegistry().tag(player.getUniqueId(), "FriendlyWallet", reason, Map.of(
                "note_id", info.noteId(),
                "gross", String.valueOf(gross),
                "tax_amount", String.valueOf(tax)
        ));
        boolean deposited;
        try {
            deposited = plugin.getEconomyBridge().deposit(player, currency, net);
        } finally {
            // For vanilla XP, log directly because ExcellentEconomy does not fire events for XP
            if (currency.backend() == com.friendlywallet.currency.CurrencyBackend.XP) {
                plugin.getTagRegistry().clearTag(player.getUniqueId());
            } else if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
                plugin.getTagRegistry().clearTag(player.getUniqueId());
            }
        }

        if (!deposited) {
            plugin.getDatabase().releaseNoteClaimSync(info.noteId());
            TextUtil.send(player, "Deposit failed — your note was NOT consumed.", "#FF6B6B");
            return false;
        }

        itemStack.setAmount(itemStack.getAmount() - 1);

        if (currency.backend() == com.friendlywallet.currency.CurrencyBackend.XP
                || !plugin.getEventBridge().isHookedExcellentEconomy()) {
            double after = currency.backend() == com.friendlywallet.currency.CurrencyBackend.XP
                    ? ExperienceUtil.getTotalExperience(player) : before + net;
            plugin.getDatabase().logTransactionAsync(
                    player.getUniqueId().toString(), player.getName(), currency.id(),
                    net, tax, before, after, "FriendlyWallet", reason, info.noteId(),
                    "gross=" + gross + "; tax=" + tax);
        }

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }

        if (tax > 0) {
            TextUtil.send(player, "Redeemed " + currency.format(gross)
                    + " (-" + currency.format(tax) + " tax) → +" + currency.format(net)
                    + " [" + info.noteId() + "]", "#55FF88");
        } else {
            TextUtil.send(player, "Redeemed +" + currency.format(net) + " [" + info.noteId() + "]", "#55FF88");
        }
        return true;
    }

    public static void redeemAllInInventory(FriendlyWallet plugin, Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;
            Optional<NoteInfo> info = plugin.getNoteValidator().validate(item);
            if (info.isEmpty()) continue;
            if (redeemSingle(plugin, player, info.get(), item)) count++;
        }
        if (count == 0) {
            TextUtil.send(player, "No valid banknotes found in your inventory.", "#FFD166");
        }
    }

    private void splitNote(Player player, NoteInfo info, ItemStack held) {
        Map<Integer, Integer> breakdown = DenominationCalculator.splitDown(info.value(), info.currency().denominations());
        if (breakdown.isEmpty()) {
            TextUtil.send(player, "This note cannot be split any further.", "#FFD166");
            return;
        }
        int maxNotes = plugin.getConfig().getInt("limits.max-notes-per-withdraw", 36);
        int totalNew = DenominationCalculator.totalNoteCount(breakdown);
        if (maxNotes > 0 && totalNew > maxNotes) {
            TextUtil.send(player, "Splitting would create " + totalNew + " notes (limit " + maxNotes + ").", "#FF6B6B");
            return;
        }

        boolean claimed = plugin.getDatabase().tryClaimNoteSync(
                info.noteId(), info.currency().id(), info.value(), 0, 0,
                player.getUniqueId().toString(), "SPLIT");
        if (!claimed) {
            held.setAmount(held.getAmount() - 1);
            TextUtil.send(player, "That note ID has already been used.", "#FF6B6B");
            return;
        }

        held.setAmount(held.getAmount() - 1);
        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            for (int i = 0; i < entry.getValue(); i++) {
                ItemStack sub = plugin.getNoteFactory().createNote(player, info.currency(), entry.getKey(), player.getName());
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(sub);
                overflow.values().forEach(s -> player.getWorld().dropItemNaturally(player.getLocation(), s));
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.0f);
        TextUtil.send(player, "Split " + info.currency().format(info.value()) + " into " + totalNew + " unique notes.", "#5CE1FF");
    }
}
