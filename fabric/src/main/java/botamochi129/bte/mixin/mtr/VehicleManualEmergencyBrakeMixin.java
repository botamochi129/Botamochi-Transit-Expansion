package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualEmergencyBrakeAccess;
import org.mtr.core.data.Siding;
import org.mtr.core.data.Vehicle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = Vehicle.class, remap = false)
public abstract class VehicleManualEmergencyBrakeMixin {
    @Shadow private Siding siding;
    @Shadow private boolean isCurrentlyManual() { throw new AssertionError(); }

    /** MTR 4.0.5 uses 4.0E-5 for the instant-like EB branch. Change it only in manual mode. */
    @ModifyConstant(
            method = "simulateMoving(JLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;I)V",
            constant = @org.spongepowered.asm.mixin.injection.Constant(doubleValue = -4.0E-5D),
            require = 1
    )
    private double bte$useGarageManualEmergencyBrakeSetting(double original) {
        if (!isCurrentlyManual() || !((Object) siding instanceof ManualEmergencyBrakeAccess access)) return original;
        return -access.bte$getManualEmergencyBrakeDeceleration();
    }
}
