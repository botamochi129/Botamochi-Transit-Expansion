package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualReverserAccess;
import org.mtr.core.generated.data.VehicleExtraDataSchema;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.core.serializer.WriterBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VehicleExtraDataSchema.class, remap = false)
public abstract class VehicleExtraDataSchemaManualReverserMixin implements ManualReverserAccess {
    @Unique private int bte$reverserPosition = BTE_REVERSER_NEUTRAL;
    @Unique private int bte$motionDirection = 1;

    @Override
    public int bte$getReverserPosition() {
        return bte$reverserPosition;
    }

    @Override
    public void bte$setReverserPosition(int position) {
        bte$reverserPosition = position >= BTE_REVERSER_CUT && position <= BTE_REVERSER_REVERSE ? position : BTE_REVERSER_NEUTRAL;
    }

    @Override
    public int bte$getMotionDirection() {
        return bte$motionDirection;
    }

    @Override
    public void bte$setMotionDirection(int direction) {
        bte$motionDirection = direction < 0 ? -1 : 1;
    }

    @Inject(method = "updateData(Lorg/mtr/core/serializer/ReaderBase;)V", at = @At("TAIL"))
    private void bte$readManualReverserState(ReaderBase reader, CallbackInfo ci) {
        bte$setReverserPosition(reader.getInt("bteReverserPosition", BTE_REVERSER_NEUTRAL));
        bte$setMotionDirection(reader.getInt("bteMotionDirection", 1));
    }

    @Inject(method = "serializeData(Lorg/mtr/core/serializer/WriterBase;)V", at = @At("TAIL"))
    private void bte$writeManualReverserState(WriterBase writer, CallbackInfo ci) {
        writer.writeInt("bteReverserPosition", bte$reverserPosition);
        writer.writeInt("bteMotionDirection", bte$motionDirection);
    }
}
