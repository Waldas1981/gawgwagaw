package io.github.waldas1981.universalhammer.core;

import java.util.ArrayList;
import java.util.List;

/** Small, server-independent math helpers shared by combat and effects. */
public final class Geometry {
    private Geometry() {
    }

    public record Point(double x, double y, double z) {
    }

    public static double clamp(double value, double minimum, double maximum) {
        if (minimum > maximum) {
            throw new IllegalArgumentException("minimum must not exceed maximum");
        }
        return Math.max(minimum, Math.min(maximum, value));
    }

    public static double lerp(double start, double end, double progress) {
        double t = clamp(progress, 0.0, 1.0);
        return start + (end - start) * t;
    }

    public static double distanceSquared(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return dx * dx + dy * dy + dz * dz;
    }

    public static boolean withinRadius(double x1, double y1, double z1, double x2, double y2, double z2, double radius) {
        if (radius < 0.0 || !Double.isFinite(radius)) {
            return false;
        }
        return distanceSquared(x1, y1, z1, x2, y2, z2) <= radius * radius;
    }

    public static Point ringPoint(double centerX, double centerY, double centerZ, double radius, double angleRadians) {
        return new Point(centerX + Math.cos(angleRadians) * radius, centerY, centerZ + Math.sin(angleRadians) * radius);
    }

    public static List<Point> ring(double centerX, double centerY, double centerZ, double radius, int segments) {
        if (segments < 4 || segments > 256) {
            throw new IllegalArgumentException("segments must be between 4 and 256");
        }
        if (!Double.isFinite(radius) || radius < 0.0 || radius > 64.0) {
            throw new IllegalArgumentException("radius must be between 0 and 64");
        }
        List<Point> points = new ArrayList<>(segments);
        for (int i = 0; i < segments; i++) {
            points.add(ringPoint(centerX, centerY, centerZ, radius, (Math.PI * 2.0 * i) / segments));
        }
        return List.copyOf(points);
    }

    public static double normalizeAngle(double angleRadians) {
        double fullTurn = Math.PI * 2.0;
        double normalized = angleRadians % fullTurn;
        return normalized < 0.0 ? normalized + fullTurn : normalized;
    }
}
