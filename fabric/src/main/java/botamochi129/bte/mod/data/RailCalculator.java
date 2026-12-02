package botamochi129.bte.mod.data;

import java.util.List;
import java.util.ArrayList;

public class RailCalculator {
    public static final double PRECISION = 1e-3;

    public static class Vec2 {
        public final double x, z;

        public Vec2(double x, double z) {
            this.x = x;
            this.z = z;
        }

        public Vec2 add(Vec2 other) {
            return new Vec2(x + other.x, z + other.z);
        }

        public Vec2 sub(Vec2 other) {
            return new Vec2(x - other.x, z - other.z);
        }

        public Vec2 rotateDeg(double angle) {
            return rotateRad(Math.toRadians(angle));
        }

        public Vec2 rotateRad(double angle) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            return new Vec2(x * cos - z * sin, x * sin + z * cos);
        }

        public double length() {
            return Math.sqrt(x * x + z * z);
        }

        public double distance(Vec2 other) {
            return sub(other).length();
        }

        public double radian() {
            return Math.atan2(z, x);
        }

        public double degree() {
            return Math.toDegrees(radian());
        }

        public Vec2 scale(double factor) {
            return new Vec2(x * factor, z * factor);
        }

        public Vec2 normalize() {
            double length = length();
            if (length < PRECISION) {
                return new Vec2(0, 0);
            }
            return new Vec2(x / length, z / length);
        }

        @Override
        public String toString() {
            return String.format("Vec2(%.2f, %.2f)", x, z);
        }
    }

    public static class Line {
        public final double A, B, C;

        public Line(Vec2 p1, Vec2 p2) {
            A = p1.z - p2.z;
            B = p2.x - p1.x;
            C = p1.x * p2.z - p2.x * p1.z;
        }

        public Vec2 intersection(Line other) {
            double det = A * other.B - other.A * B;
            if (Math.abs(det) < PRECISION) {
                return null;
            }
            double x = (B * other.C - other.B * C) / det;
            double z = (other.A * C - A * other.C) / det;
            return new Vec2(x, z);
        }

        public boolean parallel(Line other) {
            return Math.abs(A * other.B - other.A * B) < PRECISION;
        }

        public double distance(Vec2 p) {
            return Math.abs(A * p.x + B * p.z + C) / Math.sqrt(A * A + B * B);
        }

        public Line perpendicular(Vec2 p) {
            Vec2 d = direction().rotateDeg(90);
            return new Line(p, p.add(d));
        }

        public Vec2 direction() {
            return new Vec2(B, -A).normalize();
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == null) return false;
            if (obj == this) return true;
            if (obj instanceof Line other) {
                boolean crossAB = Math.abs(A * other.B - other.A * B) < PRECISION;
                boolean crossAC = Math.abs(A * other.C - other.A * C) < PRECISION;
                boolean crossBC = Math.abs(B * other.C - other.B * C) < PRECISION;
                return crossAB && crossAC && crossBC;
            }
            return false;
        }
    }

    public static class Circle {
        public final Vec2 center;
        public final double radius;

        public Circle(Vec2 center, double radius) {
            this.center = center;
            this.radius = radius;
        }

        public List<Vec2> intersections(Line line) {
            List<Vec2> result = new ArrayList<>();
            double d = line.distance(center);
            if (d > radius + PRECISION) {
                return result;
            }

            Line perp = line.perpendicular(center);
            Vec2 foot = line.intersection(perp);
            if (foot == null) {
                return result;
            }

            if (Math.abs(d - radius) <= PRECISION) {
                result.add(foot);
                return result;
            }

            double t = Math.sqrt(radius * radius - d * d);
            Vec2 dir = line.direction();
            double dirLength = dir.length();
            if (dirLength < PRECISION) {
                return result;
            }
            Vec2 unitDir = new Vec2(dir.x / dirLength, dir.z / dirLength);
            Vec2 delta = new Vec2(unitDir.x * t, unitDir.z * t);
            result.add(foot.add(delta));
            result.add(foot.sub(delta));
            return result;
        }
    }

    public static class Section {
        public final double h, k, r, tStart, tEnd;
        public final boolean reverseT, isStraight;

        public Section() {
            this(0, 0, 0, 0, 0, false, true);
        }

        public Section(double h, double k, double r, double tStart, double tEnd, boolean reverseT, boolean isStraight) {
            this.h = h;
            this.k = k;
            this.r = r;
            this.tStart = tStart;
            this.tEnd = tEnd;
            this.reverseT = reverseT;
            this.isStraight = isStraight;
        }

        public double getLength() {
            return Math.abs(tEnd - tStart);
        }

        public boolean isValid() {
            return Double.isFinite(h) && Double.isFinite(k) && Double.isFinite(r)
                    && Double.isFinite(tStart) && Double.isFinite(tEnd);
        }
    }

    public interface Shape {
        Section toSection();
    }

    public static class Arc implements Shape {
        private final Vec2 center, start, end;
        private final double radius;
        private final Double startTangentRad;

        public Arc(Vec2 center, Vec2 start, Vec2 end) {
            this(center, start, end, null);
        }

        public Arc(Vec2 center, Vec2 start, Vec2 end, Double startTangentRad) {
            this.center = center;
            this.radius = center.distance(start);
            this.start = start;
            this.end = end;
            this.startTangentRad = startTangentRad;
        }

        @Override
        public Section toSection() {
            double h = center.x;
            double k = center.z;
            double r = radius;

            Vec2 startRel = start.sub(center);
            double thetaStart = Math.atan2(startRel.z, startRel.x);

            Vec2 endRel = end.sub(center);
            double thetaEnd = Math.atan2(endRel.z, endRel.x);

            double deltaTheta = thetaEnd - thetaStart;

            if (startTangentRad != null && Math.abs(r) >= PRECISION) {
                double wantX = Math.cos(startTangentRad);
                double wantZ = Math.sin(startTangentRad);
                double bestDelta = deltaTheta;
                double bestDot = -Double.MAX_VALUE;
                for (int kWrap = -2; kWrap <= 2; kWrap++) {
                    double cand = deltaTheta + kWrap * Math.PI * 2;
                    if (Math.abs(cand) < PRECISION) continue;
                    double sign = cand < 0 ? -1.0 : 1.0;
                    // tangent at start: d/d(localDist) of arc position = sign * (-sin(thetaStart), cos(thetaStart))
                    double tx = -Math.sin(thetaStart) * sign;
                    double tz = Math.cos(thetaStart) * sign;
                    double dot = tx * wantX + tz * wantZ;
                    // Several turns have the same tangent direction. Keep the
                    // shortest matching sweep; choosing the first wrapped value
                    // adds one or more complete circles to an otherwise short arc.
                    if (dot > bestDot + 1.0E-9
                            || (Math.abs(dot - bestDot) <= 1.0E-9 && Math.abs(cand) < Math.abs(bestDelta))) {
                        bestDot = dot;
                        bestDelta = cand;
                    }
                }
                deltaTheta = bestDelta;
            }

            double tStart = thetaStart * r;
            double tEnd = tStart + deltaTheta * r;

            boolean reverseT = deltaTheta < 0;

            return new Section(h, k, r, tStart, tEnd, reverseT, false);
        }
    }

    public static class Segment implements Shape {
        private final Vec2 start;
        private final Vec2 end;

        public Segment(Vec2 start, Vec2 end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public Section toSection() {
            Vec2 delta = end.sub(start);
            double len = delta.length();
            if (len < PRECISION) {
                return new Section(Double.NaN, Double.NaN, Double.NaN, 0, 0, false, true);
            }
            double h = delta.x / len;
            double k = delta.z / len;
            boolean isForm1 = Math.abs(h) >= 0.5 && Math.abs(k) >= 0.5;

            double r, tStart, tEnd;
            if (isForm1) {
                r = (h * start.z - k * start.x) / (h * h);
                tStart = start.x / h;
                tEnd = end.x / h;
            } else {
                double div = 2 * h * h - 1;
                r = (h * start.z - k * start.x) / div;
                tStart = (h * start.x - k * start.z) / div;
                tEnd = (h * end.x - k * end.z) / div;
            }

            boolean reverseT = tStart > tEnd;
            return new Section(h, k, r, tStart, tEnd, reverseT, true);
        }
    }

    public static class Group {
        public static Group EMPTY = new Group(new Section(), new Section());

        public final Section first;
        public final Section second;

        public Group(Section first, Section second) {
            this.first = first;
            this.second = second;
        }
    }

    public static Group calculate(double startX, double startZ, double endX, double endZ, double startAngle, double endAngle) {
        return _calculate(startX, startZ, endX, endZ, startAngle, endAngle);
    }

    public static Group segment(double startX, double startZ, double endX, double endZ) {
        Segment seg = new Segment(new Vec2(startX, startZ), new Vec2(endX, endZ));
        return new Group(seg.toSection(), new Section());
    }

    private static Group _calculate(double startX, double startZ, double endX, double endZ, double startAngle, double endAngle) {
        Vec2 S = new Vec2(startX, startZ);
        double alpha = startAngle;
        Vec2 E = new Vec2(endX, endZ);
        double beta = endAngle;

        Vec2 vSS1 = new Vec2(1, 0).rotateRad(alpha);
        Vec2 S1 = S.add(vSS1);

        Vec2 vEE1 = new Vec2(1, 0).rotateRad(beta);
        Vec2 E1 = E.add(vEE1);

        Line SS1 = new Line(S, S1);
        Line EE1 = new Line(E, E1);

        if (SS1.parallel(EE1)) {
            if (SS1.equals(EE1)) {
                Segment seg = new Segment(S, E);
                return new Group(seg.toSection(), new Section());
            }
            return twoArcSCurve(S, E, SS1, EE1, alpha, beta);
        }

        Vec2 M = SS1.intersection(EE1);

        if (M == null) {
            return null;
        }

        Vec2 vMS = S.sub(M);
        Vec2 vME = E.sub(M);
        double theta = vME.degree() - vMS.degree();
        double dME = M.distance(E);
        double dMS = M.distance(S);
        double diff = dME - dMS;

        if (diff > PRECISION) {
            Line p1 = SS1.perpendicular(S);

            Vec2 vMF = vMS.rotateDeg(theta);
            Vec2 F = M.add(vMF);
            Line p2 = EE1.perpendicular(F);

            Vec2 O = p1.intersection(p2);

            if (O == null) {
                return null;
            }

            Arc arc = new Arc(O, S, F, alpha);
            Segment seg = new Segment(F, E);
            return new Group(arc.toSection(), seg.toSection());
        } else if (diff < -PRECISION) {
            // S is farther from intersection M than E: the simple straight(S,F)+arc(F,E)
            // construction places F between M and S, making the segment travel backward
            // (opposite to start heading). That causes a reverse/cusp connection.
            // Fall back to a two-arc S-curve which preserves both endpoint headings.
            return twoArcSCurve(S, E, SS1, EE1, alpha, beta);
        } else {
            Line p1 = SS1.perpendicular(S);
            Line p2 = EE1.perpendicular(E);
            Vec2 O = p1.intersection(p2);
            if (O == null) {
                return null;
            }

            return new Group(new Arc(O, S, E, alpha).toSection(), new Section());
        }
    }



    /** Creates a tangent-continuous pair of circular arcs through both endpoint tangents. */
    private static Group twoArcSCurve(Vec2 S, Vec2 E, Line SS1, Line EE1, double startAngle, double endAngle) {
        Vec2 chord = E.sub(S);
        double chordLengthSquared = chord.x * chord.x + chord.z * chord.z;
        if (chordLengthSquared < PRECISION * PRECISION) return null;

        Vec2 t0 = new Vec2(Math.cos(startAngle), Math.sin(startAngle));
        Vec2 t1 = new Vec2(Math.cos(endAngle), Math.sin(endAngle));
        double a = 2.0D * (1.0D - (t0.x * t1.x + t0.z * t1.z));
        double b = 2.0D * (chord.x * (t0.x + t1.x) + chord.z * (t0.z + t1.z));
        double c = -chordLengthSquared;

        double tangentDistance;
        if (Math.abs(a) < 1.0E-8D) {
            if (Math.abs(b) < 1.0E-8D) return null;
            tangentDistance = -c / b;
        } else {
            double discriminant = b * b - 4.0D * a * c;
            if (discriminant < 0 || !Double.isFinite(discriminant)) return null;
            tangentDistance = (-b + Math.sqrt(discriminant)) / (2.0D * a);
        }
        if (!(tangentDistance >= 0) || !Double.isFinite(tangentDistance)) return null;

        Vec2 middle = new Vec2(
                (S.x + E.x + tangentDistance * (t0.x - t1.x)) * 0.5D,
                (S.z + E.z + tangentDistance * (t0.z - t1.z)) * 0.5D
        );

        Line startNormal = SS1.perpendicular(S);
        Line endNormal = EE1.perpendicular(E);
        Line startBisector = new Line(S, middle).perpendicular(S.add(middle).scale(0.5D));
        Line endBisector = new Line(middle, E).perpendicular(middle.add(E).scale(0.5D));
        Vec2 c1 = startNormal.intersection(startBisector);
        Vec2 c2 = endNormal.intersection(endBisector);
        if (c1 == null || c2 == null) return null;

        Vec2 tangent1 = tangent(c1, middle, tangentSign(c1, S, startAngle));
        double middleAngle = Math.atan2(tangent1.z, tangent1.x);
        Section first = new Arc(c1, S, middle, startAngle).toSection();
        Section second = new Arc(c2, middle, E, middleAngle).toSection();
        Vec2 endTangent = tangent(c2, E, second.reverseT ? -1.0D : 1.0D);
        Vec2 desiredEnd = new Vec2(Math.cos(endAngle), Math.sin(endAngle));
        if (endTangent.x * desiredEnd.x + endTangent.z * desiredEnd.z < 0.999D) return null;
        Vec2 tangent2 = tangent(c2, middle, second.reverseT ? -1.0D : 1.0D);
        if (tangent1.x * tangent2.x + tangent1.z * tangent2.z < 0.999D) return null;
        return new Group(first, second);
    }

    private static double tangentSign(Vec2 center, Vec2 point, double desiredAngle) {
        Vec2 positive = tangent(center, point, 1.0D);
        double dot = positive.x * Math.cos(desiredAngle) + positive.z * Math.sin(desiredAngle);
        return dot >= 0 ? 1.0D : -1.0D;
    }

    private static Vec2 tangent(Vec2 center, Vec2 point, double sign) {
        double angle = Math.atan2(point.z - center.z, point.x - center.x);
        return new Vec2(-Math.sin(angle) * sign, Math.cos(angle) * sign);
    }
    public static Double calculateMaxRadiusAngle(double startX, double startZ, double endX, double endZ, double startAngle) {
        Vec2 S = new Vec2(startX, startZ);
        double alpha = startAngle;
        Vec2 E = new Vec2(endX, endZ);

        Vec2 vSS1 = new Vec2(1, 0).rotateRad(alpha);
        Vec2 S1 = S.add(vSS1);
        Line SS1 = new Line(S, S1);

        Line SE = new Line(S, E);

        if (SS1.equals(SE)) {
            return Math.toDegrees(startAngle);
        }

        Line SD = SS1.perpendicular(S);

        Vec2 vSE = E.sub(S);
        Vec2 vSF = vSE.scale(1.0D / 2.0D);
        Vec2 F = S.add(vSF);

        Vec2 D = SD.intersection(SE.perpendicular(F));

        if (D == null) {
            return null;
        }

        Line DE = new Line(D, E);
        Line l = DE.perpendicular(E);
        double dir = l.direction().degree();

        Group group = _calculate(startX, startZ, endX, endZ, startAngle, Math.toRadians(dir));

        if (group == null) {
            return null;
        }

        return dir;
    }
}
