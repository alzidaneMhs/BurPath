package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.GuiIcon;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Asks once more before something that cannot be taken back. */
final class ConfirmMenu extends Menu {

    private final ItemStack question;
    private final Runnable confirm;
    private final Runnable cancel;
    private final boolean choosing;

    private ConfirmMenu(Services services, Player player, String permission, ItemStack question, Runnable confirm,
                        Runnable cancel, boolean choosing) {
        super(services, player, permission, 3, services.configuration().get().messages().text("menu.title.confirm"));
        this.question = question;
        this.confirm = confirm;
        this.cancel = cancel;
        this.choosing = choosing;
    }

    static void open(Services services, Player player, String permission, ItemStack question, Runnable confirm,
                     Runnable cancel) {
        new ConfirmMenu(services, player, permission, question, confirm, cancel, false).open();
    }

    static void openToChoose(Services services, Player player, String permission, ItemStack question,
                             Runnable confirm, Runnable cancel) {
        new ConfirmMenu(services, player, permission, question, confirm, cancel, true).open();
    }

    @Override
    protected boolean isChoosing() {
        return choosing;
    }

    @Override
    protected void draw() {
        button(11, icon(GuiIcon.CONFIRM, text("menu.common.confirm")), confirm);
        show(13, question);
        button(15, icon(GuiIcon.CANCEL, text("menu.common.cancel")), cancel);
    }
}
