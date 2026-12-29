package ru.astral.arms.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Kill counters and cooldowns. Stored on the player, so they survive death and losing the weapon. */
public final class Progress {
    public static final String SWORD = "swordKills";
    public static final String RIFLE = "rifleKills";

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains("astralarms")) kept.put("astralarms", new CompoundTag());
        return kept.getCompound("astralarms");
    }

    public static int get(Player p, String key) { return data(p).getInt(key); }

    /** +2% damage for every 200 kills, at most +100%. */
    public static int damageBonus(int swordKills) { return Math.min(100, swordKills / 200 * 2); }

    /** 4 seconds, +1 for every 350 kills, at most 10. */
    public static int stopSeconds(int swordKills) { return 4 + Math.min(6, swordKills / 350); }

    /** 1 target, +1 for every 150 rifle kills, at most 5. */
    public static int maxTargets(int rifleKills) { return 1 + Math.min(4, rifleKills / 150); }

    /** Ticks left before the ability is ready again. */
    public static long cooldownLeft(Player p, String key) {
        return Math.max(0, data(p).getLong(key) - p.level().getServer().overworld().getGameTime());
    }

    public static void setCooldown(Player p, String key, int ticks) {
        data(p).putLong(key, p.level().getServer().overworld().getGameTime() + ticks);
    }
}
