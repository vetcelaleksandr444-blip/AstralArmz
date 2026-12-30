package ru.astral.arms.logic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.astral.arms.AstralArms;
import ru.astral.arms.item.SpaceBladeItem;

@Mod.EventBusSubscriber(modid = AstralArms.ID)
public final class Events {

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel level) {
            TimeStop.tick(level);
            Charm.tickFlames(level);
            TetherAbilities.tick(level);
            GlassAbilities.tick(level);
        }
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent e) {
        LivingEntity living = e.getEntity();
        if (!(living instanceof Player) && TimeStop.isFrozen(living)) {
            e.setCanceled(true);
            return;
        }
        if (living instanceof Mob mob) Charm.tickMob(mob);
    }

    @SubscribeEvent
    public static void attacked(LivingAttackEvent e) {
        var attacker = e.getSource().getEntity();
        if (attacker != null) {
            // Frozen beings cannot attack, charmed mobs never hurt their master or each other.
            if (TimeStop.isFrozen(attacker) || TetherAbilities.isStunned(attacker)) e.setCanceled(true);
            if (Charm.isCharmed(attacker) && (e.getEntity().getUUID().equals(Charm.owner(attacker)) || Charm.isCharmed(e.getEntity())))
                e.setCanceled(true);
        }
        if (TimeStop.isFrozen(e.getEntity())) e.getEntity().invulnerableTime = 0;
    }

    /** Water orbs soak 20%, the ash vessel pays part of the damage back. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void protect(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (TridentAbilities.hasOrbs(p)) e.setAmount(e.getAmount() * 0.8f);
        GlassAbilities.onPlayerHurt(p, e.getAmount());
    }

    /** No fall damage right after a tether dash. */
    @SubscribeEvent
    public static void fall(net.minecraftforge.event.entity.living.LivingFallEvent e) {
        if (e.getEntity().getPersistentData().getLong("aw_nofall") > e.getEntity().level().getGameTime()) e.setCanceled(true);
    }

    /** The sandstone wall of the glass leaves no drops. */
    @SubscribeEvent
    public static void breakBlock(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (GlassAbilities.isTemporary(e.getLevel(), e.getPos())) {
            e.setCanceled(true);
            e.getLevel().removeBlock(e.getPos(), false);
        }
    }

    /** Sword progression: bonus damage applies to normal hits and the space cut alike. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (e.getSource().getDirectEntity() instanceof ServerPlayer p && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                && p.getMainHandItem().getItem() instanceof SpaceBladeItem) {
            e.setAmount(e.getAmount() * (1 + Progress.damageBonus(Progress.get(p, Progress.SWORD)) / 100f));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        Damage.Credit credit = Damage.current();
        var source = e.getSource();
        if (credit == null && source.getEntity() != null) {
            if (Charm.isCharmed(source.getEntity())) {
                credit = new Damage.Credit(Charm.owner(source.getEntity()), Progress.RIFLE);
            } else if (source.getDirectEntity() instanceof ServerPlayer p && p.getMainHandItem().getItem() instanceof SpaceBladeItem) {
                credit = new Damage.Credit(p.getUUID(), Progress.SWORD);
            }
        }
        if (credit == null || dead.getUUID().equals(credit.owner())) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(credit.owner());
        if (owner == null) return;
        var data = Progress.data(owner);
        data.putInt(credit.key(), data.getInt(credit.key()) + 1);
    }

    @SubscribeEvent
    public static void changeTarget(LivingChangeTargetEvent e) {
        var mob = e.getEntity();
        var target = e.getNewTarget();
        if (target != null && Charm.isCharmed(mob) && (Charm.isCharmed(target) || target.getUUID().equals(Charm.owner(mob))))
            e.setCanceled(true);
    }

    // Frozen players cannot act.
    @SubscribeEvent
    public static void frozenAttack(AttackEntityEvent e) {
        if (TimeStop.isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void frozenInteract(PlayerInteractEvent.RightClickBlock e) {
        if (TimeStop.isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void frozenUse(PlayerInteractEvent.RightClickItem e) {
        if (TimeStop.isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void frozenDig(PlayerInteractEvent.LeftClickBlock e) {
        if (TimeStop.isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide()) TimeStop.onLoad(e.getEntity());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        var id = e.getEntity().getUUID();
        RifleAbilities.forget(id);
        TetherAbilities.forget(id);
        GlassAbilities.forget(id);
        TridentAbilities.forget(id);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        TimeStop.endAll();
        Charm.clear();
        TetherAbilities.clear();
        GlassAbilities.clear();
    }
}
