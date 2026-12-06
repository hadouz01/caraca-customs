package com.caraca.customs.constants;

/**
 * What the Caracatron brings back from when it was last closed, each player's own choice.
 *
 * @author hadouz01
 * @since 1.7.11
 */
public enum CaracatronMemory {
    /**
     * Nothing: it always opens on its first page.
     */
    NEVER,
    /**
     * The page it was on, with fresh searches.
     */
    PAGE,
    /**
     * The page, the searches, the selected species and item, their tabs and the Wiki's open guide and drawers. The
     * default.
     */
    PAGE_AND_SEARCH
}
