package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualEmergencyBrakeAccess;
import org.mtr.core.data.Siding;
import org.mtr.core.data.SavedRailBase;
import org.mtr.mod.screen.SidingScreen;
import org.mtr.mod.screen.SavedRailScreenBase;
import org.mtr.mod.screen.WidgetShorterSlider;
import org.mtr.core.data.Depot;
import org.mtr.core.data.TransportMode;
import org.mtr.mapping.holder.ClickableWidget;
import org.mtr.mapping.mapper.ScreenExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SidingScreen.class, remap = false)
public abstract class SidingScreenManualEmergencyBrakeMixin extends SavedRailScreenBase<Siding, Depot> {
    @Unique private WidgetShorterSlider bte$manualEmergencyBrakeSlider;

    protected SidingScreenManualEmergencyBrakeMixin() {
        super(null, (TransportMode) null, (ScreenExtension) null);
    }

    @Inject(method = "init2()V", at = @At("TAIL"))
    private void bte$addManualEmergencyBrakeSlider(CallbackInfo ci) {
        Siding siding = bte$getSiding();
        if (!((Object) siding instanceof ManualEmergencyBrakeAccess access)) return;
        int sliderWidth = Math.min(200, getWidthMapped() - 24);
        int x = (getWidthMapped() - sliderWidth) / 2;
        // MTR places its final siding controls at y=238; continue below that row.
        // Anchoring to the screen bottom placed this slider too high on taller GUI scales.
        int y = 248;
        bte$manualEmergencyBrakeSlider = new WidgetShorterSlider(x, y, sliderWidth, 75, 5,
                value -> "手動EB減速度: " + String.format(java.util.Locale.ROOT, "%.1f", 0.5D + value * 0.1D) + " m/s²",
                value -> {});
        // Match MTR's compact dwell-time sliders so the additional row stays inside the screen.
        bte$manualEmergencyBrakeSlider.setHeight(10);
        int value = (int) Math.round((access.bte$getManualEmergencyBrakeDeceleration() * 1_000_000D - 0.5D) * 10D);
        bte$manualEmergencyBrakeSlider.setValue(Math.max(0, Math.min(75, value)));
        addChild(new ClickableWidget(bte$manualEmergencyBrakeSlider));
    }

    @Inject(method = "onClose2()V", at = @At("HEAD"))
    private void bte$saveManualEmergencyBrakeSlider(CallbackInfo ci) {
        Siding siding = bte$getSiding();
        if (bte$manualEmergencyBrakeSlider != null && (Object) siding instanceof ManualEmergencyBrakeAccess access) {
            access.bte$setManualEmergencyBrakeDeceleration((0.5D + bte$manualEmergencyBrakeSlider.getIntValue() * 0.1D) / 1_000_000D);
        }
    }

    @Unique
    private Siding bte$getSiding() {
        SavedRailBase<?, ?> savedRail = ((SavedRailScreenBaseAccessorMixin) this).bte$getSavedRailBase();
        return savedRail instanceof Siding siding ? siding : null;
    }
}
