package fenix.excalibur;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Crafter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/** Blows, wear, loss, and everything the sword must not be turned into. */
final class SwordListener implements Listener {
    private static final double POWERLESS_DAMAGE = 1;
    private static final String RETURNED = "Sua Excalibur se perdeu e voltou para a pedra. Vá ao santuário para tirá-la de novo.";

    private final Excalibur excalibur;
    private final Wielding wielding;
    private final SpinAttack spin;
    private final Store store;
    private final Settings settings;

    SwordListener(Excalibur excalibur, Wielding wielding, SpinAttack spin, Store store, Settings settings) {
        this.excalibur = excalibur;
        this.wielding = wielding;
        this.spin = spin;
        this.store = store;
        this.settings = settings;
    }

    /** Early, so that plugins that scale the damage, such as Survival Fenix with thirst, also scale the bonus. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        boolean direct = event.getCause() == DamageCause.ENTITY_ATTACK;
        if (!direct && event.getCause() != DamageCause.ENTITY_SWEEP_ATTACK || spin.isStriking() || !(event.getDamager() instanceof Player player)) {
            return;
        }
        ItemStack sword = player.getInventory().getItemInMainHand();
        if (!excalibur.is(sword)) {
            return;
        }
        if (!wielding.answers(player, sword)) {
            event.setDamage(Math.min(event.getDamage(), POWERLESS_DAMAGE));
        } else if (direct && Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(event.getEntityType())) {
            // Hurried blows get less of it, as with the game's own enchantments.
            event.setDamage(event.getDamage() + excalibur.formOf(sword).undeadBonus() * player.getAttackCooldown());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent event) {
        ItemStack sword = event.getItem();
        if (!excalibur.is(sword) || !(sword.getItemMeta() instanceof Damageable meta) || !meta.hasMaxDamage()) {
            return;
        }
        int left = meta.getMaxDamage() - 1 - meta.getDamage();
        if (event.getDamage() < left) {
            return;
        }
        if (left <= 0) {
            event.setCancelled(true);
            return;
        }
        event.setDamage(left);
        event.getPlayer().playSound(event.getPlayer().getLocation(), Sound.ENTITY_ITEM_BREAK, 1, 0.7f);
        event.getPlayer().sendMessage(Text.red("A Excalibur ficou gasta e perdeu a força até ser consertada."));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(ItemSpawnEvent event) {
        if (excalibur.is(event.getEntity().getItemStack())) {
            event.getEntity().setInvulnerable(true);
            event.getEntity().setUnlimitedLifetime(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player) && excalibur.is(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    /** The void is the only place left where it can be lost. */
    @EventHandler
    public void onLoss(EntityRemoveEvent event) {
        boolean lost = switch (event.getCause()) {
            case OUT_OF_WORLD, DEATH, DESPAWN -> true;
            default -> false;
        };
        if (!lost || !(event.getEntity() instanceof Item item) || !excalibur.is(item.getItemStack())) {
            return;
        }
        ItemStack sword = item.getItemStack();
        if (store.giveBack(excalibur.ownerOf(sword), excalibur.numberOf(sword))) {
            Player owner = Bukkit.getPlayer(excalibur.ownerOf(sword));
            if (owner != null) {
                owner.sendMessage(Text.gold(RETURNED));
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Store.Owner owner = store.owners().get(event.getPlayer().getUniqueId());
        if (owner != null && owner.returned() && !store.hasSword(event.getPlayer())) {
            event.getPlayer().sendMessage(Text.gold(RETURNED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(PrepareItemCraftEvent event) {
        if (holdsSword(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Crafter crafter && holdsSword(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSmithing(PrepareSmithingEvent event) {
        if (holdsSword(event.getInventory())) {
            event.setResult(null);
        }
    }

    /** Alone it only loses its enchantments; joined with another sword, one of the two would be lost. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        boolean joining = event.getInventory().getUpperItem() != null && event.getInventory().getLowerItem() != null;
        if (joining && holdsSword(event.getInventory())) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSmelt(FurnaceSmeltEvent event) {
        if (excalibur.is(event.getSource())) {
            event.setCancelled(true);
        }
    }

    /** It can be repaired, enchanted and renamed, but not spent on another sword. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack result = event.getResult();
        boolean forbidden = excalibur.is(result) && result.getEnchantments().keySet().stream().anyMatch(this::isForbidden);
        if (forbidden || excalibur.is(event.getInventory().getSecondItem())) {
            event.setResult(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (excalibur.is(event.getItem())) {
            event.getEnchantsToAdd().keySet().removeIf(this::isForbidden);
        }
    }

    private boolean isForbidden(Enchantment enchantment) {
        NamespacedKey key = enchantment.getKey();
        return settings.forbiddenEnchantments().contains(key);
    }

    private boolean holdsSword(Inventory inventory) {
        return holdsSword(inventory.getContents());
    }

    private boolean holdsSword(ItemStack[] items) {
        for (ItemStack item : items) {
            if (excalibur.is(item)) {
                return true;
            }
        }
        return false;
    }
}
