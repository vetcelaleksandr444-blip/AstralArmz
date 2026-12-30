package ru.astral.arms.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;
import ru.astral.arms.entity.SpaceRift;
import ru.astral.arms.logic.Damage;
import ru.astral.arms.logic.Progress;

import javax.annotation.Nullable;
import java.util.List;

public class SpaceBladeItem extends SwordItem implements AstralWeapon {
    private static final float CUT_DAMAGE = 35f;
    private static final double CUT_LENGTH = 16;

    public SpaceBladeItem() {
        super(Tiers.NETHERITE, 9, -2.4f, new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public void ability(net.minecraft.server.level.ServerPlayer p) { ru.astral.arms.logic.TimeStop.cast(p); }

    @Override
    public boolean isDamageable(ItemStack stack) { return false; }

    /** Left click: an air slash crescent in front of the player. */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity.level() instanceof ServerLevel level) {
            long now = level.getGameTime();
            if (now - entity.getPersistentData().getLong("aw_slash") >= 8) {
                entity.getPersistentData().putLong("aw_slash", now);
                Vec3 at = entity.getEyePosition().add(entity.getLookAngle().scale(2.2)).add(0, -0.3, 0);
                level.sendParticles(AstralArms.P_SLASH.get(), at.x, at.y, at.z, 1, 0, 0, 0, 0);
                level.playSound(null, entity.blockPosition(), AstralArms.S_SLASH.get(), SoundSource.PLAYERS, 1f,
                        0.9f + level.random.nextFloat() * 0.2f);
            }
        }
        return false;
    }

    /** Right click: cut space itself. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, 5 * 20);
        player.swing(hand, true);
        if (world instanceof ServerLevel level) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            SpaceRift rift = new SpaceRift(AstralArms.RIFT.get(), level);
            rift.moveTo(eye.x, eye.y, eye.z, player.getYRot(), player.getXRot());
            level.addFreshEntity(rift);
            Vec3 end = eye.add(look.scale(CUT_LENGTH));
            var area = player.getBoundingBox().expandTowards(look.scale(CUT_LENGTH)).inflate(3);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
                Vec3 c = target.getBoundingBox().getCenter();
                Vec3 seg = end.subtract(eye);
                double t = Math.max(0, Math.min(1, c.subtract(eye).dot(seg) / seg.lengthSqr()));
                double reach = 2.0 + target.getBbWidth() / 2;
                if (c.distanceToSqr(eye.add(seg.scale(t))) <= reach * reach) {
                    Damage.deal(target, level.damageSources().playerAttack(player), CUT_DAMAGE, player.getUUID(), Progress.SWORD);
                }
            }
            level.playSound(null, player.blockPosition(), AstralArms.S_SPACE_CUT.get(), SoundSource.PLAYERS, 2f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(stack, world.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && holder instanceof Player p && p.tickCount % 10 == 0) {
            int kills = Progress.get(p, Progress.SWORD);
            if (stack.getOrCreateTag().getInt("kills") != kills) stack.getOrCreateTag().putInt("kills", kills);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int kills = stack.getTag() == null ? 0 : stack.getTag().getInt("kills");
        tip.add(Component.translatable("tip.astralarms.kills", kills).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("tip.astralarms.blade_stats", Progress.damageBonus(kills), Progress.stopSeconds(kills)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.translatable("tip.astralarms.blade_keys").withStyle(ChatFormatting.GRAY));
    }
}
