package com.caraca.customs.caracatron.notes

/**
 * A note of the Caracatron's Notes page, shared by every player of the world.
 *
 * @property id Note id, a random UUID.
 * @property title Name shown in the list.
 * @property text Body, where `\namespace:item` writes an item's icon and name.
 *
 * @author hadouz01
 * @since 1.10.10
 */
data class CaracatronNote(val id: String, val title: String, val text: String) {

    companion object {
        /**
         * Most characters of a title.
         */
        const val MAX_TITLE = 64

        /**
         * Most characters of a body.
         */
        const val MAX_TEXT = 4000

        /**
         * Most notes a world keeps.
         */
        const val MAX_NOTES = 200

        /**
         * Most characters of an id.
         */
        const val MAX_ID = 36
    }
}
