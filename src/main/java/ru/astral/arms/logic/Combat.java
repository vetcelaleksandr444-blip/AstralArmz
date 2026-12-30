package ru.astral.arms.logic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Combat {
    private static final String KILLS = "otherKills";

    /** Anything a direct hit may damage: not yourself, not your pets. */
    public static boolean canHit(LivingEntity e, ServerPlayer p) {
        return e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator()
                && !(e instanceof TamableAnimal t && t.isOwnedBy(p))
                && !(e instanceof ru.astral.arms.entity.ShadowClone c && p.getUUID().equals(c.ownerId()));
    }

    /** Who area abilities go after: monsters and whatever is currently attacking you. */
    public static boolean isFoe(LivingEntity e, ServerPlayer p) {
        return canHit(e, p) && !Charm.isCharmed(e)
                && (e instanceof Enemy || e instanceof Mob m && m.getTarget() == p);
    }

    public static boolean hurt(ServerPlayer p, LivingEntity target, float amount) {
        return Damage.deal(target, p.damageSources().indirectMagic(p, p), amount, p.getUUID(), KILLS);
    }

    public static List<LivingEntity> around(ServerLevel level, Vec3 c, double radius, java.util.function.Predicate<LivingEntity> filter) {
        var box = new net.minecraft.world.phys.AABB(c, c).inflate(radius);
        return new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, box,
                e -> filter.test(e) && e.getBoundingBox().getCenter().distanceTo(c) <= radius + e.getBbWidth() / 2));
    }

    /** Point the player looks at, stopping at blocks. */
    public static Vec3 lookEnd(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 end = start.add(p.getLookAngle().scale(range));
        var hit = p.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    /** Living things on the line of sight, nearest first. */
    public static List<LivingEntity> line(ServerPlayer p, double range, double width) {
        Vec3 start = p.getEyePosition();
        Vec3 end = lookEnd(p, range);
        var area = p.getBoundingBox().expandTowards(end.subtract(start)).inflate(width + 1);
        List<LivingEntity> list = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> canHit(e, p) && e.getBoundingBox().inflate(width).clip(start, end).isPresent()));
        list.sort(Comparator.comparingDouble(p::distanceToSqr));
        return list;
    }

    public static void push(LivingEntity e, Vec3 velocity) {
        if (RifleAbilities.isBoss(e)) return;
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
    }

    public static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    /** Returns true when the attack is off cooldown, and starts it. */
    public static boolean ready(ServerPlayer p, String key, int ticks) {
        long now = p.level().getGameTime();
        if (now < p.getPersistentData().getLong(key)) return false;
        p.getPersistentData().putLong(key, now + ticks);
        return true;
    }

    /** Long cooldown with a message. Creative players skip it. */
    public static boolean cooled(ServerPlayer p, String key) {
        long left = Progress.cooldownLeft(p, key);
        if (left <= 0 || p.isCreative()) return true;
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.astralarms.cooldown", (left + 19) / 20)
                .withStyle(net.minecraft.ChatFormatting.RED), true);
        return false;
    }
}
