package com.friendlywallet.command;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.gui.DailyMenu;
import com.friendlywallet.gui.DirectoryMenu;
import com.friendlywallet.gui.HistoryMenu;
import com.friendlywallet.gui.HomeMenu;
import com.friendlywallet.gui.ProfileMenu;
import com.friendlywallet.gui.SellMenu;
import com.friendlywallet.gui.StaffMenu;
import com.friendlywallet.gui.WithdrawMenu;
import com.friendlywallet.util.AmountUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * /friendlywallet (alias /fw). Intentionally has NO /pay command.
 */
public final class FriendlyWalletCommand implements CommandExecutor, TabCompleter {

    private final FriendlyWallet plugin;

    public FriendlyWalletCommand(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Usage: /fw <reload|give>");
                return true;
            }
            HomeMenu.open(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "withdraw" -> {
                if (sender instanceof Player p) WithdrawMenu.openCurrencySelect(p);
            }
            case "sell" -> {
                if (!(sender instanceof Player p)) return true;
                if (!p.hasPermission("friendlywallet.sell")) {
                    TextUtil.send(p, "No permission.", "#FF6B6B");
                    return true;
                }
                if (args.length >= 2 && args[1].equalsIgnoreCase("hand")) {
                    plugin.getSellManager().sellHand(p);
                } else if (args.length >= 2 && args[1].equalsIgnoreCase("all")) {
                    plugin.getSellManager().sellAll(p);
                } else {
                    SellMenu.open(p, "ores");
                }
            }
            case "daily" -> {
                if (!(sender instanceof Player p)) return true;
                if (!p.hasPermission("friendlywallet.daily")) {
                    TextUtil.send(p, "No permission.", "#FF6B6B");
                    return true;
                }
                DailyMenu.open(p);
            }
            case "history" -> {
                if (sender instanceof Player p) HistoryMenu.open(p, "all", null, null, 0);
            }
            case "directory", "dir" -> {
                if (sender instanceof Player p) DirectoryMenu.open(p, null, 0);
            }
            case "profile" -> {
                if (!(sender instanceof Player p)) return true;
                if (args.length < 2) {
                    ProfileMenu.openBalances(p, p.getUniqueId().toString());
                    return true;
                }
                plugin.getDatabase().findProfileByNameAsync(args[1]).thenAccept(rec ->
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!p.isOnline()) return;
                            if (rec == null) {
                                TextUtil.send(p, "Player '" + args[1] + "' has never joined.", "#FF6B6B");
                            } else {
                                ProfileMenu.openBalances(p, rec.uuid());
                            }
                        }));
            }
            case "refer" -> handleRefer(sender, args);
            case "staff" -> {
                if (sender instanceof Player p) StaffMenu.open(p, null, null, null, 0);
            }
            case "give" -> handleGive(sender, args);
            case "reload" -> handleReload(sender);
            default -> {
                if (sender instanceof Player p) HomeMenu.open(p);
            }
        }
        return true;
    }

    private void handleRefer(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) return;
        if (!plugin.getConfig().getBoolean("referrals.enabled", true)) {
            TextUtil.send(p, "Referrals are currently disabled.", "#FFD166");
            return;
        }
        if (args.length < 2) {
            TextUtil.send(p, "Usage: /fw refer <player>", "#FFD166");
            return;
        }
        plugin.getDatabase().findProfileByNameAsync(args[1]).thenAccept(referrer -> {
            if (referrer == null) {
                Bukkit.getScheduler().runTask(plugin, () ->
                        TextUtil.send(p, "Player '" + args[1] + "' not found.", "#FF6B6B"));
                return;
            }
            UUID referrerId = UUID.fromString(referrer.uuid());
            plugin.getDatabase().tryRegisterReferralAsync(p.getUniqueId(), referrerId).thenAccept(ok ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!p.isOnline()) return;
                        if (!ok) {
                            TextUtil.send(p, "You have already recorded a referral (or cannot refer yourself).", "#FF6B6B");
                            return;
                        }
                        TextUtil.send(p, "Referral recorded for " + referrer.name() + "!", "#55FF88");
                        double refereeReward = plugin.getConfig().getDouble("referrals.referee-reward", 0.0);
                        CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
                        if (refereeReward > 0 && coins != null) {
                            plugin.getTagRegistry().tag(p.getUniqueId(), "FriendlyWallet", "Referral reward", Map.of());
                            try {
                                plugin.getEconomyBridge().deposit(p, coins, refereeReward);
                            } finally {
                                if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
                                    plugin.getTagRegistry().clearTag(p.getUniqueId());
                                }
                            }
                        }
                    }));
        });
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("friendlywallet.admin.give")) {
            if (sender instanceof Player p) TextUtil.send(p, "No permission.", "#FF6B6B");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /fw give <player> <amount> [currency]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("Player must be online to receive a banknote.");
            return;
        }
        OptionalLong parsed = AmountUtil.parsePositiveWhole(args[2], true);
        if (parsed.isEmpty()) {
            sender.sendMessage("Invalid amount.");
            return;
        }
        CurrencyConfig currency = args.length >= 4
                ? plugin.getCurrencyManager().get(args[3]).orElse(null)
                : plugin.getCurrencyManager().getDefault();
        if (currency == null) {
            sender.sendMessage("Unknown currency.");
            return;
        }
        ItemStack note = plugin.getNoteFactory().createNote(target, currency, (int) parsed.getAsLong(), 1);
        Map<Integer, ItemStack> overflow = target.getInventory().addItem(note);
        overflow.values().forEach(s -> target.getWorld().dropItemNaturally(target.getLocation(), s));
        sender.sendMessage("Gave " + target.getName() + " a " + currency.format(parsed.getAsLong()) + " banknote.");
        TextUtil.send(target, "You received a " + currency.format(parsed.getAsLong()) + " banknote from staff.", "#55FF88");
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("friendlywallet.admin.reload")) {
            if (sender instanceof Player p) TextUtil.send(p, "No permission.", "#FF6B6B");
            return;
        }
        plugin.reloadConfig();
        plugin.getCurrencyManager().load(plugin);
        plugin.getNoteValidator().loadSecret();
        plugin.getSellManager().load();
        plugin.getDailyRewardManager().load();
        if (sender instanceof Player p) TextUtil.send(p, "Configuration reloaded.", "#55FF88");
        else sender.sendMessage("FriendlyWallet configuration reloaded.");
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            for (String s : Arrays.asList("withdraw", "sell", "daily", "history", "directory", "profile", "refer", "staff", "give", "reload")) {
                if (s.startsWith(partial)) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("sell")) {
            String partial = args[1].toLowerCase();
            for (String s : Arrays.asList("hand", "all")) {
                if (s.startsWith(partial)) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("profile") || args[0].equalsIgnoreCase("refer") || args[0].equalsIgnoreCase("give"))) {
            String partial = args[1].toLowerCase();
            Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(partial)).forEach(out::add);
        }
        return out;
    }
}
