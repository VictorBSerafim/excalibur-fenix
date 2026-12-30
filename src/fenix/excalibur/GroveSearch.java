package fenix.excalibur;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.IntStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.plugin.Plugin;

/**
 * Finds the cherry grove nearest to the world spawn and builds the shrine near its middle, once in the life of the world.
 *
 * <p>Biomes are computed from the seed on another thread, the way the game does it when it makes new chunks, so no ground is
 * loaded for that. Only then is the ground of the chosen grove looked at, one place per tick. A grove without a good place is
 * left for the next one. The search starts over if the server stops halfway.
 */
final class GroveSearch {
    private static final int SCAN_STEP = 16;
    /** Size of the squares a grove is measured in. */
    private static final int CELL = 8;
    private static final int MAX_CELLS = 100_000;
    /** Above any mountain, where only biomes of the surface are found. */
    private static final int BIOME_Y = 256;
    private static final int PLACE_STEP = 3;
    /** From the middle of the shrine, along each axis. */
    private static final int MARGIN = Blueprint.RADIUS + 4;
    /** How many places are tried around the middle, and then how many all over the grove. */
    private static final int TRIES = 300;

    private record Cell(int x, int z) {
        static Cell at(int blockX, int blockZ) {
            return new Cell(Math.floorDiv(blockX, CELL), Math.floorDiv(blockZ, CELL));
        }
    }

    private record Spot(int x, int z) {
        double distanceTo(double otherX, double otherZ) {
            return Math.hypot(x - otherX, z - otherZ);
        }
    }

    private final Plugin plugin;
    private final Store store;
    private final ShrineBuilder builder;
    private final Consumer<ShrinePlace> build;
    private final World world;
    private final BiomeProvider biomes;
    private final Spot spawn;
    private final int maxDistance;
    /** The grove of the spawn and those without a good place. Only the searching thread uses it, one search after the other. */
    private final Set<Cell> skipped = new HashSet<>();
    /** Every grove nearer than this to the spawn is among the skipped. */
    private double cleared;

    GroveSearch(Plugin plugin, Store store, ShrineBuilder builder, Consumer<ShrinePlace> build, World world, int maxDistance) {
        this.plugin = plugin;
        this.store = store;
        this.builder = builder;
        this.build = build;
        this.world = world;
        this.maxDistance = maxDistance;
        biomes = world.vanillaBiomeProvider();
        Location location = world.getSpawnLocation();
        spawn = new Spot(location.getBlockX(), location.getBlockZ());
    }

    void start() {
        plugin.getLogger().info("Looking for the cherry grove nearest to the spawn");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (isCherry(spawn.x(), spawn.z())) {
                skipped.addAll(groveAround(spawn));
            }
            searchNext();
        });
    }

    private void searchNext() {
        List<Spot> places = List.of();
        Spot found = nearestCherry();
        while (found != null) {
            Set<Cell> grove = groveAround(found);
            skipped.addAll(grove);
            cleared = found.distanceTo(spawn.x(), spawn.z());
            places = placesIn(grove);
            found = places.isEmpty() ? nearestCherry() : null;
        }
        List<Spot> result = places;
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (result.isEmpty()) {
                    store.endSearch();
                    plugin.getLogger().warning("No good cherry grove within " + maxDistance + " blocks of the spawn. Use /excalibur criar");
                } else {
                    tryPlace(result, 0);
                }
            });
        }
    }

    private boolean isCherry(int x, int z) {
        return biomes.getBiome(world, x, BIOME_Y, z) == Biome.CHERRY_GROVE;
    }

    /** Walks in growing squares around the spawn. Null when there is none left, or the server is stopping. */
    private Spot nearestCherry() {
        if (!biomes.getBiomes(world).contains(Biome.CHERRY_GROVE)) {
            return null;
        }
        Spot nearest = null;
        double distance = maxDistance;
        for (int ring = (int) (cleared / SCAN_STEP / Math.sqrt(2)); ring * SCAN_STEP <= distance && plugin.isEnabled(); ring++) {
            for (int along = -ring; along <= ring; along++) {
                for (int[] side : new int[][] {{along, -ring}, {along, ring}, {-ring, along}, {ring, along}}) {
                    Spot spot = new Spot(spawn.x() + side[0] * SCAN_STEP, spawn.z() + side[1] * SCAN_STEP);
                    double away = spot.distanceTo(spawn.x(), spawn.z());
                    if (away <= distance && !skipped.contains(Cell.at(spot.x(), spot.z())) && isCherry(spot.x(), spot.z())) {
                        nearest = spot;
                        distance = away;
                    }
                }
            }
        }
        return nearest;
    }

    private Set<Cell> groveAround(Spot start) {
        Cell first = Cell.at(start.x(), start.z());
        Set<Cell> grove = new HashSet<>(Set.of(first));
        Deque<Cell> open = new ArrayDeque<>(grove);
        while (!open.isEmpty() && grove.size() < MAX_CELLS) {
            Cell cell = open.poll();
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    Cell next = new Cell(cell.x() + x, cell.z() + z);
                    if (!grove.contains(next) && isCherry(next.x() * CELL + CELL / 2, next.z() * CELL + CELL / 2)) {
                        grove.add(next);
                        open.add(next);
                    }
                }
            }
        }
        return grove;
    }

    /** Trees must stand all around the shrine, so the edges are left out, and with them the groves that are only a few trees. */
    private static boolean isInside(Set<Cell> grove, int x, int z) {
        for (int sideX = -MARGIN; sideX <= MARGIN; sideX += MARGIN) {
            for (int sideZ = -MARGIN; sideZ <= MARGIN; sideZ += MARGIN) {
                if (!grove.contains(Cell.at(x + sideX, z + sideZ))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Those nearest to the middle of the grove come first. Of a large grove, only some of the others are kept. */
    private static List<Spot> placesIn(Set<Cell> grove) {
        double middleX = grove.stream().mapToInt(Cell::x).average().orElseThrow() * CELL + CELL / 2.0;
        double middleZ = grove.stream().mapToInt(Cell::z).average().orElseThrow() * CELL + CELL / 2.0;
        List<Spot> places = new ArrayList<>();
        for (Cell cell : grove) {
            for (int x = Math.ceilDiv(cell.x() * CELL, PLACE_STEP) * PLACE_STEP; x < (cell.x() + 1) * CELL; x += PLACE_STEP) {
                for (int z = Math.ceilDiv(cell.z() * CELL, PLACE_STEP) * PLACE_STEP; z < (cell.z() + 1) * CELL; z += PLACE_STEP) {
                    if (isInside(grove, x, z)) {
                        places.add(new Spot(x, z));
                    }
                }
            }
        }
        places.sort(Comparator.comparingDouble(place -> place.distanceTo(middleX, middleZ)));
        int step = Math.max(1, Math.ceilDiv(places.size() - TRIES, TRIES));
        return IntStream.range(0, places.size()).filter(i -> i < TRIES || i % step == 0).mapToObj(places::get).toList();
    }

    private void tryPlace(List<Spot> places, int index) {
        if (store.searchEnded()) {
            return;
        }
        if (index == places.size()) {
            plugin.getLogger().info("The grove around " + places.getFirst().x() + ", " + places.getFirst().z() + " is too steep, small or built up");
            Bukkit.getScheduler().runTaskAsynchronously(plugin, this::searchNext);
            return;
        }
        Spot spot = places.get(index);
        new ShrinePlace(world.getUID(), world.getName(), spot.x(), 0, spot.z()).whenLoaded(() -> {
            try {
                Block floor = ShrineBuilder.surface(world, spot.x(), spot.z());
                if (!store.searchEnded() && floor != null && isGood(ShrinePlace.of(floor))) {
                    build.accept(ShrinePlace.of(floor));
                    return;
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "The search for a cherry grove stopped", e);
                return;
            }
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> tryPlace(places, index + 1));
            }
        });
    }

    private boolean isGood(ShrinePlace place) {
        ShrineBuilder.Survey survey = builder.survey(place);
        if (!survey.refusals().isEmpty() || !survey.regions().isEmpty()) {
            return false;
        }
        // Some data packs grow trees with blocks of bark. Where nobody has ever been, nobody placed them.
        return survey.built().isEmpty()
            || survey.built().keySet().stream().allMatch(material -> material.name().endsWith("_WOOD")) && place.isUnvisited();
    }
}
