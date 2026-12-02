package botamochi129.bte.mod.data;

/** Small longitudinal physics step used only by manually driven trains. */
public final class ManualVehiclePhysics {
    private static final double GRAVITY_METERS_PER_MILLISECOND_SQUARED = 9.80665E-6D;
    private static final double ROLLING_RESISTANCE_METERS_PER_MILLISECOND_SQUARED = 1.5E-8D;
    private static final double AERODYNAMIC_DRAG_PER_METER_PER_MILLISECOND = 1.0E-10D;
    private static final double MIN_SPEED = 4.0E-6D;

    private ManualVehiclePhysics() {
    }

    /**
     * @param speed current nonnegative MTR speed in meters per millisecond
     * @param motionDirection current physical travel direction (-1 or +1)
     * @param tractionDirection selected reverser direction (-1, 0, or +1)
     * @param powerLevel MTR notch: +1..+7 traction, -1..-7 service brake, -8 EB
     * @param tractionAcceleration MTR consist acceleration in meters per millisecond squared
     * @param serviceDeceleration MTR consist deceleration in meters per millisecond squared
     * @param emergencyDeceleration configured manual EB deceleration in meters per millisecond squared
     * @param grade rise over route distance, positive uphill in the route's forward direction
     * @param elapsedMillis MTR simulator step duration
     */
    public static Step integrate(double speed, int motionDirection, int tractionDirection, int powerLevel,
                                 double tractionAcceleration, double serviceDeceleration, double emergencyDeceleration,
                                 double grade, long elapsedMillis, double maxSpeed) {
        int direction = motionDirection < 0 ? -1 : 1;
        double initialVelocity = Math.max(0, speed) * direction;
        double elapsed = Math.max(0, elapsedMillis);
        if (elapsed == 0) return new Step(Math.abs(initialVelocity), direction, 0);

        double acceleration = -GRAVITY_METERS_PER_MILLISECOND_SQUARED * clamp(grade, -0.5D, 0.5D);
        if (powerLevel > 0 && tractionDirection != 0) {
            acceleration += Math.max(0, tractionAcceleration) * Math.min(powerLevel, 7) / 5D * tractionDirection;
        }

        double brakeDeceleration = 0;
        if (powerLevel <= -8) {
            brakeDeceleration = Math.max(0, emergencyDeceleration);
        } else if (powerLevel < 0) {
            brakeDeceleration = Math.max(0, serviceDeceleration) * Math.min(-powerLevel, 7) / 5D;
        }

        if (Math.abs(initialVelocity) < MIN_SPEED) {
            // At rest, the brake and rolling resistance hold against small net forces.
            if (Math.abs(acceleration) <= brakeDeceleration) {
                acceleration = 0;
            } else {
                acceleration -= Math.copySign(brakeDeceleration, acceleration);
                if (Math.abs(acceleration) <= ROLLING_RESISTANCE_METERS_PER_MILLISECOND_SQUARED) {
                    acceleration = 0;
                } else {
                    acceleration -= Math.copySign(ROLLING_RESISTANCE_METERS_PER_MILLISECOND_SQUARED, acceleration);
                }
            }
        } else {
            double velocitySign = Math.signum(initialVelocity);
            double speedMetersPerSecond = Math.abs(initialVelocity) * 1000D;
            double drag = AERODYNAMIC_DRAG_PER_METER_PER_MILLISECOND * speedMetersPerSecond * speedMetersPerSecond;
            acceleration -= velocitySign * (brakeDeceleration + ROLLING_RESISTANCE_METERS_PER_MILLISECOND_SQUARED + drag);
        }

        double nextVelocity = initialVelocity + acceleration * elapsed;
        double distance;
        // Resolve a direction change at a stop boundary. On the next simulation step, a
        // remaining grade or traction force can start the train in the new direction.
        if (initialVelocity * nextVelocity < 0) {
            double stopTime = Math.min(elapsed, Math.abs(initialVelocity / acceleration));
            distance = initialVelocity * stopTime + 0.5D * acceleration * stopTime * stopTime;
            nextVelocity = 0;
        } else {
            distance = (initialVelocity + nextVelocity) * 0.5D * elapsed;
        }
        double speedLimit = Double.isFinite(maxSpeed) ? Math.max(0, maxSpeed) : Double.MAX_VALUE;
        double limitedVelocity = clamp(nextVelocity, -speedLimit, speedLimit);
        if (limitedVelocity != nextVelocity) {
            distance = (initialVelocity + limitedVelocity) * 0.5D * elapsed;
            nextVelocity = limitedVelocity;
        }

        int nextDirection = Math.abs(nextVelocity) < MIN_SPEED ? direction : nextVelocity < 0 ? -1 : 1;
        return new Step(Math.abs(nextVelocity), nextDirection, distance);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static final class Step {
        public final double speed;
        public final int motionDirection;
        public final double distance;

        private Step(double speed, int motionDirection, double distance) {
            this.speed = speed;
            this.motionDirection = motionDirection;
            this.distance = distance;
        }
    }
}
