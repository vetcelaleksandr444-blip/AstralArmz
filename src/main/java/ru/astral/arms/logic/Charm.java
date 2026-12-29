package ru.astral.arms.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Mobs that fight for the player, then burn away in black flame. */
public final class Charm {
    public static final int DURATION = 20 * 20;

    private static final class Flame {
        final ServerLevel level;
        final Vec3 pos;
        int ticks = 5 * 20;
        Flame(ServerLevel l, Vec3 p) { level = l; pos = p; }
    }

    private static final List<Flame> FLAMES = new ArrayList<>();

    public static boolean isCharmed(net.minecraft.world.entity.Entity e) {
        return e.getPersistentData().contains("aw_charm");
    }

    public static UUID owner(net.minecraft.world.entity.Entity e) {
        return e.getPersistentData().getCompound("aw_charm").getUUID("owner");
    }

    public static void charm(Mob mob, UUID owner) {
        CompoundTag t = new CompoundTag();
        t.putUUID("owner", owner);
        t.putLong("until", mob.level().getGameTime() + DURATION);
        mob.getPersistentData().put("aw_charm", t);
        mob.setTarget(null);
        mob.setGlowingTag(true);
        mob.setPersistenceRequired();
    }

    public static void tickMob(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !isCharmed(mob) || !mob.isAlive()) return;
        CompoundTag t = mob.getPersistentData().getCompound("aw_charm");
        UUID owner = t.getUUID("owner");
        if (level.getGameTime() >= t.getLong("until")) {
            FLAMES.add(new Flame(level, mob.position()));
            mob.setGlowingTag(false);
            Damage.deal(mob, level.damageSources().genericKill(), Float.MAX_VALUE, owner, Progress.RIFLE);
            return;
        }
        if (mob.tickCount % 5 != 0) return;
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(16),
                        e -> e != mob && e.isAlive() && !isCharmed(e) && !e.getUUID().equals(owner)
                                && (e instanceof Enemy || e instanceof Mob m && m.getTarget() != null && m.getTarget().getUUID().equals(owner)))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        mob.setTarget(target);
        if (target == null) return;
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED)) {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
        // Peaceful animals have no attack AI of their own, so we drive them.
        if (!(mob instanceof Enemy)) {
            mob.getNavigation().moveTo(target, 1.4);
            double reach = mob.getBbWidth() + target.getBbWidth() + 1.0;
            if (mob.distanceToSqr(target) <= reach * reach && mob.tickCount % 20 == 0) {
                float dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE) != null
                        ? (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE) : 4f;
                Damage.deal(target, level.damageSources().mobAttack(mob), Math.max(4f, dmg), owner, Progress.RIFLE);
            }
        }
    }

    public static void tickFlames(ServerLevel level) {
        FLAMES.removeIf(f -> {
            if (f.level != level) return false;
            level.sendParticles(AstralArms.P_FLAME.get(), f.pos.x, f.pos.y + 0.4, f.pos.z, 4, 0.35, 0.35, 0.35, 0.01);
            return --f.ticks <= 0;
        });
    }

    public static void clear() { FLAMES.clear(); }
}
