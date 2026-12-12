package com.parcelco.item;

import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.List;

public class ParcelCartItem extends Item {
    public ParcelCartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPlaceContext placement = new BlockPlaceContext(context);
        Level level = placement.getLevel();
        BlockPos pos = placement.getClickedPos();
        BlockPos support = pos.below();
        Player player = placement.getPlayer();
        if (!placement.canPlace() || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getFluidState(pos).isEmpty()
                || !level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)
                || (player != null && !player.mayUseItemAt(pos, placement.getClickedFace(), placement.getItemInHand()))) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            ParcelCartEntity cart = ModEntities.PARCEL_CART.get().create(level);
            if (cart == null) {
                return InteractionResult.FAIL;
            }
            cart.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (!level.noCollision(cart) || !level.isUnobstructed(cart, Shapes.create(cart.getBoundingBox()))) {
                return InteractionResult.FAIL;
            }
            if (player != null) {
                cart.setYRot(player.getYRot());
                cart.setOwnerUuid(player.getUUID());
            }
            if (!level.addFreshEntity(cart)) {
                return InteractionResult.FAIL;
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.8f, 0.95f);
            if (player == null || !player.getAbilities().instabuild) {
                placement.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.parcelco.parcel_cart.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
