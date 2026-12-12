package com.parcelco.integration.jei;

import com.parcelco.ParcelCoMod;
import com.parcelco.economy.CatalogEntry;
import com.parcelco.economy.CatalogManager;
import com.parcelco.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@JeiPlugin
public class ParcelJeiPlugin implements IModPlugin {
    public static final ResourceLocation UID = ParcelCoMod.id("jei_plugin");
    public static final RecipeType<CatalogEntry> PARAZON_TYPE =
            RecipeType.create(ParcelCoMod.MOD_ID, "parazon_market", CatalogEntry.class);

    private static IJeiRuntime jeiRuntime;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
    }

    public static String getFilterText() {
        return jeiRuntime != null ? jeiRuntime.getIngredientFilter().getFilterText() : "";
    }

    public static void setFilterText(String text) {
        if (jeiRuntime != null) {
            jeiRuntime.getIngredientFilter().setFilterText(text == null ? "" : text);
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ParazonMarketJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.PARCEL_PHONE.get()), PARAZON_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.PARCEL_PC.get()), PARAZON_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.PARCEL_SHELTER.get()), PARAZON_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.POST_OFFICE_DESK.get()), PARAZON_TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(PARAZON_TYPE, CatalogManager.INSTANCE.getAllEntries());
    }

    private static final class ParazonMarketJeiCategory implements IRecipeCategory<CatalogEntry> {
        private final IDrawable icon;

        private ParazonMarketJeiCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemStack(new ItemStack(ModItems.PARCEL_PHONE.get()));
        }

        @Override
        public RecipeType<CatalogEntry> getRecipeType() {
            return PARAZON_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("emi.category.parcelco.parazon_market");
        }

        @Override
        public int getWidth() {
            return 148;
        }

        @Override
        public int getHeight() {
            return 36;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CatalogEntry entry, IFocusGroup focuses) {
            Item item = BuiltInRegistries.ITEM.get(entry.itemId());
            if (item != Items.AIR) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 4, 9).addItemStack(new ItemStack(item, entry.count()));
            }
        }

        @Override
        public void draw(CatalogEntry entry, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "parazon PRIME • " + entry.buyPrice() + " C", 28, 5, 0xFFCC00);
            String info = "Lager: " + entry.dailyStock() + " | " + entry.deliveryDays() + "T"
                    + (entry.minReputation() > 0 ? " | Rep " + entry.minReputation() : "");
            g.drawString(font, info, 28, 19, 0xD0D8E2);
        }
    }
}
