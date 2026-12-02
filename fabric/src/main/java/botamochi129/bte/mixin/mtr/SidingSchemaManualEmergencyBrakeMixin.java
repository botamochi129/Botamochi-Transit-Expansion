package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualEmergencyBrakeAccess;
import org.mtr.core.generated.data.SidingSchema;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.core.serializer.WriterBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SidingSchema.class, remap = false)
public abstract class SidingSchemaManualEmergencyBrakeMixin implements ManualEmergencyBrakeAccess {
    @Shadow protected double deceleration;

    @Unique private double bte$manualEmergencyBrakeDeceleration = 0.000008D;

    @Override
    public double bte$getManualEmergencyBrakeDeceleration() {
        return bte$manualEmergencyBrakeDeceleration;
    }

    @Override
    public void bte$setManualEmergencyBrakeDeceleration(double value) {
        bte$manualEmergencyBrakeDeceleration = Double.isFinite(value) ? Math.max(0.0000005D, Math.min(0.000008D, value)) : 0.000008D;
    }

    @Inject(method = "updateData(Lorg/mtr/core/serializer/ReaderBase;)V", at = @At("TAIL"))
    private void bte$readManualEmergencyBrakeSetting(ReaderBase reader, CallbackInfo ci) {
        double fallback = deceleration > 0 ? deceleration * 2 : 0.000008D;
        bte$setManualEmergencyBrakeDeceleration(reader.getDouble("bteManualEmergencyBrakeDeceleration", fallback));
    }

    @Inject(method = "serializeData(Lorg/mtr/core/serializer/WriterBase;)V", at = @At("TAIL"))
    private void bte$writeManualEmergencyBrakeSetting(WriterBase writer, CallbackInfo ci) {
        writer.writeDouble("bteManualEmergencyBrakeDeceleration", bte$manualEmergencyBrakeDeceleration);
    }
}
