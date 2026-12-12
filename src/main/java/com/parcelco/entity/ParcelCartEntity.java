package com.parcelco.entity;

import com.parcelco.ParcelConfig;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.menu.ParcelCartMenu;
import com.parcelco.network.ModNetworking;
import com.parcelco.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ParcelCartEntity extends Entity implements MenuProvider {
    private static final EntityDataAccessor<CompoundTag> DATA_CARGO =
            SynchedEntityData.defineId(ParcelCartEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> DATA_FOLLOWING =
            SynchedEntityData.defineId(ParcelCartEntity.class, EntityDataSerializers.BOOLEAN);

    private final List<ItemStack> parcels = new ArrayList<>();
    private UUID ownerUuid;
    private int hurtHits = 0;
    public float wheelSpin = 0.0f;

    public ParcelCartEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CARGO, new CompoundTag());
        builder.define(DATA_FOLLOWING, false);
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public boolean isFollowingOwner() {
        return entityData.get(DATA_FOLLOWING);
    }

    public void setFollowingOwner(boolean following) {
        entityData.set(DATA_FOLLOWING, following);
    }

    public List<ItemStack> getParcels() {
        if (level().isClientSide) {
            return decodeCargoTag(entityData.get(DATA_CARGO));
        }
        return Collections.unmodifiableList(parcels);
    }

    public int getUsedCapacity() {
        int sum = 0;
        for (ItemStack s : getParcels()) {
            sum += ParcelItem.getData(s).size().capacityCost();
        }
        return sum;
    }

    public int getTotalWeightGrams() {
        int sum = 0;
        for (ItemStack s : getParcels()) {
            sum += ParcelItem.getData(s).weightGrams();
        }
        return sum;
    }

    public int getEstimatedPayoutWithBonus() {
        int sum = 0;
        float mult = 1.0f + (ParcelConfig.CART_DISPATCH_BONUS_PERCENT.get() / 100.0f);
        for (ItemStack s : getParcels()) {
            int p = ParcelItem.getData(s).calculateFinalPayout();
            if (p > 0) {
                sum += Math.round(p * mult);
            }
        }
        return sum;
    }

    public boolean tryAddParcel(ItemStack stack) {
        if (!(stack.getItem() instanceof ParcelItem) || stack.isEmpty()) return false;
        int cost = ParcelItem.getData(stack).size().capacityCost();
        if (getUsedCapacity() + cost > ParcelSlotLayout.CART_CAPACITY) return false;
        parcels.add(stack.copyWithCount(1));
        syncCargoToClient();
        return true;
    }

    public ItemStack popLastParcel() {
        if (parcels.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = parcels.remove(parcels.size() - 1);
        syncCargoToClient();
        return out;
    }

    private void syncCargoToClient() {
        if (level().isClientSide) return;
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (ItemStack s : parcels) {
            if (!s.isEmpty()) {
                list.add(s.save(level().registryAccess()));
            }
        }
        tag.put("Parcels", list);
        entityData.set(DATA_CARGO, tag);
    }

    private List<ItemStack> decodeCargoTag(CompoundTag tag) {
        List<ItemStack> out = new ArrayList<>();
        ListTag list = tag.getList("Parcels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack s = ItemStack.parseOptional(level().registryAccess(), list.getCompound(i));
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        boolean sneaking = player.isShiftKeyDown();
        if (sneaking && !held.isEmpty()) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            if (ownerUuid == null) {
                ownerUuid = player.getUUID();
            }
            if (sneaking) {
                ItemStack popped = popLastParcel();
                if (popped.isEmpty()) {
                    return InteractionResult.PASS;
                }
                if (!player.getInventory().add(popped)) {
                    player.drop(popped, false);
                }
                level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.7f, 1.1f);
            } else if (held.getItem() instanceof ParcelItem) {
                if (!tryAddParcel(held)) {
                    player.displayClientMessage(Component.translatable("parcelco.msg.placement_rejected"), true);
                    return InteractionResult.FAIL;
                }
                held.shrink(1);
                level().playSound(null, blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.7f, 1.05f);
            } else {
                serverPlayer.openMenu(this, buf -> buf.writeVarInt(getId()));
                ModNetworking.sendCartSync(serverPlayer, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        double gravity = isNoGravity() ? 0.0 : -0.04;
        double mx = motion.x * 0.78;
        double my = motion.y + gravity;
        double mz = motion.z * 0.78;

        if (!level().isClientSide && isFollowingOwner() && ownerUuid != null) {
            Player owner = level().getPlayerByUUID(ownerUuid);
            if (owner != null && owner.isAlive()) {
                double dx = owner.getX() - getX();
                double dz = owner.getZ() - getZ();
                double distSq = dx * dx + dz * dz;
                if (distSq > 4.5 && distSq < 196.0) {
                    double dist = Math.sqrt(distSq);
                    double speed = 0.16;
                    mx = (dx / dist) * speed;
                    mz = (dz / dist) * speed;
                    float targetYaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                    setYRot(targetYaw);
                    if (horizontalCollision && onGround()) {
                        my = 0.36;
                    }
                }
            }
        }

        setDeltaMovement(mx, my, mz);
        move(MoverType.SELF, getDeltaMovement());

        double horizSpeed = Math.hypot(getDeltaMovement().x, getDeltaMovement().z);
        if (horizSpeed > 0.005) {
            wheelSpin += (float) (horizSpeed * 2.5);
        }
    }

    public void dispatch(ServerPlayer player, String targetStationId, boolean parkAtTarget) {
        if (!(level() instanceof ServerLevel sl) || parcels.isEmpty()) {
            return;
        }
        List<ParcelData> carried = new ArrayList<>(parcels.size());
        for (ItemStack s : parcels) {
            if (!s.isEmpty()) {
                carried.add(ParcelItem.getData(s));
            }
        }
        long eta = sl.getServer().overworld().getGameTime() + ParcelConfig.CART_TRANSIT_SECONDS.get() * 20L;
        ParcelWorldData.get(sl.getServer()).queueCartDispatch(new ParcelWorldData.PendingCartDispatch(
                ownerUuid != null ? ownerUuid : player.getUUID(),
                sl.dimension(),
                blockPosition(),
                targetStationId == null ? "" : targetStationId,
                parkAtTarget,
                eta,
                carried
        ));
        sl.playSound(null, blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.8f, 1.15f);
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.4, getZ(), 14, 0.4, 0.25, 0.4, 0.04);
        parcels.clear();
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        hurtHits++;
        if (source.getEntity() instanceof Player p && (p.isShiftKeyDown() || p.getAbilities().instabuild || hurtHits >= 2)) {
            for (ItemStack s : parcels) {
                if (!s.isEmpty()) {
                    Containers.dropItemStack(level(), getX(), getY() + 0.3, getZ(), s);
                }
            }
            parcels.clear();
            if (!p.getAbilities().instabuild) {
                Containers.dropItemStack(level(), getX(), getY() + 0.3, getZ(), new ItemStack(ModItems.PARCEL_CART.get()));
            }
            level().playSound(null, blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.NEUTRAL, 0.8f, 1.0f);
            discard();
            return true;
        }
        level().playSound(null, blockPosition(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.6f, 1.0f);
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("entity.parcelco.parcel_cart");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ParcelCartMenu(containerId, playerInv, this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            ownerUuid = tag.getUUID("Owner");
        }
        setFollowingOwner(tag.getBoolean("Following"));
        parcels.clear();
        ListTag list = tag.getList("Parcels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack s = ItemStack.parseOptional(level().registryAccess(), list.getCompound(i));
            if (!s.isEmpty()) {
                parcels.add(s);
            }
        }
        syncCargoToClient();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerUuid != null) {
            tag.putUUID("Owner", ownerUuid);
        }
        tag.putBoolean("Following", isFollowingOwner());
        ListTag list = new ListTag();
        for (ItemStack s : parcels) {
            if (!s.isEmpty()) {
                list.add(s.save(level().registryAccess()));
            }
        }
        tag.put("Parcels", list);
    }
}
