package fenix.excalibur;

import java.util.List;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;

interface RegionAccess {
    RegionAccess NONE = (world, box) -> List.of();

    /** The names of the players' regions that touch the box. */
    List<String> regionsIn(World world, BoundingBox box);
}
