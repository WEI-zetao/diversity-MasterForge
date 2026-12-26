package community.masterforge.util;

/**
 * Texture math on packed sRGB colors. Operations retain the base alpha byte
 * (also works for 0xRRGGBB). The tint is RGB only; strength is explicit.
 */
public final class Chroma {
    private Chroma() {}

    public enum Mode {
        NORMAL, MULTIPLY, SCREEN, LIGHTEN, DARKEN, DIVIDE, DIFFERENCE, OVERLAY, COLOR
    }

    public static int rgb(int red, int green, int blue) {
        return byteValue(red) << 16 | byteValue(green) << 8 | byteValue(blue);
    }

    public static int red(int color) {
        return color >>> 16 & 255;
    }

    public static int green(int color) {
        return color >>> 8 & 255;
    }

    public static int blue(int color) {
        return color & 255;
    }

    public static int mix(int base, int tint, double strength) {
        return blend(base, tint, Mode.NORMAL, strength);
    }

    public static int blend(int base, int tint, Mode mode) {
        return blend(base, tint, mode, 1.0);
    }

    /** Strength is clamped to [0, 1]. COLOR preserves the base luminosity. */
    public static int blend(int base, int tint, Mode mode, double strength) {
        if (!Double.isFinite(strength)) throw new IllegalArgumentException("Non-finite strength");
        double amount = Math.clamp(strength, 0.0, 1.0);
        double offset = 0;
        double scale = 1;
        if (mode == Mode.COLOR) {
            // W3C SetLum / ClipColor: shift to the target luminosity, then
            // contract the chroma around it until all channels fit in gamut.
            double target = luminosity(base);
            offset = target - luminosity(tint);
            double low = Math.min(red(tint), Math.min(green(tint), blue(tint))) + offset;
            double high = Math.max(red(tint), Math.max(green(tint), blue(tint))) + offset;
            if (low < 0) scale = target / (target - low);
            if (high > 255) scale = (255 - target) / (high - target);
            offset = target + (offset - target) * scale;
        }
        int result = base & 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            double a = base >>> shift & 255;
            double b = tint >>> shift & 255;
            double value = switch (mode) {
                case NORMAL -> b;
                case MULTIPLY -> a * b / 255;
                case SCREEN -> 255 - (255 - a) * (255 - b) / 255;
                case LIGHTEN -> Math.max(a, b);
                case DARKEN -> Math.min(a, b);
                case DIVIDE -> b == 0 ? 255 : Math.min(255, a * 255 / b);
                case DIFFERENCE -> Math.abs(a - b);
                case OVERLAY -> a < 128 ? 2 * a * b / 255 : 255 - 2 * (255 - a) * (255 - b) / 255;
                case COLOR -> b * scale + offset;
            };
            result |= byteValue((int) Math.round(a + amount * (value - a))) << shift;
        }
        return result;
    }

    private static double luminosity(int color) {
        return 0.30 * red(color) + 0.59 * green(color) + 0.11 * blue(color);
    }

    private static int byteValue(int value) {
        return Math.clamp(value, 0, 255);
    }
}
