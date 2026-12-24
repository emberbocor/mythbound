package io.github.emberbocor.mythbound.core.client.render.appearance;

/** Sparse pixels of the selected pack, independent of the base color atlas. */
public final class EmissionMask {
    // Authored 128-wide chart: linear texel index in the high bits, travel index (0..64) in the low seven.
    private static final int[] SAMBARAN = {
        299136, 307328, 315653, 323845, 332169, 332302, 340361, 340494, 347264, 348819,
        355456, 357011, 363525, 364955, 365079, 371717, 373147, 373271, 378496, 379914,
        381472, 381604, 386688, 388106, 389664, 389796, 395014, 395148, 396175, 396308,
        396440, 396572, 398121, 398253, 403206, 403340, 404367, 404500, 404632, 404764,
        406313, 406445, 411543, 411666, 412833, 413568, 414645, 414769, 419735, 419858,
        421025, 421760, 422837, 422961, 428062, 429223, 430091, 430229, 431163, 436254,
        437415, 438283, 438421, 439355, 444582, 445484, 446752, 447680, 452774, 453676,
        454944, 455872, 460978, 461101, 461745, 461878, 462010, 463020, 469170, 469293,
        469937, 470070, 470202, 471212, 477497, 478272, 479542, 479680, 485689, 486464,
        487734, 487872, 494016, 502208
    };
    private static final int[] VOID = {
        332416, 340608, 346880, 347904, 348939, 355072, 356096, 357131, 363277, 364428,
        365462, 365598, 371469, 372620, 373654, 373790, 379802, 380952, 382118, 382255,
        387994, 389144, 390310, 390447, 395328, 396199, 397475, 398775, 403520, 404391,
        405667, 406839, 411826, 411940, 412596, 413999, 415168, 420018, 420132, 420660,
        422191, 423232, 428434, 428992, 430371, 430513, 430656, 436626, 437056, 438563,
        438705, 444928, 446784, 453120, 454976
    };

    final int width;
    final int height;
    private final boolean fire;
    private final boolean horn;
    private final int[] offsets;
    private final int[] colors;
    private final byte[] stages;

    private final java.util.Map<WingTable, boolean[][]> coverage = new java.util.IdentityHashMap<>();

    boolean[] selection(WingTable mesh, int side) {
        boolean[][] pair = coverage.get(mesh);
        return pair == null ? null : pair[side < 0 ? 1 : 0];
    }

    public EmissionMask(boolean fire, boolean horn, int width, int height, int[] pixels) {
        this.fire = fire;
        this.horn = horn;
        this.width = width;
        this.height = height;
        int count = 0;
        for (int pixel : pixels) {
            if ((pixel >>> 24) != 0) {
                count++;
            }
        }
        offsets = new int[count];
        colors = new int[count];
        stages = new byte[count];
        int index = 0;
        for (int j = 0; j < pixels.length; j++) {
            if ((pixels[j] >>> 24) == 0) {
                continue;
            }
            offsets[index] = j;
            colors[index] = pixels[j];
            double v = (j / width + .5) / height;
            if (horn) {
                stages[index] = (byte) (v >= 57.0 / 64 ? -1 : 0);
            } else {
                int x = (int) ((j % width + .5) * 128 / width);
                stages[index] = nearest(x, (int) (v * 128));
            }
            index++;
        }
        if (!horn) {
            var rig = new WingRig(fire);
            for (WingTable mesh : fire ? WingTable.FIRE : WingTable.VOID) {
                rig.mesh = mesh;
                coverage.put(mesh, new boolean[][] {rig.coverage(1, this), rig.coverage(-1, this)});
            }
        }
    }

    // New pack details inherit the closest authored path on the same anatomical side.
    private byte nearest(int x, int y) {
        int distance = Integer.MAX_VALUE;
        int result = 0;
        for (int entry : fire ? SAMBARAN : VOID) {
            int pos = entry >>> 7;
            int column = pos % 128;
            if (column / 64 != x / 64) {
                continue;
            }
            int dx = column - x;
            int dy = pos / 128 - y;
            int d = dx * dx + dy * dy;
            if (d < distance) {
                distance = d;
                result = entry & 127;
                if (d == 0) {
                    break;
                }
            }
        }
        return (byte) result;
    }

    int size() {
        return colors.length;
    }

    int offset(int index) {
        return offsets[index];
    }

    int stage(int index) {
        return stages[index];
    }

    int color(int index, FlightEnergy.Frame frame, double accent) {
        int source = colors[index];
        int zone = stages[index];
        if (zone < 0) {
            return source;
        }
        double pulse = horn ? frame.head() : frame.wing();
        double energy = horn ? frame.energy() : frame.zone(zone);
        double gain = energy * (.25 + (horn ? 0 : accent));
        int red = channel(source >> 16 & 255, pulse, gain, energy * (fire ? 0 : .11));
        int green = channel(source >> 8 & 255, pulse, gain, energy * (fire ? .12 : .22));
        int blue = channel(source & 255, pulse, gain, energy * (fire ? .24 : 0));
        return (source & 0xFF000000) | red << 16 | green << 8 | blue;
    }

    private static int channel(int value, double pulse, double gain, double shift) {
        double base = value * pulse;
        double extra = base * gain + shift * (255 - value);
        return (int) Math.round(base + Math.min(extra, (255 - base) * .79));
    }
}
