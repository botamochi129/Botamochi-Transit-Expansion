package botamochi129.bte.mixin.mtr;

import botamochi129.bte.mod.data.ManualPowerLevelAccess;
import botamochi129.bte.mod.data.ManualReverserAccess;
import botamochi129.bte.mod.data.ManualEmergencyBrakeAccess;
import botamochi129.bte.mod.data.ManualVehiclePhysics;
import botamochi129.bte.mod.data.VehicleManualMotionAccess;
import org.mtr.core.data.Data;
import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;
import org.mtr.core.data.Siding;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleExtraData;
import org.mtr.core.data.VehiclePosition;
import org.mtr.core.tool.Utilities;
import org.mtr.core.tool.Vector;
import org.mtr.libraries.it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Vehicle.class, remap = false)
public abstract class VehicleManualReverserMixin {
    @Shadow @Final public VehicleExtraData vehicleExtraData;
    @Shadow @Final private boolean isClientside;
    @Shadow @Final private Siding siding;

    @Unique private double bte$reverseBlockDistance = -1;
    @Unique private double bte$initialManualSpeed;
    @Unique private double bte$initialManualProgress;
    @Unique private long bte$elapsedMillis;
    @Unique private ObjectArrayList<Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>>> bte$vehiclePositions;

    @Inject(method = "simulateMoving(JLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;I)V", at = @At("HEAD"))
    private void bte$captureManualPhysicsState(long elapsedMillis, ObjectArrayList<?> vehiclePositions, int pathIndex, CallbackInfo ci) {
        bte$elapsedMillis = elapsedMillis;
        bte$vehiclePositions = (ObjectArrayList<Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>>>) (Object) vehiclePositions;
        if (vehicleExtraData.getIsCurrentlyManual()) {
            VehicleManualMotionAccess motion = (VehicleManualMotionAccess) (Object) this;
            bte$initialManualSpeed = motion.bte$getSpeed();
            bte$initialManualProgress = motion.bte$getRailProgress();
        }
    }

    @Invoker("railBlockedDistance")
    abstract double bte$callForwardRailBlockedDistance(int pathIndex, double progress, double stoppingDistance,
            ObjectArrayList<Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>>> vehiclePositions,
            boolean reserveSignals, boolean checkSignals);

    @Invoker("getBlockedBounds")
    private static DoubleDoubleImmutablePair bte$getBlockedBounds(PathData pathData, double start, double end) {
        throw new AssertionError();
    }

    @Inject(method = "updateRidingEntities(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;)V", at = @At("TAIL"))
    private void bte$enforceReverserInterlocks(ObjectArrayList<?> ridingEntities, CallbackInfo ci) {
        if (isClientside || !vehicleExtraData.getIsCurrentlyManual()) return;
        ManualReverserAccess reverser = (ManualReverserAccess) (Object) vehicleExtraData;
        ManualPowerLevelAccess power = (ManualPowerLevelAccess) (Object) vehicleExtraData;
        int position = reverser.bte$getReverserPosition();
        int powerLevel = vehicleExtraData.getPowerLevel();

        if (position == ManualReverserAccess.BTE_REVERSER_CUT) {
            power.bte$setPowerLevel(-8);
            return;
        }
        if (position == ManualReverserAccess.BTE_REVERSER_NEUTRAL) {
            if (powerLevel > 0) power.bte$setPowerLevel(0);
            return;
        }

        int requestedDirection = position == ManualReverserAccess.BTE_REVERSER_REVERSE ? -1 : 1;
        // Selected traction direction and physical motion are independent. The physics step
        // changes velocity gradually instead of flipping the train's direction immediately.
    }

    @Redirect(
            method = "simulateMoving(JLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;I)V",
            at = @At(value = "INVOKE", target = "Lorg/mtr/core/data/Vehicle;railBlockedDistance(IDDLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;ZZ)D", ordinal = 0),
            require = 1
    )
    private double bte$checkReverseObstructions(Vehicle vehicle, int pathIndex, double progress, double stoppingDistance,
            ObjectArrayList<Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>>> vehiclePositions,
            boolean reserveSignals, boolean checkSignals) {
        ManualReverserAccess reverser = (ManualReverserAccess) (Object) vehicleExtraData;
        if (!vehicleExtraData.getIsCurrentlyManual() || reverser.bte$getMotionDirection() >= 0) {
            return bte$callForwardRailBlockedDistance(pathIndex, progress, stoppingDistance, vehiclePositions, reserveSignals, checkSignals);
        }

        double stoppingSpace = vehicle.getTransportMode().stoppingSpace;
        double ebDeceleration = bte$getManualEmergencyBrakeDeceleration();
        double currentSpeed = ((VehicleManualMotionAccess) (Object) vehicle).bte$getSpeed();
        double ebStoppingDistance = ebDeceleration > 0 ? 0.5D * currentSpeed * currentSpeed / ebDeceleration * 1.2D : stoppingDistance;
        double reverseStoppingDistance = Math.max(stoppingDistance, ebStoppingDistance);
        double distance = bte$findReverseObstruction(progress, reverseStoppingDistance + stoppingSpace, vehiclePositions);
        bte$reverseBlockDistance = distance;
        if (distance >= 0 && distance <= reverseStoppingDistance + stoppingSpace) {
            ((ManualPowerLevelAccess) (Object) vehicleExtraData).bte$setPowerLevel(-8);
        }
        // The MTR forward-only stopping-point branch cannot represent a stop behind the train head.
        // Reverse braking is applied directly above and the progress write below enforces the exact bound.
        return -1;
    }

    @Redirect(
            method = "simulateMoving(JLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;I)V",
            at = @At(value = "FIELD", target = "Lorg/mtr/core/data/Vehicle;railProgress:D", opcode = org.objectweb.asm.Opcodes.PUTFIELD, ordinal = 0),
            require = 1
    )
    private void bte$integrateManualDirection(Vehicle vehicle, double forwardProgress) {
        ManualReverserAccess reverser = (ManualReverserAccess) (Object) vehicleExtraData;
        VehicleManualMotionAccess motion = (VehicleManualMotionAccess) (Object) vehicle;
        if (!vehicleExtraData.getIsCurrentlyManual()) {
            reverser.bte$setMotionDirection(1);
            motion.bte$setRailProgress(forwardProgress);
            bte$reverseBlockDistance = -1;
            return;
        }

        double railProgress = bte$initialManualProgress;
        int position = reverser.bte$getReverserPosition();
        int tractionDirection = position == ManualReverserAccess.BTE_REVERSER_FORWARD ? 1
                : position == ManualReverserAccess.BTE_REVERSER_REVERSE ? -1 : 0;
        int powerLevel = vehicleExtraData.getPowerLevel();
        double grade = bte$getConsistGrade(railProgress, vehicleExtraData.getTotalVehicleLength());
        double serviceDeceleration = vehicleExtraData.getDeceleration();
        ManualVehiclePhysics.Step step = ManualVehiclePhysics.integrate(
                bte$initialManualSpeed,
                reverser.bte$getMotionDirection(),
                tractionDirection,
                powerLevel,
                vehicleExtraData.getAcceleration(),
                serviceDeceleration,
                bte$getManualEmergencyBrakeDeceleration(),
                grade,
                bte$elapsedMillis,
                vehicleExtraData.getMaxManualSpeed()
        );

        double stoppingSpace = vehicle.getTransportMode().stoppingSpace;
        if (step.distance < 0 && bte$reverseBlockDistance < 0) {
            double ebDeceleration = bte$getManualEmergencyBrakeDeceleration();
            double ebStoppingDistance = ebDeceleration > 0 ? 0.5D * step.speed * step.speed / ebDeceleration * 1.2D : stoppingSpace;
            double reverseObstacle = bte$findReverseObstruction(railProgress, Math.abs(step.distance) + ebStoppingDistance + stoppingSpace, bte$vehiclePositions);
            bte$reverseBlockDistance = reverseObstacle;
            if (reverseObstacle >= 0 && reverseObstacle <= ebStoppingDistance + stoppingSpace) {
                powerLevel = -8;
                ((ManualPowerLevelAccess) (Object) vehicleExtraData).bte$setPowerLevel(powerLevel);
                step = ManualVehiclePhysics.integrate(
                        bte$initialManualSpeed,
                        reverser.bte$getMotionDirection(),
                        tractionDirection,
                        powerLevel,
                        vehicleExtraData.getAcceleration(),
                        serviceDeceleration,
                        ebDeceleration,
                        grade,
                        bte$elapsedMillis,
                        vehicleExtraData.getMaxManualSpeed()
                );
            }
        }

        double movement = step.distance;
        double totalLength = vehicleExtraData.getTotalVehicleLength();
        if (movement < 0) {
            // railProgress denotes the forward-oriented head; while backing, the consist's tail leads.
            if (bte$reverseBlockDistance >= 0) {
                double allowedReverseDistance = Math.max(0, bte$reverseBlockDistance - stoppingSpace);
                movement = Math.max(movement, -allowedReverseDistance);
            }
            movement = Math.max(movement, -Math.max(0, railProgress - totalLength));
        } else if (movement > 0) {
            double stoppingPoint = vehicleExtraData.getStoppingPoint();
            if (Double.isFinite(stoppingPoint) && stoppingPoint >= railProgress && railProgress + movement > stoppingPoint) {
                movement = stoppingPoint - railProgress;
            }
        }

        boolean blocked = Math.abs(movement) + 1.0E-9D < Math.abs(step.distance);
        motion.bte$setRailProgress(railProgress + movement);
        motion.bte$setSpeed(blocked ? 0 : step.speed);
        if (!blocked && step.speed > 0) {
            reverser.bte$setMotionDirection(step.motionDirection);
        }
        if (blocked) {
            ((ManualPowerLevelAccess) (Object) vehicleExtraData).bte$setPowerLevel(-8);
        }
        bte$reverseBlockDistance = -1;
    }

    @Unique
    private double bte$getConsistGrade(double headProgress, double trainLength) {
        ObjectImmutableList<PathData> path = vehicleExtraData.immutablePath;
        if (path == null || path.isEmpty() || trainLength <= 0) return 0;
        double tailProgress = Math.max(0, headProgress - trainLength);
        double span = headProgress - tailProgress;
        if (span <= 1.0E-6D) return 0;
        double tailY = bte$getPathHeight(path, tailProgress);
        double headY = bte$getPathHeight(path, headProgress);
        if (!Double.isFinite(tailY) || !Double.isFinite(headY)) return 0;
        return (headY - tailY) / span;
    }

    @Unique
    private double bte$getPathHeight(ObjectImmutableList<PathData> path, double progress) {
        int pathIndex = Utilities.getIndexFromConditionalList(path, progress);
        if (pathIndex < 0 || pathIndex >= path.size()) return Double.NaN;
        PathData pathData = path.get(pathIndex);
        double localDistance = Math.max(0, Math.min(pathData.getRailLength(), progress - pathData.getStartDistance()));
        Vector position = pathData.getPosition(localDistance);
        return position == null ? Double.NaN : position.y;
    }

    @Unique
    private double bte$findReverseObstruction(double headProgress, double lookAhead,
            ObjectArrayList<Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>>> vehiclePositions) {
        double trainLength = vehicleExtraData.getTotalVehicleLength();
        double tailProgress = headProgress - trainLength;
        if (tailProgress <= 0) return Math.max(0, tailProgress);

        ObjectImmutableList<PathData> path = vehicleExtraData.immutablePath;
        if (path == null || path.isEmpty()) return tailProgress;
        int pathIndex = org.mtr.core.tool.Utilities.getIndexFromConditionalList(path, tailProgress);
        if (pathIndex < 0) return tailProgress;

        double searchStart = Math.max(0, tailProgress - lookAhead);
        double closestDistance = Double.POSITIVE_INFINITY;
        for (int index = pathIndex; index >= 0; index--) {
            PathData pathData = path.get(index);
            if (pathData.getEndDistance() < searchStart) break;
            double segmentStart = Math.max(searchStart, pathData.getStartDistance());
            double segmentEnd = Math.min(tailProgress, pathData.getEndDistance());
            if (segmentStart > segmentEnd) continue;

            // A reverse movement has no MTR reservation direction. Stop before crossing a signaled path segment.
            if (!pathData.getSignalColors().isEmpty()) {
                double boundary = index == pathIndex ? pathData.getStartDistance() : pathData.getEndDistance();
                double signalDistance = tailProgress - boundary;
                if (signalDistance >= 0) closestDistance = Math.min(closestDistance, signalDistance);
            }

            if (vehiclePositions == null) continue;
            DoubleDoubleImmutablePair bounds = bte$getBlockedBounds(pathData, segmentStart, segmentEnd);
            for (int mapIndex = 0; mapIndex < vehiclePositions.size(); mapIndex++) {
                Object2ObjectAVLTreeMap<Position, Object2ObjectAVLTreeMap<Position, VehiclePosition>> map = vehiclePositions.get(mapIndex);
                VehiclePosition position = Data.tryGet(map, pathData.getOrderedPosition1(), pathData.getOrderedPosition2());
                if (position == null) continue;
                double overlap = position.getClosestOverlap(bounds.leftDouble(), bounds.rightDouble(), !pathData.reversePositions, ((Vehicle) (Object) this).getId());
                if (overlap < 0) continue;
                double distanceToPathStart = Math.max(0, tailProgress - segmentEnd);
                closestDistance = Math.min(closestDistance, distanceToPathStart + overlap);
            }
        }

        // The route start is a hard boundary; never allow the leading end to leave the path.
        closestDistance = Math.min(closestDistance, tailProgress);
        return Double.isFinite(closestDistance) ? closestDistance : -1;
    }

    @Unique
    private double bte$getManualEmergencyBrakeDeceleration() {
        if ((Object) siding instanceof ManualEmergencyBrakeAccess access) {
            return access.bte$getManualEmergencyBrakeDeceleration();
        }
        return vehicleExtraData.getDeceleration() * 2;
    }

}
