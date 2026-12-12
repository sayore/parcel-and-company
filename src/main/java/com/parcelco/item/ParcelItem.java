package com.parcelco.item;

import com.parcelco.block.ParcelPileBlock;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelPalletBlockEntity;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelScaleBlockEntity;
import com.parcelco.blockentity.ParcelStampPressBlockEntity;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.registry.ModBlocks;
import com.parcelco.registry.ModDataComponents;
import com.parcelco.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public class ParcelItem extends Item {
    public ParcelItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(ParcelData data) {
        ItemStack stack = new ItemStack(ModItems.PARCEL.get());
        stack.set(ModDataComponents.PARCEL_DATA.get(), data);
        return stack;
    }

    public static ParcelData getData(ItemStack stack) {
        ParcelData data = stack.get(ModDataComponents.PARCEL_DATA.get());
        return data != null ? data : ParcelData.EMPTY;
    }

    public static void setData(ItemStack stack, ParcelData data) {
        stack.set(ModDataComponents.PARCEL_DATA.get(), data);
    }

    @Override
    public Component getName(ItemStack stack) {
        ParcelData data = getData(stack);
        return Component.translatable("item.parcelco.parcel.named",
                Component.translatable(data.size().translationKey()),
                data.trackingId());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        ParcelData data = getData(stack);

        if (data.canUnpack()) {
            if (!level.isClientSide) {
                for (ItemStack content : data.copyContents()) {
                    if (!player.getInventory().add(content)) {
                        player.drop(content, false);
                    }
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.9f, 1.1f);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
                }
                stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        if (data.isServiceParcel() && !level.isClientSide) {
            player.displayClientMessage(Component.translatable("parcelco.msg.sealed_hint").withStyle(ChatFormatting.YELLOW), true);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }

        BlockEntity target = level.getBlockEntity(pos);
        if (target instanceof ParcelPileBlockEntity pile) {
            return acceptParcel(context, () -> pile.tryAddParcel(stack), SoundEvents.WOOD_PLACE, 1.1f);
        }
        if (target instanceof ParcelPalletBlockEntity pallet) {
            return acceptParcel(context, () -> pallet.tryAddParcel(stack), SoundEvents.WOOD_PLACE, 1.05f);
        }
        if (target instanceof ParcelScaleBlockEntity scale) {
            return acceptParcel(context, () -> scale.tryPlaceParcel(stack), SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, 1.2f);
        }
        if (target instanceof ParcelStampPressBlockEntity press) {
            return acceptParcel(context, () -> press.tryPlaceParcel(stack), SoundEvents.WOOD_PLACE, 0.95f);
        }
        if (target instanceof ParcelLabelDeskBlockEntity desk) {
            if (player != null && player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            return acceptParcel(context, () -> desk.tryInsertWorkParcel(stack), SoundEvents.BOOK_PAGE_TURN, 1.1f);
        }
        return InteractionResult.PASS;
    }

    private InteractionResult acceptParcel(UseOnContext context, BooleanSupplier insert,
                                           SoundEvent sound, float pitch) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (!insert.getAsBoolean()) {
                Player player = context.getPlayer();
                if (player != null) {
                    player.displayClientMessage(Component.translatable("parcelco.msg.placement_rejected"), true);
                }
                return InteractionResult.FAIL;
            }
            context.getItemInHand().shrink(1);
            level.playSound(null, context.getClickedPos(), sound, SoundSource.BLOCKS, 0.7f, pitch);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPlaceContext placement = new BlockPlaceContext(context);
        Level level = placement.getLevel();
        BlockPos pos = placement.getClickedPos();
        Player player = placement.getPlayer();
        ItemStack stack = placement.getItemInHand();
        BlockState pileState = ModBlocks.PARCEL_PILE.get().defaultBlockState();

        if (!placement.canPlace() || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getFluidState(pos).isEmpty()
                || !pileState.canSurvive(level, pos)
                || (player != null && !player.mayUseItemAt(pos, placement.getClickedFace(), stack))
                || !level.isUnobstructed(null, ParcelPileBlock.singleParcelShape(getData(stack).size())
                        .move(pos.getX(), pos.getY(), pos.getZ()))) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            BlockState previous = level.getBlockState(pos);
            if (!level.setBlock(pos, pileState, 3)) {
                return InteractionResult.FAIL;
            }
            if (!(level.getBlockEntity(pos) instanceof ParcelPileBlockEntity pile) || !pile.tryAddParcel(stack)) {
                level.setBlock(pos, previous, 3);
                return InteractionResult.FAIL;
            }
            stack.shrink(1);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.75f, 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ParcelData data = getData(stack);
        tooltip.add(Component.translatable("parcelco.tooltip.stage", Component.translatable(data.stage().translationKey()))
                .withStyle(data.stage() == ParcelStage.STAMPED ? ChatFormatting.GREEN : ChatFormatting.GOLD));

        if (data.stage() == ParcelStage.UNPROCESSED && data.sealed()) {
            tooltip.add(Component.translatable("parcelco.tooltip.weight_unknown").withStyle(ChatFormatting.GRAY));
        } else {
            String kg = String.format(Locale.ROOT, "%.2f kg", data.weightGrams() / 1000.0);
            tooltip.add(Component.translatable("parcelco.tooltip.weight", kg, Component.translatable(data.weightClassKey()))
                    .withStyle(ChatFormatting.GRAY));
        }

        tooltip.add(Component.translatable("parcelco.tooltip.zone", Component.translatable(data.zone().translationKey()), data.zone().code())
                .withStyle(ChatFormatting.AQUA));

        if (!data.recipient().isEmpty()) {
            tooltip.add(Component.translatable("parcelco.tooltip.recipient", data.recipient()).withStyle(ChatFormatting.WHITE));
        }
        if (!data.destinationStationId().isEmpty()) {
            tooltip.add(Component.translatable("parcelco.tooltip.dest_station", data.destinationStationId()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        if (data.fragile()) tooltip.add(Component.translatable("parcelco.flag.fragile").withStyle(ChatFormatting.RED));
        if (data.chilled()) tooltip.add(Component.translatable("parcelco.flag.chilled").withStyle(ChatFormatting.AQUA));
        if (data.priority()) tooltip.add(Component.translatable("parcelco.flag.priority").withStyle(ChatFormatting.YELLOW));
        if (data.damaged()) tooltip.add(Component.translatable("parcelco.flag.damaged").withStyle(ChatFormatting.DARK_RED));

        if (data.canUnpack()) {
            tooltip.add(Component.translatable("parcelco.tooltip.unpack_hint", data.contents().size()).withStyle(ChatFormatting.GREEN));
        } else if (data.isServiceParcel()) {
            tooltip.add(Component.translatable("parcelco.tooltip.payout", data.payoutCredits()).withStyle(ChatFormatting.GOLD));
        } else if (data.stage() == ParcelStage.OUTGOING_TRADE) {
            tooltip.add(Component.translatable("parcelco.tooltip.declared_value", data.declaredValue()).withStyle(ChatFormatting.GOLD));
        }
    }
}
