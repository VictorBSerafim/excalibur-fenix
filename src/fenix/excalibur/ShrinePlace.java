package fenix.excalibur;

import java.util.UUID;
import java.util.function.BiPredicate;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Where the shrine is. The coordinates are the middle of its floor; the box around it is what gets built and protected. */
record ShrinePlace(UUID world, String worldName, int x, int y, int z) {
    static ShrinePlace of(Block floor) {
        return new ShrinePlace(floor.getWorld().getUID(), floor.getWorld().getName(), floor.getX(), floor.getY(), floor.getZ());
    }

    boolean contains(Block block) {
        return Math.abs(block.getX() - x) <= Blueprint.RADIUS && Math.abs(block.getZ() - z) <= Blueprint.RADIUS
            && block.getY() >= y - Blueprint.DEPTH && block.getY() <= y + Blueprint.HEIGHT
            && block.getWorld().getUID().equals(world);
    }

    /** The block that holds the sword. */
    boolean isStone(Block block) {
        return block.getX() == x && block.getZ() == z && block.getY() == y + Blueprint.STONE_Y && block.getWorld().getUID().equals(world);
    }

    /** Null while the world is not loaded. */
    World loadedWorld() {
        return Bukkit.getWorld(world);
    }

    /** The middle of the top face of the stone. */
    Location top(World loaded) {
        return new Location(loaded, x + 0.5, y + Blueprint.STONE_Y + 1, z + 0.5);
    }

    boolean isLoaded() {
        World loaded = loadedWorld();
        return loaded != null && allChunks((chunkX, chunkZ) -> loaded.isChunkLoaded(chunkX, chunkZ));
    }

    /** No player has ever been near. The chunks must be loaded. */
    boolean isUnvisited() {
        World loaded = loadedWorld();
        return allChunks((chunkX, chunkZ) -> loaded.getChunkAt(chunkX, chunkZ).getInhabitedTime() == 0);
    }

    private boolean allChunks(BiPredicate<Integer, Integer> test) {
        for (int chunkX = x - Blueprint.RADIUS >> 4; chunkX <= x + Blueprint.RADIUS >> 4; chunkX++) {
            for (int chunkZ = z - Blueprint.RADIUS >> 4; chunkZ <= z + Blueprint.RADIUS >> 4; chunkZ++) {
                if (!test.test(chunkX, chunkZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Runs the action on the main thread, which does not wait for ground that nobody has visited yet. */
    void whenLoaded(Runnable action) {
        loadedWorld().getChunksAtAsync(x - Blueprint.RADIUS >> 4, z - Blueprint.RADIUS >> 4,
            x + Blueprint.RADIUS >> 4, z + Blueprint.RADIUS >> 4, false, action);
    }

    String label() {
        return x + ", " + y + ", " + z + " (" + worldName + ")";
    }
}
