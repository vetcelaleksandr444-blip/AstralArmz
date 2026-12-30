package ru.astral.arms.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import ru.astral.arms.logic.Progress;

import javax.annotation.Nullable;
import java.util.List;

/** Has no durability at all, so it can never break. Buttons are handled on the client. */
public class StormRifleItem extends Item implements AstralWeapon {
    public StormRifleItem() {
        super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    @Override public boolean customAttack() { return true; }
    @Override public boolean customUse() { return true; }
    @Override public boolean customPick() { return true; }
    @Override public void primary(net.minecraft.server.level.ServerPlayer p) { ru.astral.arms.logic.RifleAbilities.shoot(p); }
    @Override public void secondary(net.minecraft.server.level.ServerPlayer p) { ru.astral.arms.logic.RifleAbilities.mark(p); }
    @Override public void middle(net.minecraft.server.level.ServerPlayer p) { ru.astral.arms.logic.RifleAbilities.activate(p); }
    @Override public void ability(net.minecraft.server.level.ServerPlayer p) { ru.astral.arms.logic.RifleAbilities.summonDrone(p); }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) { return false; }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && holder instanceof Player p && p.tickCount % 10 == 0) {
            int kills = Progress.get(p, Progress.RIFLE);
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
        tip.add(Component.translatable("tip.astralarms.targets", Progress.maxTargets(kills)).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tip.astralarms.rifle_keys").withStyle(ChatFormatting.GRAY));
    }
}
