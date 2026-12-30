package fenix.excalibur;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Keeps each sword within reach of its owner only.
 *
 * <p>It is not enough that nobody else can take it: whoever carried away the chest, shulker box or bundle with the sword would
 * keep it from the owner. So it is never stored in a container, except the owner's ender chest. The game and other plugins may
 * still put it in one, such as a chest with the items of a dead player, and from there only the owner takes it.
 */
final class SwordLock implements Listener {
    private static final String NOT_STORED = "A Excalibur só pode ser guardada com você ou no seu baú do fim.";

    private final Excalibur excalibur;
    private final Wielding wielding;
    private final Store store;

    SwordLock(Excalibur excalibur, Wielding wielding, Store store) {
        this.excalibur = excalibur;
        this.wielding = wielding;
        this.store = store;
    }

    private boolean isForeign(Player player, ItemStack item) {
        return excalibur.is(item) && !excalibur.ownerOf(item).equals(player.getUniqueId());
    }

    private void refuseToGive(Player player, ItemStack sword) {
        Store.Owner owner = store.owners().get(excalibur.ownerOf(sword));
        wielding.tell(player, owner == null ? "Só o dono pode pegar esta Excalibur." : "Só " + owner.name() + " pode pegar esta Excalibur.");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack item = event.getItem().getItemStack();
        if (event.getEntity() instanceof Player player && isForeign(player, item)) {
            event.setCancelled(true);
            refuseToGive(player, item);
        }
    }

    /** Hoppers, and minecarts with one. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent event) {
        if (excalibur.is(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        ItemStack clicked = event.getCurrentItem();
        boolean inTop = event.getClickedInventory() == top;
        if (inTop && isForeign(player, clicked)) {
            event.setCancelled(true);
            refuseToGive(player, clicked);
            return;
        }
        ItemStack stored = inTop ? placedBy(event, player.getInventory()) : event.isShiftClick() ? clicked : null;
        if (excalibur.is(stored) && !mayHold(top) || isBundling(event.getCursor(), clicked) || isBundling(clicked, event.getCursor())) {
            event.setCancelled(true);
            wielding.tell(player, NOT_STORED);
        }
    }

    private static ItemStack placedBy(InventoryClickEvent event, PlayerInventory own) {
        return switch (event.getClick()) {
            case NUMBER_KEY -> own.getItem(event.getHotbarButton());
            case SWAP_OFFHAND -> own.getItemInOffHand();
            default -> event.getCursor();
        };
    }

    private boolean isBundling(ItemStack sword, ItemStack bundle) {
        return bundle != null && Tag.ITEMS_BUNDLES.isTagged(bundle.getType()) && excalibur.is(sword);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (excalibur.is(event.getOldCursor()) && !mayHold(top) && event.getRawSlots().stream().anyMatch(slot -> slot < top.getSize())) {
            event.setCancelled(true);
            wielding.tell((Player) event.getWhoClicked(), NOT_STORED);
        }
    }

    /** The ender chest, also the larger ones of Chestpack Fenix, and the blocks that give everything back when they are closed. */
    private static boolean mayHold(Inventory inventory) {
        return inventory.getHolder(false) instanceof Player || switch (inventory.getType()) {
            case ENDER_CHEST, CRAFTING, WORKBENCH, ANVIL, ENCHANTING, GRINDSTONE, SMITHING, STONECUTTER, LOOM, CARTOGRAPHY,
                MERCHANT, BEACON -> true;
            default -> false;
        };
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        ItemStack held = event.getArmorStandItem();
        if (isForeign(event.getPlayer(), held)) {
            event.setCancelled(true);
            refuseToGive(event.getPlayer(), held);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAllay(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Allay && excalibur.is(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPot(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock().getType() == Material.DECORATED_POT
            && excalibur.is(event.getItem())) {
            event.setUseInteractedBlock(Result.DENY);
        }
    }
}
