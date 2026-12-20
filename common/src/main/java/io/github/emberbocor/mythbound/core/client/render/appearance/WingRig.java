package io.github.emberbocor.mythbound.core.client.render.appearance;

import org.joml.Vector3d;

/** One positive-X wing in torso pixels. Both sides share positions, but have separate membrane charts. */
final class WingRig {
    static final int TRIANGLES = 1040;
    static final int SIDE_VERTICES = TRIANGLES * 3;
    static final double ROOT_X = 2.25;
    static final double ROOT_Y = 3.4;
    static final double ROOT_Z = 2.63;

    private record Shape(double wristX, double wristZ, Vector3d elbow, double foldedX, double foldedZ,
                         double[][] open, double[][] folded, double[][] claw, double[] radii) {
    }

    private static final Shape INFERNAL = new Shape(12.4, 5.95, new Vector3d(7.2, 2.07, 3.55), 6.34, 6.15,
            new double[][] {
                    {12.75, 2.6, 5.7}, {12.75, 7.75, 5.3}, {12.15, 12.65, 4.4},
                    {16.6, 2.8, 5.95}, {19, 8.82, 6.5}, {20.1, 14.22, 5.9},
                    {19.84, -0.98, 5.75}, {26.84, 2.8, 5.08}, {32, 9.33, 4.7}},
            new double[][] {
                    {-1.96, -0.75}, {-1.64, -0.84}, {-1.18, 0.41},
                    {-0.72, 1.42}, {-1.84, 0.21}, {-1.4, -0.79},
                    {0.95, -0.52}, {-1.28, 1.91}, {-3.48, -3.55}},
            new double[][] {{0.92, -1.96, 0.08}, {2.34, -2.55, 0.04}, {3.72, -1.3, -0.1}},
            new double[] {1.04, 1.18, 0.72, 0.85, 1.04});
    private static final Shape VOID = new Shape(12.66, 5.8, new Vector3d(7.3, 1.6, 3.45), 6.49, 6.12,
            new double[][] {
                    {12.997983, 1.13, 5.34}, {12.298707, 5.36, 4.91}, {11.005047, 8.96, 4.22},
                    {17.251913, 0.68, 5.76}, {19.932472, 5.36, 6.22}, {21.797208, 10.742, 5.82},
                    {20.71333, -1.588, 5.71}, {28.580186, 1.346, 5.37}, {35.2, 5.648, 4.68}},
            new double[][] {
                    {-1.95, -0.9}, {-1.51, -0.69}, {-1.23, 0.15},
                    {-0.65, 1.43}, {-1.61, 0.1}, {-1.53, -0.78},
                    {0.68, -0.57}, {-1.57, 1.5}, {-2.7, -2.17}},
            new double[][] {{0.62, -1.48, 0.02}, {1.76, -2.61, 0.15}, {3.21, -3.02, 0.15}},
            new double[] {0.86, 0.91, 0.55, 0.64, 0.78});

    enum Part {
        ARM(1, 30), FINGER(33, 62), JOINT(65, 95), SCALE(65, 95), CLAW(99, 126), WEB(0, 0);

        final int u0;
        final int u1;

        Part(int u0, int u1) {
            this.u0 = u0;
            this.u1 = u1;
        }
    }

    private static final double[] FIRE_RIM = {1.84, 2.35, 2.56};
    private static final double[] VOID_RIM = {2.38, 3.12, 3.18};
    private static final double[] COS = new double[7];
    private static final double[] SIN = new double[7];
    static {
        for (int i = 0; i <= 6; i++) {
            COS[i] = Math.cos(i * Math.PI / 3);
            SIN[i] = Math.sin(i * Math.PI / 3);
        }
    }

    private final Shape shape;
    private final boolean fire;
    final Vector3d[] arm = vectors(3);
    final Vector3d[][] fingers = {vectors(4), vectors(4), vectors(4)};
    final Vector3d[] claw = vectors(4);
    private final Vector3d[] joint = vectors(3);
    private final Vector3d[] open = vectors(9);
    private final Vector3d[] folded = vectors(9);
    private final double[] lengths = new double[9];
    private final double upperSquared;
    private final double foreSquared;
    private final Vector3d[] points = vectors(742);
    private final double[] uv = new double[points.length * 4];
    private final int[] indices = new int[SIDE_VERTICES];
    final Part[] parts = new Part[TRIANGLES];
    final Vector3d[] normals = vectors(TRIANGLES);
    private final Vector3d dir = new Vector3d();
    private final Vector3d ref = new Vector3d();
    private final Vector3d axis = new Vector3d();
    private final Vector3d start = new Vector3d();
    private final Vector3d end = new Vector3d();
    private final Vector3d near = new Vector3d();
    private final Vector3d[] inside = {arm[2], arm[1]};
    private final double[] recess = new double[33];
    private final double[] wave = new double[110];
    private final double[] arch = new double[110];
    private int next;
    private int face;
    private boolean baking = true;

    WingRig(boolean fire) {
        this.fire = fire;
        shape = fire ? INFERNAL : VOID;
        Vector3d root = arm[0].set(ROOT_X, ROOT_Y, ROOT_Z);
        Vector3d wrist = arm[2].set(shape.wristX, -4, shape.wristZ);
        upperSquared = root.distanceSquared(shape.elbow);
        foreSquared = wrist.distanceSquared(shape.elbow);
        for (int i = 0; i < 9; i++) {
            open[i].set(shape.open[i]).sub(i % 3 == 0 ? wrist : dir.set(shape.open[i - 1]));
            double x = shape.folded[i][0], z = shape.folded[i][1];
            lengths[i] = open[i].length();
            folded[i].set(x, Math.sqrt(open[i].lengthSquared() - x * x - z * z), z);
        }
        update(new FlightAnimation.Side(new double[6], new double[7], 0, 0, 0, 0, 0, 0), false);
        if (face != TRIANGLES) {
            throw new IllegalStateException("Incomplete wing topology");
        }
        baking = false;
    }

    private static Vector3d[] vectors(int count) {
        var result = new Vector3d[count];
        for (int i = 0; i < count; i++) {
            result[i] = new Vector3d();
        }
        return result;
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void solveArm(double a, boolean armored) {
        double off = armored ? 1.18 : 0;
        double bow = Math.sin(Math.PI * a);
        Vector3d root = arm[0].set(ROOT_X, ROOT_Y, ROOT_Z);
        Vector3d wrist = arm[2].set(shape.wristX + (shape.foldedX - shape.wristX) * a,
                -4 + 1.32 * bow, shape.wristZ + (shape.foldedZ - shape.wristZ) * a + 0.58 * bow);
        double dx = wrist.x - root.x, dy = wrist.y - root.y;
        double dz = shape.elbow.z - root.z, wz = shape.elbow.z - wrist.z;
        double r = Math.hypot(dx, dy);
        double k = (upperSquared - dz * dz - foreSquared + wz * wz + r * r) / (2 * r);
        double height = Math.sqrt(upperSquared - dz * dz - k * k);
        arm[1].set(root.x + (dx * k - dy * height) / r, root.y + (dy * k + dx * height) / r, shape.elbow.z);
        for (Vector3d p : arm) {
            p.z += off;
        }
    }

    private final Vector3d first = new Vector3d();
    private final Vector3d wrist = new Vector3d();

    private void solve(FlightAnimation.Side side, boolean armored) {
        double[] fold = side.fold();
        double[] angles = side.angles();
        solveArm(smooth(fold[0]), armored);
        first.set(arm[1]).sub(arm[0]);
        solveArm(smooth(fold[1]), armored);
        dir.set(arm[2]).sub(arm[1]);
        double shoulder = angles[0] * .28;
        double elbow = angles[1] * .8;
        double sweep = side.sweep();
        arm[1].set(first).rotateY(Math.toRadians(-shoulder * (shoulder < 0 ? .22 : 1)))
                .rotateZ(Math.toRadians(.4 * sweep * .48)).add(arm[0]);
        wrist.set(dir).rotateY(Math.toRadians(-elbow * (elbow < 0 ? .64 : 1)))
                .rotateZ(Math.toRadians(.85 * sweep * .48)).add(arm[1]);
        arm[2].set(wrist);
        for (int j = 0; j < 3; j++) {
            double f = fold[3 + j];
            double shift = Math.sin(Math.PI * f);
            Vector3d[] chain = fingers[j];
            chain[0].set(wrist);
            for (int segment = 0; segment < 3; segment++) {
                int i = j * 3 + segment;
                double t = smooth(f + ((segment - 1) * 0.065 + (1 - j) * 0.06) * shift);
                dir.set(open[i]).lerp(folded[i], t);
                dir.z += (j == 1 ? 0.75 : 0.24) * Math.sin(Math.PI * t);
                double weight = (segment + 1) / 3.0;
                double tilt = angles[2] + (angles[3 + j] - angles[2]) * weight;
                chain[segment + 1].set(dir).normalize(lengths[i]).rotateY(Math.toRadians(-tilt))
                        .rotateX(Math.toRadians((tilt * .34 + side.tail()) * weight))
                        .rotateZ(Math.toRadians(sweep * (.51 + .10 * j))).add(chain[segment]);
            }
        }
        claw[0].set(wrist);
        double turn = -smooth(fold[2]) * (fire ? .64 : .33);
        for (int i = 0; i < 3; i++) {
            Vector3d local = claw[i + 1].set(shape.claw[i]).rotateZ(turn);
            if (fire) {
                local.set(local.z, local.y, -local.x);
            }
            local.rotateY(Math.toRadians(-angles[2])).rotateZ(Math.toRadians(sweep * .77)).add(wrist);
        }
    }

    Vector3d vertex(int corner) {
        return points[indices[corner]];
    }

    double uv(int corner, int side, int component) {
        return uv[4 * indices[corner] + (side < 0 ? 2 : 0) + component];
    }

    private Vector3d point(double u, double v) {
        if (baking) {
            chart(u, v, u, v);
        }
        return points[next++];
    }

    private void chart(double u, double v, double leftU, double leftV) {
        int k = next * 4;
        uv[k] = u / 128;
        uv[k + 1] = v / 128;
        uv[k + 2] = leftU / 128;
        uv[k + 3] = leftV / 128;
    }

    private void triangle(Part part, int a, int b, int c) {
        if (baking) {
            parts[face] = part;
            indices[3 * face] = a;
            indices[3 * face + 1] = b;
            indices[3 * face + 2] = c;
            face++;
        }
    }

    private void tube(Vector3d[] path, Part part, double first, double second, double third) {
        ref.set(0, 0, 1);
        int last = path.length - 1;
        for (int j = 0; j <= last; j++) {
            int ring = next;
            double radius = j == 0 ? first : j == 1 ? second : j == 2 ? third : 0;
            dir.set(path[Math.min(last, j + 1)]).sub(path[Math.max(0, j - 1)]).normalize();
            if (Math.abs(ref.dot(dir)) > 0.99) {
                ref.set(0, 1, 0);
            }
            ref.fma(-dir.dot(ref), dir).normalize();
            dir.cross(ref, axis);
            for (int k = 0; k <= 6; k++) {
                point(part.u0 + (part.u1 - part.u0) * k / 6.0, 73 + 53.0 * j / last)
                        .set(path[j]).fma(radius * COS[k], ref).fma(radius * SIN[k], axis);
            }
            if (baking && j > 0) {
                for (int k = ring; k < ring + 6; k++) {
                    triangle(part, k - 7, k - 6, k);
                    if (radius > 0) {
                        triangle(part, k - 6, k + 1, k);
                    }
                }
            }
            if (baking && (j == 0 || j == last && radius > 0)) {
                for (int k = 1; k < 5; k++) {
                    triangle(part, ring, ring + k + (j == 0 ? 1 : 0), ring + k + (j == 0 ? 0 : 1));
                }
            }
        }
    }

    private void joint(Vector3d center, double radius) {
        joint[0].set(center).sub(0, 0, 0.74 * radius);
        joint[1].set(center);
        joint[2].set(center).add(0, 0, 0.83 * radius);
        tube(joint, Part.JOINT, 0.54 * radius, radius, 0.56 * radius);
    }

    private void plate(Vector3d a, Vector3d b, double t, double width, double extent, double angle) {
        dir.set(b).sub(a).normalize();
        ref.set(-dir.y, dir.x, 0).normalize();
        dir.cross(ref, axis).mul(Math.cos(angle)).fma(Math.sin(angle), ref);
        dir.cross(axis, ref);
        start.set(a).lerp(b, t).fma(0.8 * width, axis);
        int p = next;
        point(66, 90).set(start).fma(0.65 * width, ref);
        point(94, 90).set(start).fma(-0.65 * width, ref);
        point(80, 74).set(start).fma(-0.64 * width, dir);
        point(80, 123).set(start).fma(1.2 * width, dir).fma(extent * width, axis);
        point(80, 92).set(start).fma(0.45 * width, axis);
        triangle(Part.SCALE, p, p + 2, p + 4);
        triangle(Part.SCALE, p + 2, p + 1, p + 4);
        triangle(Part.SCALE, p + 1, p + 3, p + 4);
        triangle(Part.SCALE, p + 3, p, p + 4);
    }

    private static void along(Vector3d[] path, double t, Vector3d out) {
        double section = t * (path.length - 1);
        int i = Math.min((int) section, path.length - 2);
        out.set(path[i]).lerp(path[i + 1], section - i);
    }

    private void sheet(Vector3d[] left, Vector3d[] right, int panel, double fold, FlightAnimation.Side side) {
        for (int row = 0; row <= 9; row++) {
            double t = row / 9.0;
            double extent = 1 - side.fold()[panel + 3];
            double ripple = .21 * (fire ? 1 : 1.24) * Math.sin(side.time() * .31 - 4 * t - panel * .5);
            double pressure = extent * (ripple * side.influence() - 1.05 * side.pressure()) + .22 * side.lean();
            along(left, t, start);
            along(right, t, end);
            for (int column = 0; column <= 10; column++) {
                int k = 11 * row + column;
                int rim = 11 * panel + column;
                if (baking) {
                    double u = column / 10.0;
                    double arc = Math.sin(Math.PI * u);
                    double x = 1.5 + 42 * panel + 39 * u, y = 1.5 + 69 * t;
                    chart(x, y, x + 2.2 * Math.sin(t * 11 + panel) * arc,
                            y + 1.7 * Math.sin(Math.PI * t) * Math.cos(panel + 4 * u));
                    recess[rim] = arc * (fire ? FIRE_RIM[panel] + 0.32 * Math.sin(7 * Math.PI * u + panel)
                            : VOID_RIM[panel]);
                    arch[k] = (fire ? 0.83 : 0.66) * arc * Math.sin(Math.PI * t);
                    wave[k] = Math.sin(3 * Math.PI * u) * Math.sin(t * Math.PI * 0.74);
                    if (row > 0 && column > 0) {
                        if (row != 1) {
                            triangle(Part.WEB, next - 12, next - 11, next);
                        }
                        triangle(Part.WEB, next - 12, next, next - 1);
                    }
                }
                var p = points[next++].set(start).lerp(end, column / 10.0);
                // Panel zero ends at an internal seam, not a scalloped trailing edge.
                p.y -= recess[rim] * (1 - 0.66 * fold) * t * t * t * (panel == 0 ? 1 - t : 1);
                p.z += arch[k] * (1 - fold + pressure / (fire ? .83 : .66)) + fold * wave[k] * (panel == 1 ? 0.57 : 0.89);
            }
        }
    }

    private void fan(double fold) {
        near.set(arm[1]).lerp(arm[0], 0.78 - 0.4 * fold);
        Vector3d tip = fingers[0][3];
        // Alias the last row of panel zero. Only the UVs differ across this seam.
        int p = next;
        if (baking) {
            for (int i = 0; i <= 10; i++) {
                double t = i / 10.0;
                point(1.5 + 2.9 * t, 46 + 22.5 * t);
                points[p + i] = points[p - 11 + i];
            }
            for (int i = 0; i < 10; i++) {
                triangle(Part.WEB, p + i, p + i + 1, p + 11);
            }
        } else {
            next += 11;
        }
        for (int i = 1; i <= 9; i++) {
            double t = i / 9.0;
            double arc = Math.sin(Math.PI * t);
            point(4.4 - 2.9 * t, 68.5 - 4 * t).set(tip).lerp(near, t)
                    .add(0, -arc * (1.55 - fold), 0.48 * arc);
            if (i > 1) {
                triangle(Part.WEB, p, next - 2, next - 1);
            }
        }
    }

    void update(FlightAnimation.Side side, boolean armored) {
        next = 0;
        double a = smooth(side.fold()[2]);
        solve(side, armored);
        double upper = shape.radii[0], fore = shape.radii[1];
        tube(arm, Part.ARM, upper, upper * 0.86, fore);
        joint(arm[0], upper * 1.15);
        joint(arm[1], upper * 1.14);
        joint(arm[2], fore * 1.27);
        plate(arm[1], arm[2], 0.24, fore, 0.61, 0);
        plate(arm[1], arm[2], 0.5, fore, 0.61, 0);
        plate(arm[1], arm[2], 0.73, fore, 0.61, 0);
        plate(arm[0], arm[1], 0.29, upper, 0.58, 0);
        plate(arm[0], arm[1], 0.62, upper, 0.58, 0);
        for (int j = 0; j < 3; j++) {
            Vector3d[] chain = fingers[j];
            double w = shape.radii[j + 2], extent = fire ? 0.55 : 0.41;
            tube(chain, Part.FINGER, w, w * 0.86, w * 0.53);
            joint(chain[1], w * 1.04);
            joint(chain[2], w * 0.66);
            if (j == 2) {
                plate(chain[0], chain[1], 0.22, w, extent, 0);
                plate(chain[0], chain[1], 0.5, w, extent, 0);
                plate(chain[0], chain[1], 0.76, w, extent, 0);
                plate(chain[0], chain[1], 0.34, w, fire ? 0.9 : 0.55, -1.35);
                plate(chain[0], chain[1], 0.7, w, fire ? 0.9 : 0.55, -1.35);
            } else {
                plate(chain[0], chain[1], 0.4, w, extent, 0);
                plate(chain[0], chain[1], 0.72, w, extent, 0);
            }
        }
        tube(claw, Part.CLAW, fire ? 0.84 : 0.63, fire ? 0.69 : 0.45, fire ? 0.48 : 0.31);
        sheet(inside, fingers[0], 0, a, side);
        fan(a);
        sheet(fingers[0], fingers[1], 1, a, side);
        sheet(fingers[1], fingers[2], 2, a, side);
        for (int i = 0; i < TRIANGLES; i++) {
            if (!baking && parts[i] == Part.JOINT) {
                continue;
            }
            int k = i * 3;
            Vector3d n = normals[i].set(vertex(k + 1)).sub(vertex(k)).cross(dir.set(vertex(k + 2)).sub(vertex(k)));
            if (n.lengthSquared() > 1e-20) {
                n.normalize();
            } else {
                n.set(0, 0, 1);
            }
        }
    }
}
