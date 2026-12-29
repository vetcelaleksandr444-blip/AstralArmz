package ru.astral.arms.logic;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Remembers which player and weapon is dealing damage right now, so kills are credited correctly. */
public final class Damage {
    public record Credit(UUID owner, String key) {}

    private static Credit current;

    public static Credit current() { return current; }

    public static boolean deal(Entity target, DamageSource source, float amount, UUID owner, String key) {
        Credit before = current;
        current = new Credit(owner, key);
        try {
            target.invulnerableTime = 0;
            return target.hurt(source, amount);
        } finally {
            current = before;
        }
    }
}
