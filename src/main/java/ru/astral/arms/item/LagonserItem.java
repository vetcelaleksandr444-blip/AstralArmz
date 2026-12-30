package ru.astral.arms.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import ru.astral.arms.logic.Combat;
import ru.astral.arms.logic.Fx;
import ru.astral.arms.logic.TridentAbilities;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** Lagonser: overhead strikes, a returning throw and orbiting water. */
public class LagonserItem extends SwordItem implements AstralWeapon {
    public LagonserItem() {
        super(Tiers.NETHERITE, 7, -2.6f, new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public boolean isDamageable(ItemStack stack) { return false; }

    @Override
    public void ability(ServerPlayer p) { TridentAbilities.orbs(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || stack.getOrCreateTag().getBoolean("thrown")) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer p) {
            stack.getOrCreateTag().putBoolean("thrown", true);
            TridentAbilities.throwTrident(p);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        return stack.getOrCreateTag().getBoolean("thrown");     // no melee while the trident is away
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof ServerPlayer p && !stack.getOrCreateTag().getBoolean("thrown") && Combat.ready(p, "aw_chop", 8)) {
            Fx.anim(p, Fx.Anim.CHOP);
        }
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer p) TridentAbilities.onHit(p, target);
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (holder instanceof ServerPlayer p && p.tickCount % 10 == 0 && stack.getOrCreateTag().getBoolean("thrown")
                && !TridentAbilities.isFlying(p)) {
            stack.getOrCreateTag().putBoolean("thrown", false);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) {
        return slotChanged || a.getItem() != b.getItem();
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, LocalPlayer player,
                    net.minecraft.world.entity.HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
                return ru.astral.arms.client.HandAnim.apply(pose, player, arm, partial, equip);
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tip.astralarms.lagonser").withStyle(ChatFormatting.AQUA));
    }
}
