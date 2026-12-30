package ru.astral.arms.item;

import net.minecraft.server.level.ServerPlayer;

/** Server side of a weapon's buttons. The "custom" flags tell the client to swallow the vanilla click. */
public interface AstralWeapon {
    default boolean customAttack() { return false; }
    default boolean customUse() { return false; }
    default boolean customPick() { return false; }

    default void primary(ServerPlayer p) {}
    default void secondary(ServerPlayer p) {}
    default void middle(ServerPlayer p) {}
    default void ability(ServerPlayer p) {}
}
