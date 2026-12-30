package fenix.excalibur;

import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.SpongeAbsorbEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.world.StructureGrowEvent;

/** Nobody changes the shrine, administrators included: they undo it with the command. */
final class ShrineProtection implements Listener {
    private final Store store;

    ShrineProtection(Store store) {
        this.store = store;
    }

    private boolean isShrine(Block block) {
        ShrinePlace place = store.shrine();
        return place != null && place.contains(block);
    }

    private void protect(Cancellable event, Block block) {
        if (isShrine(block)) {
            event.setCancelled(true);
        }
    }

    private void protect(Cancellable event, Block block, Player player) {
        if (isShrine(block)) {
            event.setCancelled(true);
            if (player != null) {
                player.sendMessage(Text.gray("O santuário não pode ser alterado."));
            }
        }
    }

    /** First of all, so that plugins that fell trees or mine veins see it as cancelled. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        protect(event, event.getBlock(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        protect(event, event.getBlock(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        protect(event, event.getBlock(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        protect(event, event.getBlock(), event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHang(HangingPlaceEvent event) {
        protect(event, event.getEntity().getLocation().getBlock(), event.getPlayer());
    }

    /** Armor stands, boats, minecarts and end crystals. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent event) {
        protect(event, event.getEntity().getLocation().getBlock(), event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isShrine);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isShrine);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        if (isShrine(event.getBlock().getRelative(event.getDirection())) || movesShrine(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        if (movesShrine(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    private boolean movesShrine(List<Block> blocks, BlockFace direction) {
        return blocks.stream().anyMatch(block -> isShrine(block) || isShrine(block.getRelative(direction)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (event.getBlock().getBlockData() instanceof Directional dispenser) {
            protect(event, event.getBlock().getRelative(dispenser.getFacing()));
        }
    }

    /** Endermen, falling sand, the Wither, a hoe or an axe used on a block. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (isShrine(event.getToBlock()) || isShrine(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSponge(SpongeAbsorbEvent event) {
        event.getBlocks().removeIf(state -> isShrine(state.getBlock()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onTree(StructureGrowEvent event) {
        event.getBlocks().removeIf(state -> isShrine(state.getBlock()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        event.getBlocks().removeIf(state -> isShrine(state.getBlock()));
    }

    /** Snow, ice and the frost of enchanted boots. */
    @EventHandler(ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        protect(event, event.getBlock());
    }
}
