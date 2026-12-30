package fenix.excalibur;

import java.util.HashMap;
import java.util.Map;

/**
 * The shrine, block by block, around the middle of its floor: a raised stone in a round pool, inside a ring of eight pillars.
 * The north arch still stands and the south one has fallen. Everything is computed, so it is always the same building.
 */
final class Blueprint {
    static final int RADIUS = 8;
    static final int DEPTH = 6;
    static final int HEIGHT = 9;
    static final int STONE_Y = 2;

    private static final double EDGE = 8.4;
    private static final double INNER_FLOOR = 3.3;
    private static final double POOL = 5.4;
    private static final double RING = 6.3;
    /** x, z and height of each pillar. */
    private static final int[][] PILLARS = {
        {-3, -6, 5}, {3, -6, 5}, {6, -3, 3}, {6, 3, 2}, {3, 6, 5}, {-3, 6, 2}, {-6, 3, 5}, {-6, -3, 4}};

    record Spot(int x, int y, int z) { }

    private final Map<Spot, String> blocks = new HashMap<>();

    Blueprint() {
        floor();
        dais();
        pillars();
        plants();
        for (int x : new int[] {-4, 4}) {
            for (int z : new int[] {-4, 4}) {
                // Invisible, and bright enough that no monster spawns between the pillars.
                put(x, 3, z, "light[level=14]");
            }
        }
    }

    Map<Spot, String> blocks() {
        return blocks;
    }

    /** The building is round: the corners of the box keep their terrain. */
    static boolean covers(int x, int z) {
        return Math.hypot(x, z) <= EDGE;
    }

    private void floor() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (!covers(x, z)) {
                    continue;
                }
                double distance = Math.hypot(x, z);
                boolean path = Math.abs(x) <= 1 || Math.abs(z) <= 1;
                put(x, -1, z, distance <= RING ? masonry(x, -1, z) : "dirt");
                if (distance <= INNER_FLOOR || distance > POOL && distance <= RING) {
                    put(x, 0, z, masonry(x, 0, z));
                } else if (distance <= POOL) {
                    put(x, 0, z, path ? masonry(x, 0, z) : "water");
                } else if (path && noise(x, 0, z) < 0.8) {
                    put(x, 0, z, noise(x, 5, z) < 0.5 ? "mossy_cobblestone" : "gravel");
                } else {
                    put(x, 0, z, noise(x, 0, z) < 0.35 ? "moss_block" : "grass_block");
                }
            }
        }
    }

    private void dais() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double distance = Math.hypot(x, z);
                if (distance <= 2.3) {
                    put(x, 1, z, masonry(x, 1, z));
                } else if (Math.abs(x) == 2 && Math.abs(z) == 2) {
                    put(x, 1, z, "mossy_stone_brick_slab");
                } else if (distance <= INNER_FLOOR) {
                    String rises = z == 3 ? "north" : z == -3 ? "south" : x == 3 ? "west" : "east";
                    put(x, 1, z, (noise(x, 1, z) < 0.5 ? "stone_brick_stairs" : "mossy_stone_brick_stairs") + "[facing=" + rises + "]");
                }
            }
        }
        put(0, STONE_Y, 0, "mossy_cobblestone");
        put(1, STONE_Y, 0, "andesite");
        put(1, STONE_Y + 1, 0, "moss_carpet");
        put(-1, STONE_Y, 0, "mossy_cobblestone_stairs[facing=east]");
        put(0, STONE_Y, -1, "andesite_stairs[facing=south]");
        put(1, STONE_Y, -1, "mossy_cobblestone_slab");
    }

    private void pillars() {
        for (int[] pillar : PILLARS) {
            for (int y = 0; y <= pillar[2]; y++) {
                put(pillar[0], y, pillar[1], y == 1 ? "chiseled_stone_bricks" : masonry(pillar[0], y, pillar[1]));
            }
        }
        // The north arch.
        put(-2, 5, -6, "stone_brick_stairs[facing=west,half=top]");
        put(2, 5, -6, "mossy_stone_brick_stairs[facing=east,half=top]");
        for (int x = -3; x <= 3; x++) {
            put(x, 6, -6, x == 0 ? "chiseled_stone_bricks" : masonry(x, 6, -6));
        }
        put(-2, 7, -6, "mossy_stone_brick_slab");
        put(-1, 7, -6, "stone_brick_slab");
        put(0, 7, -6, "mossy_stone_brick_slab");
        put(3, 7, -6, "moss_carpet");
        put(0, 5, -6, "lantern[hanging=true]");
        // What is left of the south arch, and its rubble.
        put(2, 5, 6, "stone_brick_stairs[facing=east,half=top]");
        put(3, 6, 6, "cracked_stone_bricks");
        put(2, 6, 6, "mossy_stone_brick_slab");
        put(-3, 3, 6, "stone_brick_slab");
        put(-1, 1, 7, "cobblestone_slab");
        put(-2, 1, 6, "mossy_cobblestone");
        put(-2, 1, 7, "mossy_stone_brick_stairs[facing=north]");
        // The broken tops of the others.
        put(6, 4, -3, "mossy_stone_brick_stairs[facing=south]");
        put(6, 3, 3, "lantern");
        put(-6, 6, 3, "stone_brick_slab");
        put(-6, 5, -3, "lantern");
        for (int y = 3; y <= 5; y++) {
            put(-6, y, 4, "vine[north=true]");
        }
        put(7, 3, -3, "vine[west=true]");
        put(7, 2, -3, "vine[west=true]");
        put(3, 5, 7, "vine[north=true]");
        put(3, 4, 7, "vine[north=true]");
        put(-4, 5, -6, "vine[east=true]");
        put(-4, 4, -6, "vine[east=true]");
        put(-4, 3, -6, "vine[east=true]");
    }

    private void plants() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                String below = blocks.get(new Spot(x, 0, z));
                if (below == null || blocks.containsKey(new Spot(x, 1, z))) {
                    continue;
                }
                double roll = noise(x, 1, z);
                if (below.equals("water")) {
                    if (roll < 0.3) {
                        put(x, 1, z, "lily_pad");
                    }
                } else if (below.equals("grass_block") || below.equals("moss_block")) {
                    String plant = roll < 0.22 ? "short_grass" : roll < 0.32 ? "fern" : roll < 0.40 ? "lily_of_the_valley"
                        : roll < 0.46 ? "oxeye_daisy" : roll < 0.52 ? "cornflower" : roll < 0.60 ? "moss_carpet"
                        : roll < 0.65 ? "flowering_azalea" : null;
                    if (plant != null) {
                        put(x, 1, z, plant);
                    }
                }
            }
        }
    }

    private void put(int x, int y, int z, String block) {
        blocks.put(new Spot(x, y, z), block);
    }

    private static String masonry(int x, int y, int z) {
        double roll = noise(x, y, z);
        return roll < 0.38 ? "stone_bricks" : roll < 0.62 ? "mossy_stone_bricks" : roll < 0.74 ? "cracked_stone_bricks"
            : roll < 0.90 ? "mossy_cobblestone" : "cobblestone";
    }

    /** Between 0 and 1, and always the same for the same block. */
    private static double noise(int x, int y, int z) {
        long mixed = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        return (mixed >>> 40) / (double) (1 << 24);
    }
}
