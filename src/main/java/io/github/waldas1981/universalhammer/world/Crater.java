package io.github.waldas1981.universalhammer.world;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * The stepped crater punched by {@code /hammer summon} — currently the only
 * terrain mutation in the plugin, reachable only through that admin-gated
 * test command. Abilities never change blocks.
 *
 * <p>Profile (horizontal distance from centre, blocks): under 1.5 digs 3
 * deep, under 2.5 digs 2, under {@link #RADIUS} digs 1, beyond that nothing.
 * Bedrock is never broken and digging stops above the world minimum height.
 */
public final class Crater {

    /** Horizontal radius (blocks) beyond which columns are untouched. */
    public static final double RADIUS = 3.0;

    private Crater() {
    }

    /** Dig depth for a column at horizontal distance {@code distance} from the centre. */
    public static int depthAt(double distance) {
        if (distance < 1.5) {
            return 3;
        }
        if (distance < 2.5) {
            return 2;
        }
        if (distance < RADIUS) {
            return 1;
        }
        return 0;
    }

    /**
     * Removes the crater profile around {@code surface} (a point on the
     * ground top face). Broken blocks drop nothing and trigger no physics.
     *
     * @return number of blocks removed
     */
    public static int apply(Location surface) {
        if (surface == null || surface.getWorld() == null) {
            return 0;
        }
        World world = surface.getWorld();
        int centerX = surface.getBlockX();
        int centerZ = surface.getBlockZ();
        int span = (int) Math.ceil(RADIUS);
        int removed = 0;
        for (int dx = -span; dx <= span; dx++) {
            for (int dz = -span; dz <= span; dz++) {
                int depth = depthAt(Math.hypot(dx, dz));
                if (depth == 0) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                int top = world.getHighestBlockAt(x, z).getY();
                for (int y = top; y > top - depth; y--) {
                    if (y <= world.getMinHeight()) {
                        break;
                    }
                    Block block = world.getBlockAt(x, y, z);
                    Material type = block.getType();
                    if (type == Material.BEDROCK || type.isAir()) {
                        continue;
                    }
                    block.setType(Material.AIR, false);
                    removed++;
                }
            }
        }
        return removed;
    }
}
