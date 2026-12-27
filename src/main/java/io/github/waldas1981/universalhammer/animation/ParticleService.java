package io.github.waldas1981.universalhammer.animation;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.core.Geometry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Bounded particle primitives. No block or entity mutation is performed here. */
public final class ParticleService {
    private final HammerConfig config;
    private final double qualityMultiplier;

    public ParticleService(HammerConfig config) {
        this.config = config;
        this.qualityMultiplier = switch (config.particleQuality()) {
            case "low" -> 0.45;
            case "high" -> 1.5;
            default -> 1.0;
        };
    }

    public void spawn(Location location, Particle particle, int count) {
        if (location == null || location.getWorld() == null || particle == null || count <= 0) {
            return;
        }
        int scaled = Math.max(1, Math.min(64, (int) Math.ceil(count * qualityMultiplier)));
        location.getWorld().spawnParticle(particle, location, scaled, 0.08, 0.08, 0.08, 0.0);
    }

    public void exact(Location location, Particle particle) {
        if (location == null || location.getWorld() == null || particle == null) {
            return;
        }
        location.getWorld().spawnParticle(particle, location, 1, 0.0, 0.0, 0.0, 0.0);
    }

    public void ring(Location center, Particle particle, double radius, int segments) {
        if (center == null || center.getWorld() == null) {
            return;
        }
        int safeSegments = Math.max(4, Math.min(64, (int) Math.ceil(segments * qualityMultiplier)));
        List<Geometry.Point> points = Geometry.ring(center.getX(), center.getY(), center.getZ(), radius, safeSegments);
        for (Geometry.Point point : points) {
            exact(new Location(center.getWorld(), point.x(), point.y(), point.z()), particle);
        }
    }

    public void sphere(Location center, Particle particle, int count, double radius) {
        if (center == null || center.getWorld() == null || radius <= 0.0) {
            return;
        }
        int safeCount = Math.max(1, Math.min(48, (int) Math.ceil(count * qualityMultiplier)));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < safeCount; i++) {
            double theta = random.nextDouble(Math.PI * 2.0);
            double y = random.nextDouble(-1.0, 1.0);
            double horizontal = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            Location point = center.clone().add(Math.cos(theta) * horizontal * radius, y * radius,
                    Math.sin(theta) * horizontal * radius);
            exact(point, particle);
        }
    }

    /** A layered, bounded impact ring with a bright core and a softer accent. */
    public void shockwave(Location center, Particle core, Particle accent, double radius) {
        if (center == null || center.getWorld() == null || !Double.isFinite(radius) || radius <= 0.0) {
            return;
        }
        double safeRadius = Math.min(32.0, radius);
        ring(center, core, safeRadius, 48);
        ring(center.clone().add(0, 0.12, 0), accent, safeRadius * 0.82, 40);
        ring(center.clone().add(0, 0.24, 0), core, safeRadius * 0.58, 32);
        sphere(center, accent, 12, Math.min(1.5, safeRadius * 0.35));
    }

    /** A two-turn spiral used for charge-ups, vortices, and weapon auras. */
    public void spiral(Location center, Particle particle, double radius, double height, int segments, double phase) {
        if (center == null || center.getWorld() == null || particle == null || segments <= 0
                || !Double.isFinite(radius) || radius <= 0.0 || !Double.isFinite(height)) {
            return;
        }
        int safeSegments = Math.max(8, Math.min(96, (int) Math.ceil(segments * qualityMultiplier)));
        double safeRadius = Math.min(32.0, radius);
        double safeHeight = Geometry.clamp(height, -16.0, 16.0);
        double safePhase = Double.isFinite(phase) ? phase : 0.0;
        for (int i = 0; i <= safeSegments; i++) {
            double progress = (double) i / safeSegments;
            double angle = safePhase + progress * Math.PI * 4.0;
            double currentRadius = safeRadius * (1.0 - progress * 0.75);
            exact(center.clone().add(Math.cos(angle) * currentRadius, safeHeight * progress,
                    Math.sin(angle) * currentRadius), particle);
        }
    }

    /** Visual radial fractures only; this method never changes a block. */
    public void cracks(Location center, Particle particle, double radius, int rays) {
        if (center == null || center.getWorld() == null || particle == null || rays <= 0
                || !Double.isFinite(radius) || radius <= 0.0) {
            return;
        }
        int safeRays = Math.max(4, Math.min(16, (int) Math.ceil(rays * qualityMultiplier)));
        double safeRadius = Math.min(32.0, radius);
        Location origin = center.clone().add(0, 0.05, 0);
        for (int i = 0; i < safeRays; i++) {
            double angle = Math.PI * 2.0 * i / safeRays;
            Location end = center.clone().add(Math.cos(angle) * safeRadius, 0.05, Math.sin(angle) * safeRadius);
            beam(origin, end, particle, 8);
        }
    }

    public void beam(Location start, Location end, Particle particle, int segments) {
        if (start == null || end == null || start.getWorld() == null || !start.getWorld().equals(end.getWorld())) {
            return;
        }
        int safeSegments = Math.max(2, Math.min(64, segments));
        for (int i = 0; i <= safeSegments; i++) {
            double progress = (double) i / safeSegments;
            Location point = start.clone().add(end.clone().subtract(start).multiply(progress));
            exact(point, particle);
        }
    }

    public void column(Location base, Particle particle, double height, int segments) {
        if (base == null || base.getWorld() == null) {
            return;
        }
        int safeSegments = Math.max(2, Math.min(64, segments));
        for (int i = 0; i <= safeSegments; i++) {
            exact(base.clone().add(0, height * i / safeSegments, 0), particle);
        }
    }

    public void sound(Location location, Sound sound, float volume, float pitch) {
        if (location == null || location.getWorld() == null || sound == null) {
            return;
        }
        float safeVolume = (float) Geometry.clamp(volume, 0.0f, 10.0f);
        float safePitch = (float) Geometry.clamp(pitch, 0.1f, 2.0f);
        location.getWorld().playSound(location, sound, safeVolume, safePitch);
    }

    public double qualityMultiplier() {
        return qualityMultiplier;
    }
}
