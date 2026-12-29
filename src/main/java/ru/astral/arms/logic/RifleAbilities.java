package ru.astral.arms.logic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;
import ru.astral.arms.entity.DirtBolt;
import ru.astral.arms.entity.LightDrone;

import java.util.*;

public final class RifleAbilities {
    private static final Map<UUID, List<Mob>> MARKS = new HashMap<>();

    public static boolean isBoss(Entity e) {
        return e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden;
    }

    private static void say(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.displayClientMessage(Component.translatable("msg.astralarms." + key, args).withStyle(color), true);
    }

    public static void shoot(ServerPlayer p) {
        var item = AstralArms.STORM_RIFLE.get();
        if (p.getCooldowns().isOnCooldown(item)) return;
        if (!p.isCreative() && !takeDirt(p)) {
            say(p, ChatFormatting.RED, "no_dirt");
            return;
        }
        p.getCooldowns().addCooldown(item, 10);
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle();
        DirtBolt bolt = new DirtBolt(AstralArms.BOLT.get(), level);
        Vec3 start = p.getEyePosition().add(look.scale(0.8)).add(0, -0.15, 0);
        bolt.setPos(start.x, start.y, start.z);
        bolt.setOwner(p);
        bolt.shoot(look.x, look.y, look.z, 3.2f, 0.3f);
        level.addFreshEntity(bolt);
        level.playSound(null, p.blockPosition(), AstralArms.S_SHOT.get(), SoundSource.PLAYERS, 1.5f, 0.95f + level.random.nextFloat() * 0.1f);
    }

    private static boolean takeDirt(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ItemTags.DIRT)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    private static List<Mob> marks(ServerPlayer p) {
        List<Mob> list = MARKS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        list.removeIf(m -> !m.isAlive() || m.level() != p.level());
        return list;
    }

    public static void mark(ServerPlayer p) {
        Vec3 start = p.getEyePosition();
        Vec3 end = start.add(p.getLookAngle().scale(64));
        HitResult wall = p.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, start, end,
                p.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.5),
                e -> e instanceof Mob m && m.isAlive() && !isBoss(e) && !Charm.isCharmed(e), 64 * 64);
        if (hit == null) return;
        Mob mob = (Mob) hit.getEntity();
        List<Mob> list = marks(p);
        int max = Progress.maxTargets(Progress.get(p, Progress.RIFLE));
        if (list.remove(mob)) {
            mob.setGlowingTag(false);
        } else {
            if (list.size() >= max) list.remove(0).setGlowingTag(false);
            list.add(mob);
            mob.setGlowingTag(true);
        }
        p.level().playSound(null, p.blockPosition(), AstralArms.S_MARK.get(), SoundSource.PLAYERS, 1f, 1f);
        say(p, ChatFormatting.AQUA, "marked", list.size(), max);
    }

    public static void activate(ServerPlayer p) {
        List<Mob> list = marks(p);
        if (list.isEmpty()) {
            say(p, ChatFormatting.GRAY, "no_marks");
            return;
        }
        list.forEach(m -> Charm.charm(m, p.getUUID()));
        say(p, ChatFormatting.DARK_PURPLE, "charmed", list.size());
        list.clear();
        p.level().playSound(null, p.blockPosition(), AstralArms.S_CHARM.get(), SoundSource.PLAYERS, 1.5f, 1f);
    }

    public static void summonDrone(ServerPlayer p) {
        long left = Progress.cooldownLeft(p, "droneReady");
        if (left > 0 && !p.isCreative()) {
            say(p, ChatFormatting.RED, "cooldown", (left + 19) / 20);
            return;
        }
        ServerLevel level = p.serverLevel();
        if (!level.getEntitiesOfClass(LightDrone.class, p.getBoundingBox().inflate(32), d -> p.getUUID().equals(d.ownerId())).isEmpty()) return;
        LightDrone drone = new LightDrone(AstralArms.DRONE.get(), level);
        drone.setOwner(p.getUUID());
        drone.setPos(p.getX(), p.getY() + 2.8, p.getZ());
        level.addFreshEntity(drone);
        Progress.setCooldown(p, "droneReady", 30 * 20);
        level.playSound(null, p.blockPosition(), AstralArms.S_MARK.get(), SoundSource.PLAYERS, 1f, 1.6f);
    }

    public static void forget(UUID player) {
        List<Mob> list = MARKS.remove(player);
        if (list != null) list.forEach(m -> m.setGlowingTag(false));
    }
}
