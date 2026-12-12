package com.parcelco.integration.emi;

import com.parcelco.ParcelCoMod;
import com.parcelco.economy.CatalogEntry;
import com.parcelco.economy.CatalogManager;
import com.parcelco.registry.ModItems;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

@EmiEntrypoint
public class ParcelEmiPlugin implements EmiPlugin {
    public static final ResourceLocation CATEGORY_ID = ParcelCoMod.id("parazon_market");
    public static EmiRecipeCategory PARAZON_CATEGORY;

    @Override
    public void register(EmiRegistry registry) {
        PARAZON_CATEGORY = new EmiRecipeCategory(CATEGORY_ID, EmiStack.of(ModItems.PARCEL_PHONE.get()));
        registry.addCategory(PARAZON_CATEGORY);
        registry.addWorkstation(PARAZON_CATEGORY, EmiStack.of(ModItems.PARCEL_PHONE.get()));
        registry.addWorkstation(PARAZON_CATEGORY, EmiStack.of(ModItems.PARCEL_PC.get()));
        registry.addWorkstation(PARAZON_CATEGORY, EmiStack.of(ModItems.PARCEL_SHELTER.get()));
        registry.addWorkstation(PARAZON_CATEGORY, EmiStack.of(ModItems.POST_OFFICE_DESK.get()));

        registry.addDeferredRecipes(consumer -> {
            for (CatalogEntry entry : CatalogManager.INSTANCE.getAllEntries()) {
                Item item = BuiltInRegistries.ITEM.get(entry.itemId());
                if (item != Items.AIR) {
                    consumer.accept(new ParazonMarketEmiRecipe(entry, new ItemStack(item, entry.count())));
                }
            }
        });
    }

    private static final class ParazonMarketEmiRecipe extends BasicEmiRecipe {
        private final CatalogEntry entry;

        private ParazonMarketEmiRecipe(CatalogEntry entry, ItemStack outputStack) {
            super(PARAZON_CATEGORY, ParcelCoMod.id("parazon/" + entry.id()), 148, 36);
            this.entry = entry;
            this.inputs = List.of();
            this.outputs = List.of(EmiStack.of(outputStack));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(outputs.get(0), 4, 9).recipeContext(this);
            widgets.addText(Component.literal("parazon PRIME • " + entry.buyPrice() + " C"), 28, 5, 0xFFCC00, true);
            String info = "Lager: " + entry.dailyStock() + " | " + entry.deliveryDays() + "T"
                    + (entry.minReputation() > 0 ? " | Rep " + entry.minReputation() : "");
            widgets.addText(Component.literal(info), 28, 19, 0xD0D8E2, true);
        }
    }
}
