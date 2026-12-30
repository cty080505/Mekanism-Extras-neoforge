package com.jerry.mekextras.client.recipe_viewer.emi;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import java.util.List;
import net.minecraft.world.level.ItemLike;

public interface ExtraEmiWorkstations {
   void register(EmiRegistry var1, EmiRecipeCategory var2, List<ItemLike> var3);
}
