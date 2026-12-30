package io.github.emberbocor.mythbound.core.client.screen;

/** Panel-local model area and the two independent rows reserved for the title and controls. */
record PreviewLayout(int x, int y, int width, int height, boolean wizard) {
    static int wizardWidth(int available, int tabs) {
        int preferred = Math.round(available * 0.36F);
        return Math.clamp(available - tabs - 14, Math.round(available * 0.35F), preferred);
    }

    static int characterWidth(int available) {
        return Math.clamp(Math.round(available * 0.31F), 70, 144);
    }

    int modelY() {
        return y + (wizard ? (height >= 160 ? 33 : 22) : 3);
    }

    int modelWidth() {
        return width - 4;
    }

    int modelHeight() {
        return y + height - 27 - modelY();
    }

    boolean permanentZoom() {
        return width >= 88 && height >= 150;
    }

    int button() {
        return width >= 66 ? 18 : 16;
    }

    int buttonX(int index, int count) {
        int gap = width >= 66 ? 3 : 2;
        return x + (width - count * (button() + gap) + gap + 1) / 2 + index * (button() + gap);
    }

    int fit(boolean fire) {
        // M24-R1 G0 sweep, both sides with and without armor, including the stroke.
        // Measured diameters 72.97/80.40 and projected heights <= 53.85 at +/-35 degrees.
        // Keep a fixed allowance for idle phase and interpolation instead of chasing the tips.
        double span = fire ? 76 : 84;
        double tall = 56;
        return Math.clamp((int) Math.floor(100 * scale(100, span, tall) / scale(100, 24, 44)), 30, 100);
    }

    int buttonY() {
        return y + height - 5 - button();
    }

    float scale(double zoom, double span, double tall) {
        // Vanilla scales player model pixels by 15/16 before converting to blocks.
        double fit = Math.min((modelWidth() - 12) / span, (modelHeight() - 12) / tall);
        return (float) (fit * (16 / 0.9375) * zoom / 100);
    }
}
