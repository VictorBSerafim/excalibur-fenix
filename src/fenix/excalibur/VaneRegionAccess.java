package fenix.excalibur;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.oddlama.vane.regions.Regions;
import org.oddlama.vane.regions.region.Region;

/** Only reads vane's regions. */
final class VaneRegionAccess implements RegionAccess {
    private final Regions regions = (Regions) Bukkit.getPluginManager().getPlugin("vane-regions");

    @Override
    public List<String> regionsIn(World world, BoundingBox box) {
        List<String> names = new ArrayList<>();
        for (Region region : regions.all_regions()) {
            if (region.extent().world().equals(world.getUID())) {
                Block min = region.extent().min();
                Block max = region.extent().max();
                if (box.overlaps(new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1))) {
                    names.add(region.name());
                }
            }
        }
        return names;
    }
}
