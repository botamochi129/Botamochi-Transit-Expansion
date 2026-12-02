package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualPowerLevelAccess;
import botamochi129.bte.mod.data.ManualReverserAccess;
import org.mtr.core.data.VehicleExtraData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VehicleExtraData.class, remap = false)
public abstract class VehicleExtraDataManualReverserMixin implements ManualPowerLevelAccess {
    @Shadow protected abstract void setPowerLevel(int powerLevel);
    @Unique private int bte$lastSyncedReverserPosition = ManualReverserAccess.BTE_REVERSER_NEUTRAL;
    @Unique private int bte$lastSyncedMotionDirection = 1;

    @Override
    public void bte$setPowerLevel(int powerLevel) {
        setPowerLevel(powerLevel);
    }

    @Inject(method = "copy(I)Lorg/mtr/core/data/VehicleExtraData;", at = @At("RETURN"))
    private void bte$copyManualReverserState(int index, CallbackInfoReturnable<VehicleExtraData> cir) {
        ManualReverserAccess source = (ManualReverserAccess) this;
        ManualReverserAccess copy = (ManualReverserAccess) cir.getReturnValue();
        copy.bte$setReverserPosition(source.bte$getReverserPosition());
        copy.bte$setMotionDirection(source.bte$getMotionDirection());
    }

    @Inject(method = "checkForUpdate()Z", at = @At("RETURN"))
    private void bte$syncManualReverserChanges(CallbackInfoReturnable<Boolean> cir) {
        ManualReverserAccess state = (ManualReverserAccess) this;
        int reverser = state.bte$getReverserPosition();
        int direction = state.bte$getMotionDirection();
        boolean changed = reverser != bte$lastSyncedReverserPosition || direction != bte$lastSyncedMotionDirection;
        bte$lastSyncedReverserPosition = reverser;
        bte$lastSyncedMotionDirection = direction;
        if (changed) cir.setReturnValue(true);
    }
}
