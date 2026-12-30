package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.FluidChemicalToChemicalUpgradeData;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToChemicalFactory;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.TwoInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler.FluidChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache.CheckRecipeType;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.FluidChemical;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraWashingFactory
   extends TileEntityExtraChemicalToChemicalFactory<FluidChemicalToChemicalRecipe, AdvancedFactoryType>
   implements IHasDumpButton,
   FluidChemicalRecipeLookupHandler<FluidChemicalToChemicalRecipe> {
   protected static final CheckRecipeType<FluidStack, ChemicalStack, FluidChemicalToChemicalRecipe, ChemicalStack> OUTPUT_CHECK = (recipe, fluidInput, chemicalInput, output) -> output.isEmpty()
         || ChemicalStack.isSameChemical(recipe.getOutput(fluidInput, chemicalInput), output);
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_ENERGY_REDUCED_RATE,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   public BasicFluidTank fluidTank;
   private final IInputHandler<FluidStack> fluidInputHandler;
   FluidInventorySlot fluidSlot;
   OutputInventorySlot fluidOutputSlot;

   public TileEntityExtraWashingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
      if (itemConfig != null) {
         itemConfig.addSlotInfo(DataType.INPUT, new InventorySlotInfo(true, false, new IInventorySlot[]{this.fluidSlot}));
         itemConfig.addSlotInfo(DataType.OUTPUT, new InventorySlotInfo(false, true, new IInventorySlot[]{this.fluidOutputSlot}));
         itemConfig.addSlotInfo(DataType.INPUT_OUTPUT, new InventorySlotInfo(true, true, new IInventorySlot[]{this.fluidSlot, this.fluidOutputSlot}));
      }

      ConfigInfo config = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (config != null) {
         config.addSlotInfo(DataType.INPUT, new ChemicalSlotInfo(true, false, this.inputChemicalTanks));
         List<IChemicalTank> ioTank = this.outputChemicalTanks;
         ioTank.addAll(this.inputChemicalTanks);
         config.addSlotInfo(DataType.INPUT_OUTPUT, new ChemicalSlotInfo(true, true, ioTank));
      }

      this.configComponent.setupInputConfig(TransmissionType.FLUID, this.fluidTank);
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent
         .setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL})
         .setCanTankEject(tank -> !this.inputChemicalTanks.contains(tank));
      this.fluidInputHandler = InputHelper.getInputHandler(this.fluidTank, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   }

   @NotNull
   protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
      FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
      builder.addTank(this.fluidTank = BasicFluidTank.input(2560000 * this.tier.processes, this::containsRecipeA, this.markAllMonitorsChanged(listener)));
      return builder.build();
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      int containerSlotX = 214 + 38 * (this.tier.ordinal() + 1);
      builder.addSlot(this.fluidSlot = FluidInventorySlot.fill(this.fluidTank, listener, containerSlotX, 71));
      builder.addSlot(this.fluidOutputSlot = OutputInventorySlot.at(listener, containerSlotX, 102));
      this.fluidSlot.setSlotOverlay(SlotOverlay.MINUS);
   }

   public BasicFluidTank getFluidTankBar() {
      return this.fluidTank;
   }

   @Override
   public boolean hasExtraResourceBar() {
      return true;
   }

   @Override
   protected void handleSecondaryFuel() {
      this.fluidSlot.fillTank(this.fluidOutputSlot);
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<FluidChemicalToChemicalRecipe> cached, @NotNull ChemicalStack stack) {
      if (cached == null) {
         return false;
      } else {
         FluidChemicalToChemicalRecipe cachedRecipe = (FluidChemicalToChemicalRecipe)cached.getRecipe();
         return cachedRecipe.getChemicalInput().testType(stack)
            && (this.fluidTank.isEmpty() || cachedRecipe.getFluidInput().testType(this.fluidTank.getFluid()));
      }
   }

   @Nullable
   protected FluidChemicalToChemicalRecipe findRecipe(int process, @NotNull ChemicalStack fallbackInput, @NotNull IChemicalTank outputSlot) {
      return (FluidChemicalToChemicalRecipe)((FluidChemical)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(this.level, this.fluidTank.getFluid(), fallbackInput, outputSlot.getStack(), OUTPUT_CHECK);
   }

   @Override
   public boolean isChemicalValidForTank(@NotNull ChemicalStack stack) {
      return this.containsRecipeAB(this.fluidTank.getFluid(), stack);
   }

   @Override
   public boolean isValidInputChemical(@NotNull ChemicalStack stack) {
      return this.containsRecipeB(stack);
   }

   protected int getNeededInput(FluidChemicalToChemicalRecipe recipe, ChemicalStack inputStack) {
      return MathUtils.clampToInt(recipe.getChemicalInput().getNeededAmount(inputStack));
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, FluidChemicalToChemicalRecipe, FluidChemical<FluidChemicalToChemicalRecipe>> getRecipeType() {
      return MekanismRecipeType.WASHING;
   }

   @Nullable
   public IRecipeViewerRecipeType<FluidChemicalToChemicalRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.WASHING;
   }

   @Nullable
   public FluidChemicalToChemicalRecipe getRecipe(int cacheIndex) {
      return (FluidChemicalToChemicalRecipe)this.findFirstRecipe(this.fluidInputHandler, this.chemicalInputHandlers[cacheIndex]);
   }

   @NotNull
   public CachedRecipe<FluidChemicalToChemicalRecipe> createNewCachedRecipe(@NotNull FluidChemicalToChemicalRecipe recipe, int cacheIndex) {
      return TwoInputCachedRecipe.fluidChemicalToChemical(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.fluidInputHandler,
            this.chemicalInputHandlers[cacheIndex],
            this.chemicalOutputHandlers[cacheIndex]
         )
         .setErrorsChanged(errors -> this.errorTracker.onErrorsChanged(errors, cacheIndex))
         .setCanHolderFunction(this::canFunction)
         .setActive(active -> this.setActiveState(active, cacheIndex))
         .setEnergyRequirements(this.energyContainer::getEnergyPerTick, this.energyContainer)
         .setBaselineMaxOperations(() -> this.baselineMaxOperations)
         .setOnFinish(this::markForSave);
   }

   @Override
   public void recalculateUpgrades(Upgrade upgrade) {
      super.recalculateUpgrades(upgrade);
      if (upgrade == Upgrade.SPEED) {
         this.baselineMaxOperations = (int)Math.pow(2.0, (double)this.upgradeComponent.getUpgrades(Upgrade.SPEED));
      }
   }

   @NotNull
   @Override
   public List<Component> getInfo(@NotNull Upgrade upgrade) {
      return upgrade == Upgrade.SPEED ? UpgradeUtils.getExpScaledInfo(this, upgrade) : super.getInfo(upgrade);
   }

   @Override
   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof FluidChemicalToChemicalUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.fluidTank.deserializeNBT(provider, data.inputTank.serializeNBT(provider));
         this.fluidSlot.deserializeNBT(provider, data.fluidInputSlot.serializeNBT(provider));
         this.fluidOutputSlot.deserializeNBT(provider, data.fluidOutputSlot.serializeNBT(provider));
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @Nullable
   public IUpgradeData getUpgradeData(Provider provider) {
      return new FluidChemicalToChemicalUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         null,
         this.energySlot,
         this.fluidSlot,
         this.fluidOutputSlot,
         this.inputChemicalTanks,
         this.fluidTank,
         this.outputChemicalTanks,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.fluidTank.setStack(FluidStack.EMPTY);
   }
}
