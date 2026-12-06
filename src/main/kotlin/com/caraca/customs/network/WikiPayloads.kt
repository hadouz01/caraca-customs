package com.caraca.customs.network

/**
 * Sizes shared by the Wiki editor's packets.
 *
 * @author hadouz01
 * @since 1.7.12
 */
object WikiPayloads {

    /**
     * Longest id, error key or picture hash.
     */
    const val MAX_ID = 256

    /**
     * Longest guide JSON a server sends.
     */
    const val MAX_GUIDE = 262_144

    /**
     * Longest piece of a guide a client sends. At most 3 bytes a character, so it stays under the 32 KB a client can
     * send at once.
     */
    const val SAVE_PART = 8_000

    /**
     * Longest picture metadata JSON.
     */
    const val MAX_META = 8_192

    /**
     * Bytes of a picture piece a client sends.
     */
    const val UPLOAD_PART = 24_000

    /**
     * Bytes of a picture piece a server sends.
     */
    const val DOWNLOAD_PART = 512 * 1024
}
