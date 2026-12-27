package io.github.waldas1981.universalhammer.animation;

/** Small, deterministic easing functions shared by visual and gameplay timelines. */
public final class Easing {
    private Easing() {
    }

    public static double clamp01(double value) {
        if (Double.isNaN(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    public static double linear(double progress) {
        return clamp01(progress);
    }

    public static double easeInCubic(double progress) {
        double value = clamp01(progress);
        return value * value * value;
    }

    public static double easeOutCubic(double progress) {
        double value = clamp01(progress) - 1.0;
        return 1.0 + value * value * value;
    }

    public static double easeInOutCubic(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            return 4.0 * value * value * value;
        }
        double shifted = value * 2.0 - 2.0;
        return 1.0 + shifted * shifted * shifted * 0.5;
    }

    /** A bounded 0..1 pulse, useful for impact flashes and charge breathing. */
    public static double pulse(double progress) {
        return Math.sin(clamp01(progress) * Math.PI);
    }

    public static double lerp(double start, double end, double progress) {
        return start + (end - start) * clamp01(progress);
    }
}
