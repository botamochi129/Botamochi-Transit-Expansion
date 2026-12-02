package botamochi129.bte.mod.data;

/** Access to the manual-only emergency-brake setting stored with an MTR siding. */
public interface ManualEmergencyBrakeAccess {
    double bte$getManualEmergencyBrakeDeceleration();

    void bte$setManualEmergencyBrakeDeceleration(double value);
}
