package com.jerry.mekextras.common.capabilities.heat;

import java.util.function.DoubleSupplier;
import mekanism.api.IContentsListener;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.common.capabilities.heat.BasicHeatCapacitor;
import org.jetbrains.annotations.Nullable;

@NothingNullByDefault
public class ExtraVariableHeatCapacitor extends BasicHeatCapacitor {
   private final DoubleSupplier conductionCoefficientSupplier;
   private final DoubleSupplier insulationCoefficientSupplier;

   public static ExtraVariableHeatCapacitor create(double heatCapacity, @Nullable DoubleSupplier ambientTempSupplier, @Nullable IContentsListener listener) {
      return create(heatCapacity, () -> 1.0, () -> 0.0, ambientTempSupplier, listener);
   }

   public static ExtraVariableHeatCapacitor create(
      double heatCapacity,
      DoubleSupplier conductionCoefficient1,
      DoubleSupplier insulationCoefficient1,
      @Nullable DoubleSupplier ambientTempSupplier,
      @Nullable IContentsListener listener
   ) {
      return new ExtraVariableHeatCapacitor(heatCapacity, conductionCoefficient1, insulationCoefficient1, ambientTempSupplier, listener);
   }

   public static ExtraVariableHeatCapacitor create(
      double heatCapacity,
      double conductionCoefficient,
      double insulationCoefficient,
      @Nullable DoubleSupplier ambientTempSupplier,
      @Nullable IContentsListener listener
   ) {
      return new ExtraVariableHeatCapacitor(heatCapacity, conductionCoefficient, insulationCoefficient, ambientTempSupplier, listener);
   }

   protected ExtraVariableHeatCapacitor(
      double heatCapacity,
      DoubleSupplier conductionCoefficient,
      DoubleSupplier insulationCoefficient,
      @Nullable DoubleSupplier ambientTempSupplier,
      @Nullable IContentsListener listener
   ) {
      super(heatCapacity, conductionCoefficient.getAsDouble(), insulationCoefficient.getAsDouble(), ambientTempSupplier, listener);
      this.conductionCoefficientSupplier = conductionCoefficient;
      this.insulationCoefficientSupplier = insulationCoefficient;
   }

   protected ExtraVariableHeatCapacitor(
      double heatCapacity,
      double conductionCoefficient,
      double insulationCoefficient,
      @Nullable DoubleSupplier ambientTempSupplier,
      @Nullable IContentsListener listener
   ) {
      super(heatCapacity, conductionCoefficient, insulationCoefficient, ambientTempSupplier, listener);
      this.conductionCoefficientSupplier = () -> conductionCoefficient;
      this.insulationCoefficientSupplier = () -> insulationCoefficient;
   }

   public double getInverseConduction() {
      return Math.max(1.0, this.conductionCoefficientSupplier.getAsDouble());
   }

   public double getInverseInsulation() {
      return this.insulationCoefficientSupplier.getAsDouble();
   }
}
