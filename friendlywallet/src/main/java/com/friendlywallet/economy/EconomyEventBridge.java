package com.friendlywallet.economy;

import com.friendlywallet.FriendlyWallet;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.plugin.EventExecutor;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

/**
 * Hooks ExcellentEconomy 2.8.0 balance events reflectively so:
 *  - Every Vault AND native ExcellentEconomy change is logged ONCE (no double-logging Vault).
 *  - Admin commands and offline player changes are captured when ExcellentEconomy fires the event.
 *  - GitHub Actions compiles cleanly even without ExcellentEconomy's private jar on the classpath.
 *
 * Also logs vanilla XP changes best-effort when enabled in config.yml.
 */
public final class EconomyEventBridge implements Listener {

    private static final String[] CANDIDATE_EVENTS = {
            "su.nightexpress.excellenteconomy.api.event.ChangeBalanceEvent",
            "su.nightexpress.excellenteconomy.api.event.CurrencyLoggerEvent",
            "su.nightexpress.coinsengine.api.event.ChangeBalanceEvent"
    };

    private final FriendlyWallet plugin;
    private boolean hookedExcellentEconomy = false;
    private String hookedEventName = "none";

    public EconomyEventBridge(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("unchecked")
    public void register() {
        for (String className : CANDIDATE_EVENTS) {
            try {
                Class<?> raw = Class.forName(className);
                if (!Event.class.isAssignableFrom(raw)) continue;
                Class<? extends Event> eventClass = (Class<? extends Event>) raw;
                EventExecutor executor = (listener, event) -> handleExcellentEvent(event);
                Bukkit.getPluginManager().registerEvent(
                        eventClass, this, EventPriority.MONITOR, executor, plugin, true);
                hookedExcellentEconomy = true;
                hookedEventName = className;
                plugin.getLogger().info("Hooked ExcellentEconomy balance event: " + className
                        + " (Vault calls are NOT double-logged).");
                break;
            } catch (ClassNotFoundException ignored) {
                // Try next candidate
            } catch (Throwable t) {
                plugin.getLogger().warning("Could not hook " + className + ": " + t.getMessage());
            }
        }

        if (!hookedExcellentEconomy) {
            plugin.getLogger().warning(
                    "Could not find an ExcellentEconomy balance event class on the classpath. "
                            + "FriendlyWallet will still log all note/API/command transactions, "
                            + "and you should verify ExcellentEconomy 2.8.0 is installed and enabled.");
        }

        if (plugin.getConfig().getBoolean("economy.track-vanilla-xp-events", true)) {
            Bukkit.getPluginManager().registerEvents(this, plugin);
        }
    }

    public boolean isHookedExcellentEconomy() {
        return hookedExcellentEconomy;
    }

    public String getHookedEventName() {
        return hookedEventName;
    }

    @org.bukkit.event.EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVanillaXpGain(PlayerExpChangeEvent event) {
        int delta = event.getAmount();
        if (delta == 0) return;
        Player player = event.getPlayer();
        TagRegistry.TagEntry tag = plugin.getTagRegistry().peek(player.getUniqueId());
        // Skip if FriendlyWallet itself already logged this XP change via note/command
        if (tag != null && "FriendlyWallet".equals(tag.source())) return;

        long before = com.friendlywallet.util.ExperienceUtil.getTotalExperience(player);
        long after = Math.max(0L, before + delta);
        plugin.getDatabase().logTransactionAsync(
                player.getUniqueId().toString(),
                player.getName(),
                "xp",
                delta,
                0.0,
                before,
                after,
                tag != null ? tag.source() : "Vanilla XP",
                tag != null ? tag.reason() : "XP Orb / Gain",
                "",
                ""
        );
    }

    private void handleExcellentEvent(Event event) {
        try {
            Object playerObj = invokeFirst(event, "getPlayer", "getUser", "getAccount", "getTarget");
            UUID uuid = extractUuid(playerObj, event);
            if (uuid == null) return;

            String name = extractName(playerObj, uuid);
            Object currencyObj = invokeFirst(event, "getCurrency");
            String currencyId = extractCurrencyId(currencyObj);

            Double oldAmount = invokeDouble(event, "getOldAmount", "getBefore", "getPreviousBalance", "getOldBalance");
            Double newAmount = invokeDouble(event, "getNewAmount", "getAfter", "getNewBalance", "getBalance");
            Double explicitDelta = invokeDouble(event, "getAmount", "getDelta", "getChange");

            double before = oldAmount != null ? oldAmount : 0.0;
            double after = newAmount != null ? newAmount : (explicitDelta != null ? before + explicitDelta : before);
            double delta = explicitDelta != null && oldAmount == null ? explicitDelta : (after - before);

            if (Math.abs(delta) < 0.00001) return;

            TagRegistry.TagEntry tag = plugin.getTagRegistry().consume(uuid);
            String source = tag != null ? tag.source() : "Unknown";
            String reason = tag != null ? tag.reason() : "Unknown";
            String noteId = "";
            double taxAmount = 0.0;
            String metaJson = "";

            if (tag != null && tag.meta() != null && !tag.meta().isEmpty()) {
                noteId = tag.meta().getOrDefault("note_id", "");
                String taxStr = tag.meta().get("tax_amount");
                if (taxStr != null) {
                    try { taxAmount = Double.parseDouble(taxStr); } catch (NumberFormatException ignored) {}
                }
                metaJson = mapToCompactString(tag.meta());
            }

            plugin.getDatabase().logTransactionAsync(
                    uuid.toString(), name, currencyId, delta, taxAmount,
                    before, after, source, reason, noteId, metaJson);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed reading ExcellentEconomy event " + event.getClass().getSimpleName()
                    + ": " + t.getMessage());
        }
    }

    private UUID extractUuid(Object holder, Event event) {
        if (holder instanceof Player p) return p.getUniqueId();
        if (holder instanceof OfflinePlayer op) return op.getUniqueId();
        if (holder instanceof UUID u) return u;
        if (holder != null) {
            Object id = invokeFirst(holder, "getId", "getUniqueId", "getUUID", "getPlayerId");
            if (id instanceof UUID u) return u;
            if (id instanceof String s) {
                try { return UUID.fromString(s); } catch (IllegalArgumentException ignored) {}
            }
        }
        Object direct = invokeFirst(event, "getPlayerId", "getUserId", "getUniqueId", "getUUID");
        if (direct instanceof UUID u) return u;
        if (direct instanceof String s) {
            try { return UUID.fromString(s); } catch (IllegalArgumentException ignored) {}
        }
        return null;
    }

    private String extractName(Object holder, UUID uuid) {
        if (holder instanceof Player p) return p.getName();
        if (holder instanceof OfflinePlayer op && op.getName() != null) return op.getName();
        if (holder != null) {
            Object n = invokeFirst(holder, "getName", "getPlayerName");
            if (n instanceof String s && !s.isBlank()) return s;
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
        return op.getName() != null ? op.getName() : uuid.toString().substring(0, 8);
    }

    private String extractCurrencyId(Object currencyObj) {
        if (currencyObj == null) {
            return plugin.getConfig().getString("economy.excellent-economy-main-currency", "coins");
        }
        if (currencyObj instanceof String s) return s;
        Object id = invokeFirst(currencyObj, "getId", "getInternalHandler", "getName");
        return id != null ? id.toString() : "coins";
    }

    private Object invokeFirst(Object target, String... methods) {
        if (target == null) return null;
        for (String name : methods) {
            try {
                Method m = target.getClass().getMethod(name);
                return m.invoke(target);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private Double invokeDouble(Object target, String... methods) {
        Object res = invokeFirst(target, methods);
        if (res instanceof Number n) return n.doubleValue();
        return null;
    }

    private String mapToCompactString(Map<String, String> meta) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : meta.entrySet()) {
            if (!sb.isEmpty()) sb.append("; ");
            sb.append(e.getKey()).append("=").append(e.getValue());
        }
        return sb.toString();
    }
}
