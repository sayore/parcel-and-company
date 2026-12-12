package com.parcelco.logistics;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes deterministic non-overlapping 3D placement offsets for physical parcels
 * inside a 4-capacity block (Pile, Pallet, Shelter deck) or 8-capacity Parcel Cart.
 */
public final class ParcelSlotLayout {
    public static final int BLOCK_CAPACITY = 4;
    public static final int CART_CAPACITY = 8;

    public record PlacedParcel(int index, ParcelSize size, float centerX, float baseY, float centerZ) {
    }

    private ParcelSlotLayout() {
    }

    public static int totalCapacityUsed(List<ParcelSize> sizes) {
        int sum = 0;
        for (ParcelSize size : sizes) {
            sum += size.capacityCost();
        }
        return sum;
    }

    public static boolean canFit(List<ParcelSize> existing, ParcelSize candidate, int maxCapacity) {
        return totalCapacityUsed(existing) + candidate.capacityCost() <= maxCapacity;
    }

    /**
     * Lays out up to 4 capacity units in a 1x1 block footprint (coordinates in 0..1 space).
     * Quadrants: 0=(0.27,0.27), 1=(0.73,0.27), 2=(0.27,0.73), 3=(0.73,0.73)
     * Medium occupies either left half (x=0.27, z=0.50) or right half (x=0.73, z=0.50).
     * Large occupies center (0.50, 0.50).
     */
    public static List<PlacedParcel> layoutBlock(List<ParcelSize> sizes, float baseY) {
        List<PlacedParcel> result = new ArrayList<>(sizes.size());
        if (sizes.size() == 1) {
            return List.of(new PlacedParcel(0, sizes.getFirst(), 0.5f, baseY, 0.5f));
        }

        // Reserve whole columns for medium parcels before assigning individual corners.
        int mediumCount = (int) sizes.stream().filter(size -> size == ParcelSize.MEDIUM).count();
        int mediumIndex = 0;
        int smallIndex = 0;
        for (int i = 0; i < sizes.size(); i++) {
            ParcelSize size = sizes.get(i);
            switch (size) {
                case LARGE -> result.add(new PlacedParcel(i, size, 0.5f, baseY, 0.5f));
                case MEDIUM -> result.add(new PlacedParcel(i, size, mediumIndex++ == 0 ? 0.27f : 0.73f, baseY, 0.5f));
                case SMALL -> {
                    int slot = smallIndex++;
                    float cx = mediumCount > 0 || slot % 2 == 1 ? 0.73f : 0.27f;
                    float cz = (mediumCount > 0 ? slot == 0 : slot < 2) ? 0.27f : 0.73f;
                    result.add(new PlacedParcel(i, size, cx, baseY, cz));
                }
            }
        }
        return result;
    }

    /**
     * Lays out up to 8 capacity units on the Parcel Cart bed in two stacked layers of 4 units.
     */
    public static List<PlacedParcel> layoutCart(List<ParcelSize> sizes, float deckY) {
        List<ParcelSize> layer1 = new ArrayList<>();
        List<Integer> layer1Idx = new ArrayList<>();
        List<ParcelSize> layer2 = new ArrayList<>();
        List<Integer> layer2Idx = new ArrayList<>();

        int used1 = 0;
        for (int i = 0; i < sizes.size(); i++) {
            ParcelSize s = sizes.get(i);
            if (used1 + s.capacityCost() <= BLOCK_CAPACITY) {
                layer1.add(s);
                layer1Idx.add(i);
                used1 += s.capacityCost();
            } else {
                layer2.add(s);
                layer2Idx.add(i);
            }
        }

        List<PlacedParcel> result = new ArrayList<>(sizes.size());
        float maxH1 = 0.28f;
        for (PlacedParcel p : layoutBlock(layer1, deckY)) {
            maxH1 = Math.max(maxH1, p.size().height());
            result.add(new PlacedParcel(layer1Idx.get(p.index()), p.size(), p.centerX() - 0.5f, p.baseY(), p.centerZ() - 0.5f));
        }
        for (PlacedParcel p : layoutBlock(layer2, deckY + maxH1)) {
            result.add(new PlacedParcel(layer2Idx.get(p.index()), p.size(), p.centerX() - 0.5f, p.baseY(), p.centerZ() - 0.5f));
        }
        return result;
    }

}
