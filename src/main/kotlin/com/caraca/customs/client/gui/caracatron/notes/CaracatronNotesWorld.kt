package com.caraca.customs.client.gui.caracatron.notes

import com.caraca.customs.caracatron.notes.CaracatronNote
import com.caraca.customs.network.CaracatronNotesSyncPayload

/**
 * Notes of the world the client is in, as the server last sent them ([CaracatronNotesSyncPayload]).
 *
 * @author hadouz01
 * @since 1.10.10
 */
object CaracatronNotesWorld {

    /**
     * Notes of the world, oldest first.
     */
    var notes: List<CaracatronNote> = emptyList()
        private set

    /**
     * Called after the list changes, set by the Notes page while it's open.
     */
    var onChange: (() -> Unit)? = null

    /**
     * Takes the list the server sent.
     *
     * @param payload Packet with every note.
     */
    fun apply(payload: CaracatronNotesSyncPayload) {
        notes = payload.notes
        onChange?.invoke()
    }

    /**
     * Forgets the notes, when the client leaves a world.
     */
    fun clear() {
        notes = emptyList()
        onChange?.invoke()
    }
}
