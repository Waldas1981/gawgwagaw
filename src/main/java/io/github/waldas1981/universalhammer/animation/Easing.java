package io.github.waldas1981.universalhammer.animation;

/**
 * Small, deterministic easing functions shared by visual and gameplay timelines.
 *
 * <p>Inputs are always clamped to {@code [0, 1]} (NaN counts as 0). Outputs
 * of the back, elastic, and bounce families deliberately leave that range
 * mid-curve — overshoot and settle are the point of those curves.
 *
 * <p>The extended in/out/in-out set (quad, sine, quart, back, elastic,
 * bounce) is adapted from GeckoLib's {@code EasingType}
 * ({@code com.geckolib.animation.object.EasingType}, MIT © 2026 GeckoLib —
 * see {@code THIRD_PARTY.md}): base ease-in curves combined with GeckoLib's
 * {@code easeOut} ({@code 1 - f(1 - t)}) and {@code easeInOut} combinators,
 * following the easings.net function family. GeckoLib's adjustable bounce
 * (minimum of four parabolas) and cosine elastic are kept as implemented
 * there rather than the classic Penner variants.
 */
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

    // --- Quad family (GeckoLib:EasingType quadratic + combinators) ---

    public static double easeInQuad(double progress) {
        double value = clamp01(progress);
        return value * value;
    }

    public static double easeOutQuad(double progress) {
        double inverse = 1.0 - clamp01(progress);
        return 1.0 - inverse * inverse;
    }

    public static double easeInOutQuad(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            return 2.0 * value * value;
        }
        double shifted = -2.0 * value + 2.0;
        return 1.0 - (shifted * shifted) / 2.0;
    }

    // --- Sine family (GeckoLib:EasingType sine: 1 - cos(t * pi / 2)) ---

    public static double easeInSine(double progress) {
        return 1.0 - Math.cos(clamp01(progress) * Math.PI / 2.0);
    }

    public static double easeOutSine(double progress) {
        return Math.sin(clamp01(progress) * Math.PI / 2.0);
    }

    public static double easeInOutSine(double progress) {
        return (1.0 - Math.cos(Math.PI * clamp01(progress))) / 2.0;
    }

    // --- Quart family (GeckoLib:EasingType pow(4) + combinators) ---

    public static double easeInQuart(double progress) {
        double value = clamp01(progress);
        double squared = value * value;
        return squared * squared;
    }

    public static double easeOutQuart(double progress) {
        double inverse = 1.0 - clamp01(progress);
        double squared = inverse * inverse;
        return 1.0 - squared * squared;
    }

    public static double easeInOutQuart(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            double squared = value * value;
            return 8.0 * squared * squared;
        }
        double shifted = -2.0 * value + 2.0;
        double squared = shifted * shifted;
        return 1.0 - (squared * squared) / 2.0;
    }

    // --- Back family (GeckoLib:EasingType back, c = 1.70158) ---

    /** Ease-in back: dips below the start before accelerating. */
    public static double easeInBack(double progress) {
        return backIn(clamp01(progress));
    }

    /** Ease-out back: overshoots the target, then settles back onto it. */
    public static double easeOutBack(double progress) {
        return 1.0 - backIn(1.0 - clamp01(progress));
    }

    public static double easeInOutBack(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            return backIn(value * 2.0) / 2.0;
        }
        return 1.0 - backIn((1.0 - value) * 2.0) / 2.0;
    }

    private static double backIn(double progress) {
        double c = 1.70158;
        return progress * progress * ((c + 1.0) * progress - c);
    }

    // --- Elastic family (GeckoLib:EasingType elastic, cosine variant) ---

    public static double easeInElastic(double progress) {
        return elasticIn(clamp01(progress));
    }

    public static double easeOutElastic(double progress) {
        return 1.0 - elasticIn(1.0 - clamp01(progress));
    }

    public static double easeInOutElastic(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            return elasticIn(value * 2.0) / 2.0;
        }
        return 1.0 - elasticIn((1.0 - value) * 2.0) / 2.0;
    }

    private static double elasticIn(double progress) {
        double cosine = Math.cos(progress * Math.PI / 2.0);
        return 1.0 - cosine * cosine * cosine * Math.cos(progress * Math.PI);
    }

    // --- Bounce family (GeckoLib:EasingType bounce, adjustable form at n = 0.5) ---

    public static double easeInBounce(double progress) {
        return bounceIn(clamp01(progress));
    }

    public static double easeOutBounce(double progress) {
        return 1.0 - bounceIn(1.0 - clamp01(progress));
    }

    public static double easeInOutBounce(double progress) {
        double value = clamp01(progress);
        if (value < 0.5) {
            return bounceIn(value * 2.0) / 2.0;
        }
        return 1.0 - bounceIn((1.0 - value) * 2.0) / 2.0;
    }

    /** GeckoLib's bounce: the minimum of four parabolas (bounciness n = 0.5). */
    private static double bounceIn(double progress) {
        double n = 0.5;
        double one = 121.0 / 16.0 * progress * progress;
        double offset = progress - 6.0 / 11.0;
        double two = 121.0 / 4.0 * n * offset * offset + 1.0 - n;
        offset = progress - 9.0 / 11.0;
        double three = 121.0 * n * n * offset * offset + 1.0 - n * n;
        offset = progress - 10.5 / 11.0;
        double four = 484.0 * n * n * n * offset * offset + 1.0 - n * n * n;
        return Math.min(Math.min(one, two), Math.min(three, four));
    }
}
