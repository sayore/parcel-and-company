package com.parcelco.logistics;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ParcelSlotLayoutTest {
    @Test
    void everySupportedLoadFitsWithoutParcelOverlap() {
        checkLoads(new ArrayList<>(), 0, ParcelSlotLayout.BLOCK_CAPACITY);
        checkLoads(new ArrayList<>(), 0, ParcelSlotLayout.CART_CAPACITY);
    }

    private void checkLoads(List<ParcelSize> load, int used, int capacity) {
        var placed = capacity == ParcelSlotLayout.BLOCK_CAPACITY
                ? ParcelSlotLayout.layoutBlock(load, 0)
                : ParcelSlotLayout.layoutCart(load, 0);
        assertEquals(load.size(), placed.size());

        for (int i = 0; i < placed.size(); i++) {
            var parcel = placed.get(i);
            assertEquals(load.get(parcel.index()), parcel.size());
            for (int j = i + 1; j < placed.size(); j++) {
                var other = placed.get(j);
                boolean adjacentX = Math.abs(parcel.centerX() - other.centerX()) + 0.00001
                        >= (parcel.size().width() + other.size().width()) / 2;
                boolean adjacentZ = Math.abs(parcel.centerZ() - other.centerZ()) + 0.00001
                        >= (parcel.size().depth() + other.size().depth()) / 2;
                boolean stacked = parcel.baseY() + parcel.size().height() <= other.baseY() + 0.00001
                        || other.baseY() + other.size().height() <= parcel.baseY() + 0.00001;
                assertFalse(!adjacentX && !adjacentZ && !stacked, load::toString);
            }
        }

        for (ParcelSize size : ParcelSize.values()) {
            int required = used + size.capacityCost();
            assertEquals(required <= capacity, ParcelSlotLayout.canFit(load, size, capacity));
            if (required <= capacity) {
                load.add(size);
                checkLoads(load, required, capacity);
                load.removeLast();
            }
        }
    }
}
