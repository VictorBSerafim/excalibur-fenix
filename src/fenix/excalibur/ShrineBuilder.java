package fenix.excalibur;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.LivingEntity;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;
import org.bukkit.util.BoundingBox;

/** Looks at the ground, builds the shrine and puts the ground back. */
final class ShrineBuilder {
    /** How far the ground may rise above the floor, or fall away below it. */
    private static final int MAX_SLOPE = 5;

    /**
     * What is in the way.
     *
     * @param refusals why it cannot be built here; empty when it can
     * @param built blocks that nature does not make, which someone may have placed, and how many of each
     * @param example where the first of those is, or null
     * @param regions regions of players that the shrine would touch
     */
    record Survey(List<String> refusals, Map<Material, Integer> built, Block example, List<String> regions) {
        boolean touchesPlayers() {
            return !built.isEmpty() || !regions.isEmpty();
        }
    }

    private static final Set<Material> NATURAL = natural();

    private final Map<Blueprint.Spot, BlockData> blocks = new HashMap<>();
    private final RegionAccess regions;
    private final File original;

    ShrineBuilder(File dataFolder, RegionAccess regions) {
        this.regions = regions;
        original = new File(dataFolder, "terreno-original.nbt");
        new Blueprint().blocks().forEach((spot, block) -> blocks.put(spot, Bukkit.createBlockData("minecraft:" + block)));
    }

    private static Set<Material> natural() {
        Set<Material> result = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.WATER, Material.LAVA, Material.GRAVEL, Material.CLAY,
            Material.SANDSTONE, Material.RED_SANDSTONE, Material.MOSSY_COBBLESTONE, Material.MOSS_CARPET, Material.PALE_MOSS_CARPET,
            Material.VINE, Material.GLOW_LICHEN, Material.SUGAR_CANE, Material.BAMBOO, Material.BAMBOO_SAPLING, Material.PUMPKIN,
            Material.MELON, Material.CACTUS, Material.SWEET_BERRY_BUSH, Material.BROWN_MUSHROOM, Material.RED_MUSHROOM,
            Material.BROWN_MUSHROOM_BLOCK, Material.RED_MUSHROOM_BLOCK, Material.MUSHROOM_STEM, Material.LILY_PAD, Material.BEE_NEST,
            Material.CALCITE, Material.DRIPSTONE_BLOCK, Material.POINTED_DRIPSTONE, Material.SNOW, Material.SNOW_BLOCK,
            Material.POWDER_SNOW, Material.COCOA, Material.AZALEA, Material.FLOWERING_AZALEA, Material.PINK_PETALS, Material.TERRACOTTA,
            Material.INFESTED_STONE, Material.INFESTED_DEEPSLATE, Material.MANGROVE_ROOTS, Material.PALE_HANGING_MOSS, Material.CREAKING_HEART,
            Material.RESIN_CLUMP, Material.OBSIDIAN, Material.MAGMA_BLOCK);
        for (Tag<Material> tag : List.of(Tag.DIRT, Tag.LOGS, Tag.LEAVES, Tag.FLOWERS, Tag.SAPLINGS, Tag.BASE_STONE_OVERWORLD, Tag.BASE_STONE_NETHER,
                Tag.SAND, Tag.ICE, Tag.REPLACEABLE, Tag.COAL_ORES, Tag.COPPER_ORES, Tag.IRON_ORES, Tag.GOLD_ORES, Tag.REDSTONE_ORES,
                Tag.LAPIS_ORES, Tag.DIAMOND_ORES, Tag.EMERALD_ORES)) {
            result.addAll(tag.getValues());
        }
        // Dug, stripped or squared off: somebody was here.
        result.removeIf(material -> material.name().startsWith("STRIPPED_") || material.name().endsWith("_WOOD") || material == Material.FIRE);
        return result;
    }

    private static boolean isNatural(Block block) {
        return NATURAL.contains(block.getType()) && !(block.getBlockData() instanceof Leaves leaves && leaves.isPersistent());
    }

    private static boolean isTree(Block block) {
        return Tag.LOGS.isTagged(block.getType()) || Tag.LEAVES.isTagged(block.getType());
    }

    private static BoundingBox box(ShrinePlace place) {
        return new BoundingBox(place.x() - Blueprint.RADIUS, place.y() - Blueprint.DEPTH, place.z() - Blueprint.RADIUS,
            place.x() + Blueprint.RADIUS + 1, place.y() + Blueprint.HEIGHT + 1, place.z() + Blueprint.RADIUS + 1);
    }

    /** Changes nothing. The chunks around must be loaded. */
    Survey survey(ShrinePlace place) {
        World world = place.loadedWorld();
        if (place.y() - Blueprint.DEPTH < world.getMinHeight() || place.y() + Blueprint.HEIGHT >= world.getMaxHeight()) {
            return new Survey(List.of("Aqui é alto ou baixo demais para o mundo."), Map.of(), null, List.of());
        }
        List<String> refusals = new ArrayList<>();
        Map<Material, Integer> built = new EnumMap<>(Material.class);
        Block example = null;
        Block container = null;
        boolean hole = false;
        boolean cliff = false;
        boolean tallTree = false;
        for (int x = -Blueprint.RADIUS; x <= Blueprint.RADIUS; x++) {
            for (int z = -Blueprint.RADIUS; z <= Blueprint.RADIUS; z++) {
                for (int y = -Blueprint.DEPTH; y <= Blueprint.HEIGHT; y++) {
                    Block block = world.getBlockAt(place.x() + x, place.y() + y, place.z() + z);
                    if (!isNatural(block)) {
                        built.merge(block.getType(), 1, Integer::sum);
                        example = example == null ? block : example;
                        container = container == null && block.getState(false) instanceof Container ? block : container;
                    }
                }
                if (Blueprint.covers(x, z)) {
                    Block floor = world.getBlockAt(place.x() + x, place.y(), place.z() + z);
                    hole |= depthOfGround(floor) > MAX_SLOPE;
                    for (int y = MAX_SLOPE + 1; y <= Blueprint.HEIGHT; y++) {
                        Block above = floor.getRelative(0, y, 0);
                        cliff |= above.isSolid() && !isTree(above);
                    }
                    int over = place.y() + Blueprint.HEIGHT + 1;
                    tallTree |= over < world.getMaxHeight() && Tag.LOGS.isTagged(world.getType(floor.getX(), over, floor.getZ()));
                }
            }
        }
        if (container != null) {
            refusals.add("Há um baú ou outro bloco que guarda itens em " + position(container) + ". Esvazie e retire antes.");
        }
        for (Entity entity : world.getNearbyEntities(box(place))) {
            if (entity instanceof Hanging || entity instanceof ArmorStand) {
                refusals.add("Há uma moldura, quadro ou suporte de armadura em " + position(entity.getLocation().getBlock()) + ". Retire antes.");
                break;
            }
        }
        if (hole) {
            refusals.add("O chão desce mais de " + MAX_SLOPE + " blocos em algum ponto. Escolha um lugar mais plano.");
        }
        if (cliff) {
            refusals.add("O terreno sobe mais de " + MAX_SLOPE + " blocos em algum ponto. Escolha um lugar mais plano.");
        }
        if (tallTree) {
            refusals.add("Há uma árvore mais alta que a construção, e o topo ficaria flutuando. Derrube-a ou escolha uma clareira.");
        }
        return new Survey(refusals, built, example, regions.regionsIn(world, box(place)));
    }

    static String position(Block block) {
        return block.getX() + ", " + block.getY() + ", " + block.getZ();
    }

    private static int depthOfGround(Block floor) {
        int depth = 0;
        while (depth <= MAX_SLOPE && !isGround(floor.getRelative(0, -depth, 0))) {
            depth++;
        }
        return depth;
    }

    /** The highest ground, under any tree. Null when there is none, or it is under water. The chunk must be loaded. */
    static Block surface(World world, int x, int z) {
        Block block = world.getHighestBlockAt(x, z);
        while (block.getY() > world.getMinHeight() && !isGround(block)) {
            if (block.isLiquid()) {
                return null;
            }
            block = block.getRelative(0, -1, 0);
        }
        return isGround(block) ? block : null;
    }

    private static boolean isGround(Block block) {
        return block.isSolid() && !isTree(block);
    }

    /** The ground as it is now goes to a file first; without it nothing is built. */
    void saveGround(ShrinePlace place) throws IOException {
        Structure ground = Bukkit.getStructureManager().createStructure();
        ground.fill(corner(place), new BlockVector(2 * Blueprint.RADIUS + 1, Blueprint.DEPTH + Blueprint.HEIGHT + 1, 2 * Blueprint.RADIUS + 1), false);
        Bukkit.getStructureManager().saveStructure(original, ground);
    }

    private static Location corner(ShrinePlace place) {
        return new Location(place.loadedWorld(), place.x() - Blueprint.RADIUS, place.y() - Blueprint.DEPTH, place.z() - Blueprint.RADIUS);
    }

    /** Places without block updates, so that nothing falls, flows or pops off while it is half done. */
    void build(ShrinePlace place) {
        World world = place.loadedWorld();
        for (int x = -Blueprint.RADIUS; x <= Blueprint.RADIUS; x++) {
            for (int z = -Blueprint.RADIUS; z <= Blueprint.RADIUS; z++) {
                if (!Blueprint.covers(x, z)) {
                    continue;
                }
                Block floor = world.getBlockAt(place.x() + x, place.y(), place.z() + z);
                for (int y = depthOfGround(floor) - 1; y > 0; y--) {
                    floor.getRelative(0, -y, 0).setType(Material.DIRT, false);
                }
                for (int y = -1; y <= Blueprint.HEIGHT; y++) {
                    BlockData block = blocks.get(new Blueprint.Spot(x, y, z));
                    if (block != null) {
                        floor.getRelative(0, y, 0).setBlockData(block, false);
                    } else if (y > 0) {
                        floor.getRelative(0, y, 0).setType(Material.AIR, false);
                    }
                }
            }
        }
        freeTrapped(place);
    }

    void restoreGround(ShrinePlace place) throws IOException {
        Structure ground = Bukkit.getStructureManager().loadStructure(original);
        Location corner = corner(place);
        for (BlockState state : ground.getPalettes().getFirst().getBlocks()) {
            state.copy(corner.clone().add(state.getX(), state.getY(), state.getZ())).update(true, false);
        }
        freeTrapped(place);
    }

    /** Whoever now stands inside a block goes to the nearest free height above it. */
    private static void freeTrapped(ShrinePlace place) {
        for (Entity entity : place.loadedWorld().getNearbyEntities(box(place))) {
            if (entity instanceof LivingEntity && !entity.isInsideVehicle()) {
                Location spot = entity.getLocation();
                int limit = place.y() + Blueprint.HEIGHT + 1;
                while (spot.getBlockY() <= limit && (!spot.getBlock().isPassable() || !spot.getBlock().getRelative(0, 1, 0).isPassable())) {
                    spot.setY(spot.getBlockY() + 1);
                }
                if (spot.getY() != entity.getLocation().getY()) {
                    entity.teleport(spot);
                }
            }
        }
    }
}
