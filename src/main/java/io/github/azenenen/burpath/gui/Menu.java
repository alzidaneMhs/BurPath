package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.quest.Quest;
import io.github.azenenen.burpath.util.Text;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * A chest menu for one player. Buttons are found by slot, never by looking at the clicked item, and the permission
 * is checked again on every click.
 */
abstract class Menu implements InventoryHolder {

    private static final int LORE_WIDTH = 38;
    /** Letters of a progress bar. */
    private static final int BAR = 20;

    private record Button(String permission, Runnable action) {
    }

    protected final Services services;
    protected final Player player;
    private final String permission;
    private final Inventory inventory;
    private final Map<Integer, Button> buttons = new HashMap<>();

    Menu(Services services, Player player, String permission, int rows, Component title) {
        this.services = services;
        this.player = player;
        this.permission = permission;
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    /** Fills the empty menu. */
    protected abstract void draw();

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    final void open() {
        if (allowed(permission)) {
            redraw();
            player.openInventory(inventory);
        }
    }

    final void redraw() {
        inventory.clear();
        buttons.clear();
        draw();
        ItemStack filler = item(configuration().filler(), Component.empty(), List.of());
        for (int slot = 0; slot < inventory.getSize() && !filler.isEmpty(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, filler);
            }
        }
    }

    /** Whether this menu is a step on the way to a Path. */
    protected boolean isChoosing() {
        return false;
    }

    /** Called when the player closes the menu, not when a button does. */
    final void closed() {
        if (isChoosing() && services.data().get(player.getUniqueId()).filter(data -> !data.hasPath()).isPresent()) {
            configuration().messages().send(player, "pending");
        }
    }

    final void click(int slot) {
        Button button = buttons.get(slot);
        if (button != null && allowed(permission) && allowed(button.permission())) {
            button.action().run();
        }
    }

    private boolean allowed(String required) {
        if (player.hasPermission(required)) {
            return true;
        }
        player.closeInventory();
        configuration().messages().send(player, "command.no-permission");
        return false;
    }

    protected final Configuration configuration() {
        return services.configuration().get();
    }

    protected final int size() {
        return inventory.getSize();
    }

    protected final void show(int slot, ItemStack item) {
        inventory.setItem(slot, item);
    }

    protected final void button(int slot, ItemStack item, Runnable action) {
        button(slot, permission, item, action);
    }

    /** Adds a button, unless the player lacks the additional permission. */
    protected final void button(int slot, String required, ItemStack item, Runnable action) {
        if (player.hasPermission(required)) {
            inventory.setItem(slot, item);
            buttons.put(slot, new Button(required, action));
        }
    }

    protected final Component text(String key, Object... values) {
        return configuration().messages().text(key, values);
    }

    protected final List<Component> lines(String key, Object... values) {
        return configuration().messages().lines(key, values);
    }

    /** A longer text from paths.yml or abilities.yml, split into lines. */
    protected final List<Component> description(String text) {
        return Text.wrap(text, LORE_WIDTH).stream().map(line -> text("menu.path.description", "line", line)).toList();
    }

    /** What a Path is about, and when and how it is at its best. */
    protected final List<Component> about(PathDefinition path) {
        List<Component> about = new ArrayList<>();
        about.add(text("menu.path.theme", "theme", path.theme()));
        about.add(Component.empty());
        about.addAll(description(path.description()));
        if (!path.strongest().isEmpty() || !path.style().isEmpty()) {
            about.add(Component.empty());
        }
        if (!path.strongest().isEmpty()) {
            about.add(text("menu.path.strongest", "strongest", path.strongest()));
        }
        about.addAll(Text.wrap(path.style(), LORE_WIDTH).stream()
                .map(line -> text("menu.path.style", "line", line)).toList());
        return about;
    }

    protected final ItemStack icon(GuiIcon icon, Component name, List<Component> lore) {
        return item(configuration().icons().get(icon), name, lore);
    }

    protected final ItemStack icon(GuiIcon icon, Component name) {
        return icon(icon, name, List.of());
    }

    protected static ItemStack item(Material material, Component name, Collection<Component> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Text.upright(name));
            meta.lore(new ArrayList<>(lore.stream().map(Text::upright).toList()));
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }

    protected static ItemStack item(PathDefinition path, Collection<Component> lore) {
        ItemStack item = item(path.icon(), path.banner(), lore);
        if (path.itemModel() != null) {
            item.editMeta(meta -> meta.setItemModel(path.itemModel()));
        }
        return item;
    }

    protected static ItemStack head(OfflinePlayer owner, Component name, Collection<Component> lore) {
        ItemStack item = item(Material.PLAYER_HEAD, name, lore);
        item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(owner));
        return item;
    }

    protected static ItemStack glowing(ItemStack item, boolean glow) {
        if (glow) {
            item.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        }
        return item;
    }

    /** What a player has to do for a Tier, and how much of it is done. */
    protected final ItemStack quest(Quest quest, int tier) {
        int done = services.progression().questDone(player, quest);
        List<Component> lore = new ArrayList<>(description(quest.text()));
        lore.add(text("menu.quest.progress", "bar", bar((double) done / quest.amount()), "done", number(done),
                "amount", number(quest.amount())));
        if (done >= quest.amount()) {
            lore.add(text("menu.quest.done"));
        }
        return icon(GuiIcon.QUEST, text("menu.quest.title", "tier", tier), lore);
    }

    protected static Component bar(double share) {
        int full = (int) (Math.clamp(share, 0, 1) * BAR);
        return Component.text("|".repeat(full), NamedTextColor.GREEN)
                .append(Component.text("|".repeat(BAR - full), NamedTextColor.DARK_GRAY));
    }

    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    /** Shows whether a Tier is reached, for the slot below it. */
    protected final void mark(int slot, int number, int tier) {
        show(slot, icon(number > tier ? GuiIcon.TIER_MARK_LOCKED : number == tier ? GuiIcon.TIER_MARK_CURRENT
                : GuiIcon.TIER_MARK_REACHED, tierState(number, tier)));
    }

    protected final Component tierState(int number, int tier) {
        return text(number > tier ? "menu.path.locked" : number == tier ? "menu.path.current" : "menu.path.reached");
    }

    protected final void back(int slot, Runnable action) {
        button(slot, icon(GuiIcon.BACK, text("menu.common.back")), action);
    }

    /** Slots for a number of things in rows of at most seven, all of them centered. */
    static List<Integer> centered(int count, int firstRow) {
        List<Integer> slots = new ArrayList<>();
        int rows = Math.max(1, (count + 6) / 7);
        int placed = 0;
        for (int row = 0; row < rows; row++) {
            int inRow = (count - placed + rows - row - 1) / (rows - row);
            for (int column = 0; column < 9; column++) {
                int fromCenter = Math.abs(column - 4);
                // An even number leaves the middle free.
                if (inRow % 2 == 1 ? fromCenter <= inRow / 2 : fromCenter > 0 && fromCenter <= inRow / 2) {
                    slots.add((firstRow + row) * 9 + column);
                }
            }
            placed += inRow;
        }
        return slots;
    }
}
