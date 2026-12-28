package com.friendlywallet.dialog;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.util.SmallCaps;
import com.friendlywallet.util.TextUtil;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Unified Paper 1.21.11 Dialog API helper matching Friendly: New Era styling.
 * Works natively on Java and translates via Geyser/Floodgate to Bedrock forms.
 * Optionally falls back to chat input for Bedrock players if configured.
 */
public final class DialogManager implements Listener {

    private final FriendlyWallet plugin;
    private final Map<UUID, Consumer<String>> chatFallbacks = new ConcurrentHashMap<>();

    public DialogManager(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    public void promptText(Player player, String title, String description,
                           String fieldLabel, String initialValue, int maxLength,
                           Consumer<String> onSubmit) {
        boolean chatFallback = plugin.getConfig().getBoolean("display.chat-fallback-for-bedrock", false)
                && SmallCaps.isBedrockPlayer(player.getUniqueId());
        if (chatFallback) {
            player.closeInventory();
            chatFallbacks.put(player.getUniqueId(), onSubmit);
            TextUtil.send(player, title + " — type your value in chat (or 'cancel'):",
                    plugin.getConfig().getString("branding.accent-primary", "#7DF9FF"));
            return;
        }

        String startHex = plugin.getConfig().getString("branding.title-gradient-start", "#5CE1FF");
        String endHex = plugin.getConfig().getString("branding.title-gradient-end", "#1E90FF");
        String mutedHex = plugin.getConfig().getString("branding.muted-text", "#B0BEC5");
        String positiveHex = plugin.getConfig().getString("branding.positive", "#55FF88");
        String negativeHex = plugin.getConfig().getString("branding.negative", "#FF6B6B");

        Component header = TextUtil.gradient(player, title, startHex, endHex, true);
        Component body = TextUtil.text(description, mutedHex);
        Component inputLabel = TextUtil.label(player, fieldLabel, "#A5F3FF", false);

        ActionButton confirmBtn = ActionButton.builder(TextUtil.label(player, "confirm", positiveHex, true))
                .action(DialogAction.customClick((view, audience) -> {
                    String raw = view.getText("fw_input");
                    if (audience instanceof Player clicker) {
                        Bukkit.getScheduler().runTask(plugin, () -> onSubmit.accept(raw == null ? "" : raw.trim()));
                    }
                }, ClickCallback.Options.builder().uses(1).build()))
                .build();

        ActionButton cancelBtn = ActionButton.builder(TextUtil.label(player, "cancel", negativeHex, false))
                .build();

        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(header)
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(body)))
                        .inputs(List.of(DialogInput.text("fw_input", inputLabel)
                                .initial(initialValue == null ? "" : initialValue)
                                .maxLength(Math.max(1, maxLength))
                                .build()))
                        .build())
                .type(DialogType.confirmation(confirmBtn, cancelBtn))
        );

        player.showDialog(dialog);
    }

    @EventHandler
    public void onChatFallback(AsyncChatEvent event) {
        Consumer<String> callback = chatFallbacks.remove(event.getPlayer().getUniqueId());
        if (callback == null) return;
        event.setCancelled(true);
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (plain.equalsIgnoreCase("cancel")) {
            Bukkit.getScheduler().runTask(plugin, () ->
                    TextUtil.send(event.getPlayer(), "Cancelled.",
                            plugin.getConfig().getString("branding.muted-text", "#B0BEC5")));
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> callback.accept(plain));
    }
}
