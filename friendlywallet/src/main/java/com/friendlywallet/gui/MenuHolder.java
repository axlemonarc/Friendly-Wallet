package com.friendlywallet.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class MenuHolder implements InventoryHolder {

    public enum Screen {
        HOME,
        WITHDRAW_SELECT,
        WITHDRAW_DETAIL,
        SELL,
        DAILY,
        HISTORY,
        DIRECTORY,
        PROFILE_BALANCES,
        PROFILE_STATS,
        STAFF
    }

    private Inventory inventory;
    private final Screen screen;
    private Screen returnScreen;
    private String currencyId;
    private String targetUuid;
    private String targetName;
    private String searchQuery;
    private Long fromEpoch;
    private Long toEpoch;
    private int page;

    public MenuHolder(Screen screen) {
        this.screen = screen;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) { this.inventory = inventory; }
    public Screen screen() { return screen; }
    public Screen returnScreen() { return returnScreen; }
    public MenuHolder returnScreen(Screen returnScreen) { this.returnScreen = returnScreen; return this; }
    public String currencyId() { return currencyId; }
    public MenuHolder currencyId(String currencyId) { this.currencyId = currencyId; return this; }
    public String targetUuid() { return targetUuid; }
    public MenuHolder targetUuid(String targetUuid) { this.targetUuid = targetUuid; return this; }
    public String targetName() { return targetName; }
    public MenuHolder targetName(String targetName) { this.targetName = targetName; return this; }
    public String searchQuery() { return searchQuery; }
    public MenuHolder searchQuery(String searchQuery) { this.searchQuery = searchQuery; return this; }
    public Long fromEpoch() { return fromEpoch; }
    public MenuHolder fromEpoch(Long fromEpoch) { this.fromEpoch = fromEpoch; return this; }
    public Long toEpoch() { return toEpoch; }
    public MenuHolder toEpoch(Long toEpoch) { this.toEpoch = toEpoch; return this; }
    public int page() { return page; }
    public MenuHolder page(int page) { this.page = Math.max(0, page); return this; }
}
