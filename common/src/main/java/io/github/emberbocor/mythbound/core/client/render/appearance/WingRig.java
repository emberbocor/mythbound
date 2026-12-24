package io.github.emberbocor.mythbound.core.client.render.appearance;

import org.joml.Vector3d;

/** One anatomical side in body units. Only the renderer reflects X and reverses winding. */
final class WingRig {
    static final double ROOT_X = 2.18;
    static final double ROOT_Y = 3.12;
    private static final double ROOT_Z = 2.72;
    private static final int ROWS = 20;
    private static final int COLS = 26;
    private static final int STRIDE = COLS + 1;
    private static final double[][] RING = {
            {-1, -.47}, {-.63, -1}, {.63, -1}, {1, -.47}, {1, .44}, {.64, 1}, {-.64, 1}, {-1, .44}
    };

    enum Part { WEB, BONE, CLAW, ROOT }

    private final boolean fire;
    private final double scale;
    private final WingShape.Joint[][] shape;
    private final Vector3d[][] lines = new Vector3d[5][];
    private final Vector3d[] inner = vectors(6);
    private final Vector3d[] points;
    private final float[] atlas;
    private final int[] indices;
    final Part[] parts;
    final Vector3d[] normals;
    private final Vector3d jointRight = new Vector3d();
    private final Vector3d jointUp = new Vector3d();
    private final Vector3d start = new Vector3d();
    private final Vector3d end = new Vector3d();
    private final Vector3d axis = new Vector3d();
    private final Vector3d right = new Vector3d();
    private final Vector3d up = new Vector3d();
    private final double[] arc = new double[STRIDE];
    private final double[][] scallop = new double[3][STRIDE];
    private final double[][] wave = new double[3][STRIDE];
    private int next;
    private int face;
    private final Vector3d temporary = new Vector3d();
    WingTable mesh;
    private WingTable coarse;
    private MeshLevel.Choice choice;

    void select(MeshLevel.Choice target) {
        var tables = fire ? WingTable.FIRE : WingTable.VOID;
        choice = target;
        // At exact endpoints, use the native topology instead of collapsing cap triangles.
        if (target.weight() <= 0 || target.weight() >= 1) {
            mesh = coarse = tables[target.weight() <= 0 ? target.from() : target.to()];
        } else {
            mesh = tables[target.high()];
            coarse = tables[target.low()];
        }
    }

    private boolean skip(int i) {
        return mesh != null && !mesh.active[i] && !coarse.active[i];
    }

    boolean[] coverage(int side, EmissionMask mask) {
        return mesh.coverage(atlas, side, mask);
    }

    private boolean baking = true;
    private double back;

    WingRig(boolean fire) {
        this.fire = fire;
        scale = fire ? .8 : .9;
        shape = fire ? WingShape.INFERNAL : WingShape.VOIDSCALE;
        for (int k = 0; k < lines.length; k++) {
            lines[k] = vectors(shape[k].length);
        }
        parts = new Part[fire ? 4302 : 4022];
        normals = vectors(parts.length);
        indices = new int[3 * parts.length];
        points = vectors(3 * STRIDE * (ROWS + 1) + (fire ? 43 : 33) * 18 + 32);
        atlas = new float[points.length * 2];
        for (int m = 1; m < COLS; m++) {
            double angle = Math.PI * m / COLS;
            double h = arc[m] = Math.sin(angle);
            double bend = Math.sin(2 * angle);
            scallop[0][m] = h * (fire ? 2.35 : 1.38);
            scallop[1][m] = ((fire ? 63 : 47) * Math.pow(h, .66) + (fire ? 5 : 8) * h) / 12.2;
            scallop[2][m] = ((fire ? 88 : 54) * Math.pow(h, .66) + (fire ? 6 : 7) * h
                    + (fire ? 16 : 7) * bend) / 12.2;
            wave[0][m] = .56 * h * Math.sin(3 * angle);
            wave[1][m] = .57 * Math.sin(3 * angle);
            wave[2][m] = .89 * Math.sin(3 * angle);
        }
        update(new FlightAnimation.Side(new double[6], new double[7], 0, 0, 0, 0, 0, 0), false);
        if (face != parts.length || next != points.length) {
            throw new IllegalStateException("Unexpected wing topology");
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

    Vector3d vertex(int corner) {
        return points[mesh == null ? indices[corner] : mesh.corners[corner]];
    }

    float uv(int corner, int side, int component) {
        float value = atlas[2 * (mesh == null ? indices[corner] : mesh.corners[corner]) + component];
        return component == 0 && side < 0 && (mesh == null ? parts[corner / 3] == Part.WEB : corner < 3 * mesh.web) ? value + .5F : value;
    }

    private void uv(int index, double u, double v) {
        atlas[index * 2] = (float) (u / 128);
        atlas[index * 2 + 1] = (float) (v / 128);
    }

    private void triangle(Part part, int a, int b, int c) {
        indices[3 * face] = a;
        indices[3 * face + 1] = b;
        indices[3 * face + 2] = c;
        parts[face++] = part;
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // Only the vertical bow of the second arm joint uses this guide.
    private double elbowHeight(double a) {
        double x = mix(fire ? 12.4 : 12.66, fire ? 6.34 : 6.49, a) - 2.25;
        double y = -7.4 + 1.32 * Math.sin(Math.PI * a);
        double z = mix(fire ? 5.95 : 5.8, fire ? 6.15 : 6.12, a) + .58 * Math.sin(Math.PI * a);
        double radius = Math.hypot(x, y);
        double upper = fire ? 4.95 * 4.95 + 1.33 * 1.33 : 5.05 * 5.05 + 1.8 * 1.8;
        double lower = fire ? 5.2 * 5.2 + 6.07 * 6.07 + 2.4 * 2.4 : 5.36 * 5.36 + 5.6 * 5.6 + 2.35 * 2.35;
        double dz = z - (fire ? 3.55 : 3.45);
        double k = (upper - lower + dz * dz + radius * radius) / (2 * radius);
        return 3.4 + (y * k + x * Math.sqrt(Math.max(0, upper - k * k))) / radius;
    }

    private void pose(FlightAnimation.Side side) {
        double[] fold = side.fold();
        double[] angles = side.angles();
        for (int k = 0; k < lines.length; k++) {
            var path = lines[k];
            for (int j = 0; j < path.length; j++) {
                var point = path[j];
                if (k != 0 && j == 0) {
                    point.set(lines[0][4]);
                    continue;
                }
                double u = (double) j / (path.length - 1);
                double f = k == 0 ? mix(fold[j / 2], fold[Math.min(2, j / 2 + 1)], j % 2 * .5)
                        : k == 4 ? fold[2] : mix(fold[2], fold[k + 2], u);
                double flex = k > 0 && k < 4 ? u : 0;
                double amount = k == 0 ? u : 1;
                double a = smooth(f);
                double g = smooth(f + Math.sin(Math.PI * f) * flex * ((2 - k) * .054 - .077));
                double bow = scale * Math.sin(Math.PI * a);
                var joint = shape[k][j];
                point.set(mix(joint.x(), joint.foldX(), g),
                        mix(joint.y(), joint.foldY(), g) + amount * bow * 1.03,
                        mix(joint.z(), joint.foldZ(), g) + bow * (amount * .9 + flex * (k + 1) * 1.05));
                if (k == 0 && j == 2) {
                    point.y += bow * (elbowHeight(a) - 1.6) * .45;
                }
                double angle = k == 0 ? mix(angles[0], angles[1], Math.min(1, 2 * u))
                        : k == 4 ? angles[2] : mix(angles[2], angles[k + 2] + side.tail(), u);
                if (k == 0 && u > .5) {
                    angle = mix(angles[1], angles[2], u * 2 - 1);
                }
                if (k == 3) {
                    angle += smooth(u) * (angles[6] - angles[5]);
                }
                point.sub(ROOT_X, ROOT_Y, ROOT_Z).rotateZ(Math.toRadians(amount * side.sweep()))
                        .rotateY(Math.toRadians(-amount * angle)).add(ROOT_X, ROOT_Y, back);
                if (k == 4) {
                    var wrist = lines[0][4];
                    point.sub(wrist).rotateX(Math.toRadians(clawAngle(side))).add(wrist);
                }
            }
        }
        for (int j = 0; j < 5; j++) {
            inner[j].set(lines[0][4 - j]);
        }
        inner[5].set(2.01, 5.68, back + .05);
    }

    private static double clawAngle(FlightAnimation.Side side) {
        return Math.clamp((side.angles()[4] - side.angles()[2]) * .24, -4, 4);
    }

    private static void along(Vector3d[] line, double t, Vector3d dest) {
        double s = Math.clamp(t, 0, 1) * (line.length - 1);
        int j = Math.min((int) s, line.length - 2);
        dest.set(line[j]).lerp(line[j + 1], s - j);
    }

    private void panel(int k, FlightAnimation.Side side, GroundMotion.Wing ground) {
        int first = next;
        double a = smooth(side.fold()[k + 3]);
        for (int j = 0; j <= ROWS; j++) {
            double v = (double) j / ROWS;
            along(k == 0 ? inner : lines[k], v, start);
            along(lines[k + 1], v, end);
            // The column arc pins the seams. Keep the strongest pressure near mid-span.
            double ripple = .11 * Math.sin(side.time() * .25 - 4 * v - k * .5);
            double edge = fire ? 1 : 1 + .15 * smooth(2 * v - 1);
            double pressure = (1 - a) * edge * (v * (ripple * side.influence() + .12 * side.lean())
                    - (fire ? 1.2 : 1.36) * side.pressure() * Math.sin(v * Math.PI * .75) / .9238795325);
            double swell = Math.sin(Math.PI * v);
            // The inner fan pinches across its middle when folded. Put the swell
            // near its upper edge, away from the compressed crease.
            double fabric = k == 0 ? Math.sin(Math.PI * Math.min(1, v / .3)) : swell;
            pressure += ground.flutter() * fabric;
            double wrinkle = Math.sin(v * Math.PI * .74);
            for (int m = 0; m <= COLS; m++) {
                int index = next++;
                if (skip(index)) continue;
                var point = points[index];
                double u = (double) m / COLS;
                double h = arc[m];
                point.set(start).lerp(end, u);
                if (m == COLS) {
                    point.set(end);
                }
                if (k == 0 && j == 0 && m != 0) {
                    // Share only the first fan apex, keeping each corner's own atlas entry.
                    point.set(points[first]);
                } else if (k == 0) {
                    if (m == 0 && j >= 16) {
                        point.set(start);
                    } else {
                        point.y -= scallop[k][m] * scale * (1 - a) * v * v * v;
                        double soft = smooth((v - .55) / .45) * (1 - u) * (1 - u) * (1 - u);
                        point.z += h * (.58 * swell + .13 * v + pressure) + a * wave[k][m] - .23 * (1 - soft);
                    }
                } else {
                    double tooth = fire && v > .84 ? Math.sin(u * 11 * Math.PI) * h * 3 / 12.2 : 0;
                    point.y -= (scallop[k][m] + tooth) * scale * (1 - a) * v * v * v;
                    point.z += h * (.62 * swell + .21 * v + pressure) - .23 + a * wave[k][m] * wrinkle;
                }
                if (baking) {
                    uv(index, Math.abs(point.x) / .74 + 5, (point.y + 12) / .74 + 3);
                    if (m > 0 && j > 0) {
                        if (j > 1) {
                            triangle(Part.WEB, index - STRIDE - 1, index - STRIDE, index);
                        }
                        triangle(Part.WEB, index - STRIDE - 1, index, index - 1);
                    }
                }
            }
        }
    }

    private void blendSection(Vector3d a, Vector3d b, double weight) {
        axis.set(b).sub(a).normalize();
        jointRight.set(axis.y, -axis.x, 0).normalize();
        jointUp.set(jointRight).cross(axis);
        if (weight < 1) {
            right.lerp(jointRight, weight, jointRight);
            up.lerp(jointUp, weight, jointUp);
        }
    }

    private void bone(int k, int j, double from, double to, double width, double fold, double joint) {
        var line = lines[k];
        along(line, (j + from) / (line.length - 1), start);
        along(line, (j + to) / (line.length - 1), end);
        axis.set(end).sub(start).normalize();
        right.set(axis.y, -axis.x, 0).normalize();
        up.set(right).cross(axis);
        int first = next;
        double r0 = shape[k][j].radius();
        double r1 = shape[k][j + 1].radius();
        for (int ring = 0; ring < 2; ring++) {
            var sectionRight = right;
            var sectionUp = up;
            double radius = mix(r0, r1, ring == 0 ? from : to) / 12.2 * width * scale;
            if (k != 4) {
                radius *= 1 - fold * .46;
                if (joint > 0 && (k == 0 ? j == 3 && ring == 1 : j == 0 && ring == 0)) {
                    radius *= 1 + .16 * joint;
                }
            } else if (joint > 0 && j == 0 && ring == 0) {
                radius *= 1 - .30 * joint;
                blendSection(lines[0][3], lines[0][4], joint);
                right.set(jointRight);
                up.set(jointUp);
            } else if (joint > 0 && j + ring == 1) {
                // The dark base carries its lower frame into the upper blend.
                // The nail starts from its own frame. Both meet at the same section.
                blendSection(line[1], line[2], joint);
                sectionRight = jointRight;
                sectionUp = jointUp;
                var center = ring == 0 ? start : end;
                double nominal = shape[4][1].radius() / 12.2 * scale;
                if (joint == 1) {
                    center.set(line[1]);
                    radius = nominal;
                } else {
                    center.lerp(line[1], joint);
                    radius = mix(radius, nominal, joint);
                }
            }
            for (int m = 0; m <= 8; m++) {
                double[] corner = RING[m % 8];
                points[next++].set(ring == 0 ? start : end)
                        .fma(corner[0] * radius, sectionRight).fma(corner[1] * radius * .84, sectionUp);
            }
        }
        if (!baking) {
            return;
        }
        int tile = k == 4 ? (j > 0 ? 5 : 0) : width > 1 ? 4 : k;
        double length = Math.min(23, 2 * start.distance(end));
        double perimeter = Math.min(23, 11.6 * r0 * scale * width / 12.2);
        double seed = Math.sin(j * 513.27 + k * 17.3) * 15724;
        double top = 68 + 32 * (tile / 4) + Math.floor((23 - length) * (seed - Math.floor(seed)));
        for (int m = 0; m <= 8; m++) {
            double x = 16 + 32 * (tile % 4) + perimeter * (m / 8.0 - .5);
            uv(first + m, x, top);
            uv(first + 9 + m, x, top + length);
        }
        Part part = k == 4 ? Part.CLAW : Part.BONE;
        for (int m = 0; m < 8; m++) {
            int a = first + m;
            triangle(part, a, a + 1, a + 10);
            triangle(part, a, a + 10, a + 9);
            if (m > 0 && m < 7) {
                triangle(Part.BONE, first, a, a + 1);
                triangle(Part.BONE, first + 9, a + 9, a + 10);
            }
        }
    }

    private static final double[][] PLATE = {
            {-.55, -1}, {.54, -1}, {1, -.32}, {.72, .4}, {0, 1}, {-.72, .4}, {-1, -.32}
    };

    private void plate(double x, double y, double z, double w, double h, double d, double angle) {
        int first = next;
        double size = .79 + .21 * scale;
        for (int j = 0; j < 16; j++) {
            double shrink = j < 7 ? 1 : .84;
            double u = j == 14 ? .04 : j == 15 ? 0 : PLATE[j % 7][0] * shrink;
            double v = j == 14 ? -.23 : j == 15 ? 0 : PLATE[j % 7][1] * shrink;
            double depth = j == 14 ? 1 : j < 7 ? .23 : -.47;
            points[next].set(x + (u * w * Math.cos(angle) - v * h * Math.sin(angle)) * size,
                    y + (v * h * Math.cos(angle) + u * w * Math.sin(angle)) * size, back - .72 + z + depth * d);
            if (baking) {
                uv(next, 80 + u * w * size * 2, 112 + v * h * size * 2);
            }
            next++;
        }
        if (baking) {
            for (int j = 0; j < 7; j++) {
                int a = first + j;
                int b = first + (j + 1) % 7;
                triangle(Part.ROOT, first + 14, a, b);
                triangle(Part.ROOT, a, b, b + 7);
                triangle(Part.ROOT, a, b + 7, a + 7);
                triangle(Part.ROOT, first + 15, a + 7, b + 7);
            }
        }
    }

    double pivotZ() {
        return back;
    }

    // Bend the assembled surface and frame together. A continuous field keeps
    // coincident corners together even across the folded fan and finger seams.
    private void bend(GroundMotion.Wing ground) {
        if (ground.wrist() == 0 && ground.finger() == 0) return;
        double wrist = Math.toRadians(ground.wrist());
        double finger = Math.toRadians(ground.finger());
        double cw = Math.cos(wrist), sw = Math.sin(wrist);
        double cf = Math.cos(finger), sf = Math.sin(finger);
        for (int i = 0; i < next; i++) {
            if (skip(i)) continue;
            var point = points[i];
            double x = point.x - ROOT_X, z = point.z - back;
            double tip = smooth((point.y - ROOT_Y) / 10);
            double c = mix(cw, cf, tip), s = mix(sw, sf, tip);
            point.set(ROOT_X + c * x + s * z, point.y, back + c * z - s * x);
        }
    }

    void update(FlightAnimation.Side side, boolean armored) {
        update(side, armored, GroundMotion.Wing.STILL);
    }

    void update(FlightAnimation.Side side, boolean armored, GroundMotion.Wing ground) {
        // Keep the more open pose during handover. Do not add a second opening to flight.
        if (ground.opening() > 0) {
            double[] fold = side.fold().clone();
            for (int j = 0; j < fold.length; j++) {
                fold[j] = Math.min(fold[j], 1 - ground.opening());
            }
            side = new FlightAnimation.Side(fold, side.angles(), side.sweep(), side.pressure(),
                    side.lean(), side.time(), side.influence(), side.tail());
        }
        next = 0;
        back = ROOT_Z + (armored ? 1.18 : 0);
        // Use the composed, unsmoothed wrist fold for every support on this side.
        double wrist = side.fold()[2];
        double joint = wrist <= .55 ? 0 : wrist >= 1 ? 1 : smooth((wrist - .55) / .45);
        pose(side);
        for (int k = 0; k < 3; k++) {
            panel(k, side, ground);
        }
        for (int k = 0; k < lines.length; k++) {
            int last = lines[k].length - 2;
            double fold = smooth(side.fold()[k == 0 ? 1 : k == 4 ? 2 : k + 2]);
            for (int j = 0; j <= last; j++) {
                bone(k, j, -.065, j == last ? 1 : 1.065, 1, fold, joint);
                if (k < 4 && j < last && (fire || j % 2 == 0)) {
                    bone(k, j, .06, .71, 1.14, fold, 0);
                }
            }
        }
        bend(ground);
        plate(2.17, 4.59, .58, .85, 1.45, .94, .16);
        int upper = next;
        plate(2.28, 3.47, 1.07, 1.22, 1.36, 1.25, .23);
        double shoulder = Math.toRadians(-side.angles()[0] * .12);
        if (shoulder != 0) {
            for (int j = upper; j < next; j++) {
                points[j].sub(ROOT_X, ROOT_Y, back).rotateY(shoulder).add(ROOT_X, ROOT_Y, back);
            }
        }
        if (mesh != null && mesh != coarse) mesh.align(points, choice.low(), choice.mix(), temporary);
        int count = mesh == null ? parts.length : mesh.reverse.length;
        for (int i = 0; i < count; i++) {
            int c = 3 * i;
            axis.set(vertex(c + 1)).sub(vertex(c));
            right.set(vertex(c + 2)).sub(vertex(c));
            axis.cross(right, normals[i]);
            if (normals[i].lengthSquared() > 1e-24) normals[i].normalize();
            else normals[i].set(0, 0, 1);
        }
    }
}
