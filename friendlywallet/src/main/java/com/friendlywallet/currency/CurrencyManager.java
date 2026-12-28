package com.friendlywallet.currency;

import com.friendlywallet.FriendlyWallet;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CurrencyManager {

    private static final String FALLBACK_TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODRiMzI3MTBjZWE1NjA4NTRlM2ZhYzE5MmYyMGE2MzNmNzI5YWZhMDJkZTRiMDc1ZmVmYjY4MGIzMDE2NThlMCJ9fX0=";

    private final Map<String, CurrencyConfig> all = new LinkedHashMap<>();
    private final Map<String, CurrencyConfig> enabled = new LinkedHashMap<>();
    private String defaultId = "coins";

    public void load(FriendlyWallet plugin) {
        all.clear();
        enabled.clear();

        ConfigurationSection root = plugin.getConfig().getConfigurationSection("currencies");
        if (root == null) return;

        boolean foundDefault = false;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;

            CurrencyBackend backend;
            try {
                backend = CurrencyBackend.valueOf(s.getString("backend", "VAULT").toUpperCase());
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid backend for currency '" + id + "', defaulting to VAULT.");
                backend = CurrencyBackend.VAULT;
            }

            List<Integer> denoms = new ArrayList<>(s.getIntegerList("denominations"));
            if (denoms.isEmpty()) denoms = List.of(1, 5, 10, 20, 50, 100, 500, 1000);
            Collections.sort(denoms);

            ConfigurationSection taxSec = s.getConfigurationSection("tax");
            TaxConfig tax = taxSec != null
                    ? new TaxConfig(
                    taxSec.getDouble("percent", 0.0),
                    taxSec.getBoolean("apply-on-withdraw", false),
                    taxSec.getBoolean("apply-on-deposit", false))
                    : TaxConfig.NONE;

            NoteTier defaultTier = readTier(
                    s.getConfigurationSection("default-tier"),
                    "Standard", "", "#5CE1FF", "#1E90FF", "#A5F3FF", "#1E90FF", "#7DF9FF",
                    "━━━━━━━━━━━━━━━━━━━━", "", 999);
            Map<Integer, NoteTier> tiers = new LinkedHashMap<>();
            ConfigurationSection tiersSec = s.getConfigurationSection("tiers");
            if (tiersSec != null) {
                for (String key : tiersSec.getKeys(false)) {
                    try {
                        int val = Integer.parseInt(key);
                        tiers.put(val, readTier(
                                tiersSec.getConfigurationSection(key),
                                defaultTier.label(),
                                "",
                                defaultTier.titleColor(),
                                defaultTier.titleGradientEnd(),
                                defaultTier.nameColor(),
                                defaultTier.accentColor(),
                                defaultTier.borderColor(),
                                defaultTier.divider(),
                                defaultTier.flavor(),
                                val));
                    } catch (NumberFormatException ignored) {
                        plugin.getLogger().warning("Invalid tier key '" + key + "' under currency '" + id + "'.");
                    }
                }
            }

            boolean isEnabled = s.getBoolean("enabled", true);
            boolean isDefault = s.getBoolean("default", false);

            CurrencyConfig cfg = new CurrencyConfig(
                    id.toLowerCase(),
                    isEnabled,
                    isDefault,
                    s.getString("symbol", "$"),
                    s.getString("name", id),
                    s.getString("name-plural", s.getString("name", id)),
                    s.getString("format", "%symbol%%amount%"),
                    backend,
                    s.getString("excellent-economy-id", id),
                    List.copyOf(denoms),
                    s.getInt("model-data-base", 100000),
                    s.getInt("expiry-days", 0),
                    s.getLong("daily-limit", 0L),
                    List.copyOf(s.getStringList("allowed-worlds")),
                    tax,
                    Collections.unmodifiableMap(tiers),
                    defaultTier
            );

            all.put(cfg.id(), cfg);
            if (isEnabled) {
                enabled.put(cfg.id(), cfg);
                if (isDefault) {
                    defaultId = cfg.id();
                    foundDefault = true;
                }
            }
        }

        if (!foundDefault && !enabled.isEmpty()) {
            defaultId = enabled.keySet().iterator().next();
        }
    }

    private NoteTier readTier(ConfigurationSection sec, String label, String displayName,
                              String title, String gradientEnd, String nameColor,
                              String accent, String border, String divider, String flavor, int offset) {
        if (sec == null) {
            return new NoteTier(label, displayName, title, gradientEnd, nameColor,
                    accent, border, divider, flavor, offset, FALLBACK_TEXTURE);
        }
        String resolvedTitle = sec.getString("title-color", title);
        String resolvedBorder = sec.getString("border-color", border);
        return new NoteTier(
                sec.getString("label", label),
                sec.getString("display-name", displayName),
                resolvedTitle,
                sec.getString("title-gradient-end", resolvedTitle),
                sec.getString("name-color", resolvedBorder),
                sec.getString("accent-color", accent),
                resolvedBorder,
                sec.getString("divider", divider),
                sec.getString("flavor", flavor),
                sec.getInt("model-data-offset", offset),
                sec.getString("skull-texture", FALLBACK_TEXTURE)
        );
    }

    public Optional<CurrencyConfig> get(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(all.get(id.toLowerCase()));
    }

    public CurrencyConfig getDefault() {
        return enabled.getOrDefault(defaultId, enabled.values().stream().findFirst().orElse(null));
    }

    public Map<String, CurrencyConfig> getAllEnabled() {
        return Collections.unmodifiableMap(enabled);
    }
}
