package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.VehicleManualMotionAccess;
import org.mtr.core.generated.data.VehicleSchema;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = VehicleSchema.class, remap = false)
public interface VehicleSchemaManualMotionMixin extends VehicleManualMotionAccess {
    @Override
    @Accessor("railProgress")
    double bte$getRailProgress();

    @Override
    @Accessor("railProgress")
    void bte$setRailProgress(double value);

    @Override
    @Accessor("speed")
    double bte$getSpeed();

    @Override
    @Accessor("speed")
    void bte$setSpeed(double value);
}
