package io.github.azenenen.burpath.config;

import java.util.Locale;

/** Items of the menus that gui.yml can change. */
public enum GuiIcon {
    CONFIRM, CANCEL, BACK, PREVIOUS_PAGE, NEXT_PAGE, INFORMATION, LEVEL, QUEST, REWARDS, ABILITIES,
    TIER_MARK_REACHED, TIER_MARK_CURRENT, TIER_MARK_LOCKED, ADVANCE_READY, ADVANCE_LOCKED, ADVANCE_FINISHED,
    ADMIN_RELOAD, ADMIN_INTEGRATIONS, ADMIN_RESET, ABILITY_ON, ABILITY_OFF;

    String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
