package com.parcelco.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record ParcelData(
        String trackingId,
        ParcelSize size,
        int weightGrams,
        boolean fragile,
        boolean chilled,
        boolean priority,
        boolean damaged,
        boolean sealed,
        String sender,
        String recipient,
        String destinationStationId,
        ParcelZone zone,
        int declaredValue,
        int payoutCredits,
        ParcelStage stage,
        List<ItemStack> contents
) {
    public static final ParcelData EMPTY = new ParcelData(
            "PC-0000", ParcelSize.SMALL, 500,
            false, false, false, false, false,
            "Parcel & Co.", "Empfänger", "", ParcelZone.LINDENBROOK,
            0, 0, ParcelStage.READY_ORDER, List.of()
    );

    public static final Codec<ParcelData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.fieldOf("tracking_id").forGetter(ParcelData::trackingId),
            ParcelSize.CODEC.fieldOf("size").forGetter(ParcelData::size),
            Codec.INT.fieldOf("weight_grams").forGetter(ParcelData::weightGrams),
            Codec.BOOL.optionalFieldOf("fragile", false).forGetter(ParcelData::fragile),
            Codec.BOOL.optionalFieldOf("chilled", false).forGetter(ParcelData::chilled),
            Codec.BOOL.optionalFieldOf("priority", false).forGetter(ParcelData::priority),
            Codec.BOOL.optionalFieldOf("damaged", false).forGetter(ParcelData::damaged),
            Codec.BOOL.optionalFieldOf("sealed", false).forGetter(ParcelData::sealed),
            Codec.STRING.optionalFieldOf("sender", "").forGetter(ParcelData::sender),
            Codec.STRING.optionalFieldOf("recipient", "").forGetter(ParcelData::recipient),
            Codec.STRING.optionalFieldOf("destination_station_id", "").forGetter(ParcelData::destinationStationId),
            ParcelZone.CODEC.optionalFieldOf("zone", ParcelZone.LINDENBROOK).forGetter(ParcelData::zone),
            Codec.INT.optionalFieldOf("declared_value", 0).forGetter(ParcelData::declaredValue),
            Codec.INT.optionalFieldOf("payout_credits", 0).forGetter(ParcelData::payoutCredits),
            ParcelStage.CODEC.optionalFieldOf("stage", ParcelStage.UNPROCESSED).forGetter(ParcelData::stage),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("contents", List.of()).forGetter(ParcelData::contents)
    ).apply(inst, ParcelData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ParcelData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ParcelData decode(RegistryFriendlyByteBuf buf) {
            String trackingId = buf.readUtf(32);
            ParcelSize size = buf.readEnum(ParcelSize.class);
            int weightGrams = buf.readVarInt();
            int flags = buf.readByte() & 0xFF;
            boolean fragile = (flags & 1) != 0;
            boolean chilled = (flags & 2) != 0;
            boolean priority = (flags & 4) != 0;
            boolean damaged = (flags & 8) != 0;
            boolean sealed = (flags & 16) != 0;
            String sender = buf.readUtf(64);
            String recipient = buf.readUtf(64);
            String destinationStationId = buf.readUtf(32);
            ParcelZone zone = buf.readEnum(ParcelZone.class);
            int declaredValue = buf.readVarInt();
            int payoutCredits = buf.readVarInt();
            ParcelStage stage = buf.readEnum(ParcelStage.class);
            int count = buf.readVarInt();
            List<ItemStack> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            return new ParcelData(
                    trackingId, size, weightGrams,
                    fragile, chilled, priority, damaged, sealed,
                    sender, recipient, destinationStationId, zone,
                    declaredValue, payoutCredits, stage, List.copyOf(items)
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ParcelData data) {
            buf.writeUtf(data.trackingId, 32);
            buf.writeEnum(data.size);
            buf.writeVarInt(data.weightGrams);
            int flags = (data.fragile ? 1 : 0)
                    | (data.chilled ? 2 : 0)
                    | (data.priority ? 4 : 0)
                    | (data.damaged ? 8 : 0)
                    | (data.sealed ? 16 : 0);
            buf.writeByte(flags);
            buf.writeUtf(data.sender, 64);
            buf.writeUtf(data.recipient, 64);
            buf.writeUtf(data.destinationStationId, 32);
            buf.writeEnum(data.zone);
            buf.writeVarInt(data.declaredValue);
            buf.writeVarInt(data.payoutCredits);
            buf.writeEnum(data.stage);
            buf.writeVarInt(data.contents.size());
            for (ItemStack stack : data.contents) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
            }
        }
    };

    public ParcelData {
        trackingId = trackingId == null ? "PC-0000" : trackingId;
        size = size == null ? ParcelSize.SMALL : size;
        weightGrams = Math.max(100, weightGrams);
        sender = sender == null ? "" : sender;
        recipient = recipient == null ? "" : recipient;
        destinationStationId = destinationStationId == null ? "" : destinationStationId;
        zone = zone == null ? ParcelZone.LINDENBROOK : zone;
        stage = stage == null ? ParcelStage.UNPROCESSED : stage;
        if (contents == null || contents.isEmpty()) {
            contents = List.of();
        } else {
            List<ItemStack> cleaned = new ArrayList<>();
            for (ItemStack stack : contents) {
                if (stack != null && !stack.isEmpty()) {
                    cleaned.add(stack.copy());
                }
            }
            contents = List.copyOf(cleaned);
        }
    }

    public String weightClassKey() {
        if (weightGrams < 2000) {
            return "parcelco.weight.light";
        }
        if (weightGrams < 6000) {
            return "parcelco.weight.medium";
        }
        return "parcelco.weight.heavy";
    }

    public int weightComparatorSignal() {
        if (weightGrams < 2000) {
            return 3;
        }
        if (weightGrams < 6000) {
            return 8;
        }
        return 14;
    }

    public boolean isServiceParcel() {
        return sealed && stage != ParcelStage.READY_ORDER && stage != ParcelStage.OUTGOING_TRADE;
    }

    public boolean canUnpack() {
        return !sealed && !contents.isEmpty();
    }

    public boolean isReadyForDispatch() {
        return stage == ParcelStage.STAMPED || stage == ParcelStage.OUTGOING_TRADE;
    }

    public int calculateFinalPayout() {
        if (stage == ParcelStage.OUTGOING_TRADE) {
            return Math.max(1, declaredValue);
        }
        if (stage != ParcelStage.STAMPED) {
            return 0;
        }
        int total = Math.max(4, payoutCredits);
        if (priority) {
            total += 8;
        }
        if (fragile) {
            total += 5;
        }
        if (chilled) {
            total += 5;
        }
        if (damaged) {
            total = Math.max(2, total / 2);
        }
        return total;
    }

    public ParcelData withStage(ParcelStage newStage) {
        return new ParcelData(
                trackingId, size, weightGrams,
                fragile, chilled, priority, damaged, sealed,
                sender, recipient, destinationStationId, zone,
                declaredValue, payoutCredits, newStage, contents
        );
    }

    public ParcelData repaired() {
        return new ParcelData(
                trackingId, size, weightGrams,
                fragile, chilled, priority, false, sealed,
                sender, recipient, destinationStationId, zone,
                declaredValue, payoutCredits + 12, stage, contents
        );
    }

    public java.util.Optional<PostalAddress> postalAddress() {
        return PostalAddress.decode(destinationStationId, recipient);
    }

    public ParcelData labeledFor(PostalAddress address) {
        return new ParcelData(trackingId, size, weightGrams, fragile, chilled, priority, damaged, true,
                sender, address.encodedRecipient(), address.encodedCity(), zone, declaredValue, payoutCredits,
                ParcelStage.LABELED, contents);
    }

    public ParcelData packedForMail() {
        return new ParcelData(trackingId, size, weightGrams, fragile, chilled, priority, damaged, true,
                sender, "", "", zone, declaredValue, 0, ParcelStage.UNPROCESSED, contents);
    }

    public ParcelData received() {
        String name = postalAddress().map(PostalAddress::name).orElse(recipient);
        return new ParcelData(trackingId, size, weightGrams, fragile, chilled, priority, damaged, false,
                sender, name, "", zone, declaredValue, 0, ParcelStage.READY_ORDER, contents);
    }

    public List<ItemStack> copyContents() {
        List<ItemStack> out = new ArrayList<>(contents.size());
        for (ItemStack stack : contents) {
            if (!stack.isEmpty()) {
                out.add(stack.copy());
            }
        }
        return out;
    }

    public static String nextTrackingId(RandomSource random) {
        int num = 1000 + random.nextInt(9000);
        char letter = (char) ('A' + random.nextInt(26));
        return "PC-" + num + letter;
    }

    public static ParcelData createOrderParcel(
            RandomSource random,
            ParcelSize size,
            String sender,
            String recipient,
            String destinationStationId,
            int declaredValue,
            List<ItemStack> items
    ) {
        int totalCount = items.stream().mapToInt(ItemStack::getCount).sum();
        int weight = 350 + totalCount * 75 + size.capacityCost() * 400;
        return new ParcelData(
                nextTrackingId(random),
                size,
                weight,
                false, false, false, false, false,
                sender, recipient, destinationStationId, ParcelZone.LINDENBROOK,
                declaredValue, 0, ParcelStage.READY_ORDER, items
        );
    }

    public static ParcelData createCustomerParcel(
            RandomSource random,
            String sender,
            String recipient,
            ParcelZone zone,
            int reputation
    ) {
        int sizeRoll = random.nextInt(10);
        ParcelSize size = sizeRoll < 5 ? ParcelSize.SMALL : (sizeRoll < 8 ? ParcelSize.MEDIUM : ParcelSize.LARGE);
        int weight = switch (size) {
            case SMALL -> 300 + random.nextInt(1700);
            case MEDIUM -> 1800 + random.nextInt(4200);
            case LARGE -> 5500 + random.nextInt(6500);
        };
        boolean fragile = random.nextFloat() < 0.22f;
        boolean chilled = random.nextFloat() < 0.16f;
        boolean priority = random.nextFloat() < (reputation >= 50 ? 0.25f : 0.12f);
        boolean damaged = random.nextFloat() < 0.18f;
        int basePayout = switch (size) {
            case SMALL -> 10 + random.nextInt(7);
            case MEDIUM -> 16 + random.nextInt(9);
            case LARGE -> 24 + random.nextInt(13);
        };
        return new ParcelData(
                nextTrackingId(random),
                size,
                weight,
                fragile, chilled, priority, damaged, true,
                sender, recipient, "", zone,
                basePayout * 2, basePayout, ParcelStage.UNPROCESSED, List.of()
        );
    }

    public static ParcelData createOutgoingParcel(
            RandomSource random,
            String sender,
            String recipient,
            String destinationStationId,
            ParcelZone zone,
            int declaredValue,
            List<ItemStack> items
    ) {
        int totalCount = items.stream().mapToInt(ItemStack::getCount).sum();
        ParcelSize size = ParcelSize.fromItemCount(totalCount, items.size());
        int weight = 400 + totalCount * 65 + size.capacityCost() * 350;
        return new ParcelData(
                nextTrackingId(random),
                size,
                weight,
                false, false, false, false, false,
                sender, recipient, destinationStationId, zone,
                declaredValue, declaredValue, ParcelStage.OUTGOING_TRADE, items
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ParcelData other)) return false;
        if (weightGrams != other.weightGrams
                || fragile != other.fragile
                || chilled != other.chilled
                || priority != other.priority
                || damaged != other.damaged
                || sealed != other.sealed
                || declaredValue != other.declaredValue
                || payoutCredits != other.payoutCredits
                || size != other.size
                || zone != other.zone
                || stage != other.stage
                || !Objects.equals(trackingId, other.trackingId)
                || !Objects.equals(sender, other.sender)
                || !Objects.equals(recipient, other.recipient)
                || !Objects.equals(destinationStationId, other.destinationStationId)) {
            return false;
        }
        if (contents.size() != other.contents.size()) {
            return false;
        }
        for (int i = 0; i < contents.size(); i++) {
            ItemStack a = contents.get(i);
            ItemStack b = other.contents.get(i);
            if (a.getCount() != b.getCount() || !ItemStack.isSameItemSameComponents(a, b)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(
                trackingId, size, weightGrams, fragile, chilled, priority, damaged, sealed,
                sender, recipient, destinationStationId, zone, declaredValue, payoutCredits, stage
        );
        for (ItemStack stack : contents) {
            result = 31 * result + stack.getCount();
            result = 31 * result + ItemStack.hashItemAndComponents(stack);
        }
        return result;
    }
}
