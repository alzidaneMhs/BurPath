package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.GuiIcon;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** A list that can be longer than one menu. The last row is for buttons. */
abstract class PagedMenu<T> extends Menu {

    static final int PER_PAGE = 45;

    private int page;

    PagedMenu(Services services, Player player, String permission, Component title) {
        super(services, player, permission, 6, title);
    }

    protected abstract List<T> entries();

    protected abstract void drawEntry(int slot, T entry);

    /** Adds what is below the list, except for the slots 45 and 53. */
    protected abstract void drawButtons();

    @Override
    protected final void draw() {
        List<T> entries = entries();
        int pages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = page * PER_PAGE; i < Math.min(entries.size(), (page + 1) * PER_PAGE); i++) {
            drawEntry(i - page * PER_PAGE, entries.get(i));
        }
        if (page > 0) {
            button(45, icon(GuiIcon.PREVIOUS_PAGE, text("menu.common.previous")), () -> turn(-1));
        }
        if (page < pages - 1) {
            button(53, icon(GuiIcon.NEXT_PAGE, text("menu.common.next")), () -> turn(1));
        }
        drawButtons();
    }

    private void turn(int by) {
        page += by;
        redraw();
    }
}
