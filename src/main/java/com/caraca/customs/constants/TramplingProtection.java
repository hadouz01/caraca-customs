package com.caraca.customs.constants;

/**
 * When a player falling on farmland doesn't trample it, so the plant on it doesn't break.
 *
 * @author hadouz01
 * @since 1.7.11
 */
public enum TramplingProtection {
    /**
     * Farmland is trampled like in vanilla.
     */
    NEVER,
    /**
     * Players never trample farmland.
     */
    ALWAYS,
    /**
     * Players don't trample farmland while wearing Feather Falling, leather or netherite boots.
     */
    BOOTS
}
