package ru.astral.arms.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import ru.astral.arms.logic.TetherAbilities;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

public class EclipseTetherItem extends Item implements AstralWeapon {
    public EclipseTetherItem() {
        super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    @Override public boolean customAttack() { return true; }
    @Override public boolean customUse() { return true; }
    @Override public void primary(ServerPlayer p) { TetherAbilities.attack(p); }
    @Override public void secondary(ServerPlayer p) { TetherAbilities.dash(p); }
    @Override public void ability(ServerPlayer p) { TetherAbilities.web(p); }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) { return false; }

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
        tip.add(Component.translatable("tip.astralarms.tether").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
