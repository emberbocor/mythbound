package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Arrays;
import java.util.BitSet;
import org.joml.Vector3d;

/** Immutable connectivity over the original V2.08 point and atlas indices. */
final class WingTable {
    static final int[] WEB = {708,369,141,48,215,106,45,9};
    static final WingTable[] FIRE = create(true);
    static final WingTable[] VOID = create(false);
    final int web;
    final int[] corners;
    final boolean[] reverse;
    final boolean[] active;
    final int[] samples;
    private final Mapping[][] maps = new Mapping[8][];

    private record Mapping(int index, int a, int b, int c, double u, double v) {}

    private WingTable(int[] raw, int count) {
        web = raw[0];
        corners = Arrays.copyOfRange(raw, 2 + raw[1], raw.length);
        reverse = new boolean[corners.length / 3];
        for (int i = 0; i < raw[1]; i++) reverse[raw[2+i]] = true;
        active = new boolean[count];
        var used = new BitSet();
        for (int i : corners) {
            active[i] = true;
            if (i < 1701) used.set(i);
        }
        samples = used.stream().toArray();
    }

    private static WingTable[] create(boolean fire) {
        WingTable[] tables = new WingTable[8];
        for (int k = 0; k < 8; k++) {
            int[] raw = switch (k) {
                case 0 -> fire ? InfernalTopology.mesh0() : VoidscaleTopology.mesh0();
                case 1 -> fire ? InfernalTopology.mesh1() : VoidscaleTopology.mesh1();
                case 2 -> fire ? InfernalTopology.mesh2() : VoidscaleTopology.mesh2();
                case 3 -> fire ? InfernalTopology.mesh3() : VoidscaleTopology.mesh3();
                case 4 -> fire ? InfernalTopology.mesh4() : VoidscaleTopology.mesh4();
                case 5 -> fire ? InfernalTopology.mesh5() : VoidscaleTopology.mesh5();
                case 6 -> fire ? InfernalTopology.mesh6() : VoidscaleTopology.mesh6();
                case 7 -> fire ? InfernalTopology.mesh7() : VoidscaleTopology.mesh7();
                default -> throw new IllegalArgumentException();
            };
            tables[k] = new WingTable(raw, fire ? 2507 : 2327);
            if (tables[k].web != (!fire && k == 0 ? 706 : WEB[k])) throw new IllegalStateException();
        }
        for (var t : tables) for (int i = 0; i < 8; i++) {
            if (tables[i].web < t.web) t.maps[i] = t.project(tables[i]);
        }
        return tables;
    }

    private Mapping[] project(WingTable coarse) {
        var list = new java.util.ArrayList<Mapping>();
        for (int j : samples) {
            if (coarse.active[j] || j % 567 < 27) continue;
            int row = j / 27, x = j % 27;
            for (int k = 0; k < 3 * coarse.web; k += 3) {
                int a = coarse.corners[k], b = coarse.corners[k+1], c = coarse.corners[k+2];
                if (j / 567 != a / 567) continue;
                int ax = a % 27, ay = a / 27;
                int bx = b % 27 - ax, by = b / 27 - ay, cx = c % 27 - ax, cy = c / 27 - ay;
                double det = bx * cy - cx * by;
                if (det == 0) continue;
                // The shared apex represents the entire first row, not column zero alone.
                double dx = ay % 21 == 0 && by == cy ? (x - ax) * (double) (row - ay) / by : x - ax;
                double u = (dx*cy-(row-ay)*cx)/det;
                double v = (bx*(row-ay)-by*dx)/det;
                if (u >= 0 && v >= 0 && u + v <= 1.0000001) {
                    list.add(new Mapping(j,a,b,c,u,v));
                    break;
                }
            }
        }
        // Match only points of the same retained ring. Never bridge unrelated tubes.
        // Interpolate each extra corner onto the corresponding coarse polygon edge.
        for (int start = 1701; start < active.length - 32; start += 9) {
            if (!active[start] || !coarse.active[start] || !coarse.active[start + 8]) continue;
            for (int j = start + 1; j < start + 8; j++) {
                if (!active[j] || coarse.active[j]) continue;
                int a = j - 1, b = j + 1;
                while (!coarse.active[a]) a--;
                while (!coarse.active[b]) b++;
                list.add(new Mapping(j, a, b, a, (j - a) / (double) (b - a), 0));
            }
        }
        return list.toArray(Mapping[]::new);
    }

    void align(Vector3d[] points, int low, double mix, Vector3d tmp) {
        if (mix <= 0 || maps[low] == null) return;
        for (Mapping m : maps[low]) {
            tmp.set(points[m.a]).mul(1 - m.u - m.v).fma(m.u, points[m.b]).fma(m.v, points[m.c]);
            points[m.index].lerp(tmp, mix);
        }
    }

    // No alpha assumption outside the verified single-mip dynamic emission texture.
    boolean[] coverage(float[] uv, int side, EmissionMask mask) {
        boolean[] selected = new boolean[web];
        if (mask.width != mask.height || (mask.width != 128 && mask.width != 256)) {
            Arrays.fill(selected, true);
            return selected;
        }
        int n = mask.width;
        for (int i = 0; i < web; i++) {
            int x0=n,y0=n,x1=0,y1=0;
            for (int k=3*i; k<3*i+3; k++) {
                int j=2*corners[k];
                int x=(int)Math.floor((uv[j]+(side<0?.5F:0))*n),y=(int)Math.floor(uv[j+1]*n);
                x0=Math.min(x0,x); x1=Math.max(x1,x); y0=Math.min(y0,y); y1=Math.max(y1,y);
            }
            if (x0<2 || y0<2 || x1>=n-2 || y1>=n-2) selected[i]=true;
            for (int j=0; !selected[i] && j<mask.size(); j++) {
                int x=mask.offset(j)%n,y=mask.offset(j)/n;
                selected[i]=x>=x0-2 && x<=x1+2 && y>=y0-2 && y<=y1+2;
            }
        }
        return selected;
    }
}

