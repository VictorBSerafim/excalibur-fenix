package fenix.excalibur;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wither;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Everyone who struck a Wither that died with their own Excalibur, blow or spin, has made the sword worthy of awakening. */
final class WitherTrial implements Listener {
    private final Store store;
    private final Excalibur excalibur;
    private final Wielding wielding;
    private final NamespacedKey wieldersKey;

    WitherTrial(Plugin plugin, Store store, Excalibur excalibur, Wielding wielding) {
        this.store = store;
        this.excalibur = excalibur;
        this.wielding = wielding;
        wieldersKey = new NamespacedKey(plugin, "wielders");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        boolean blow = event.getCause() == DamageCause.ENTITY_ATTACK || event.getCause() == DamageCause.ENTITY_SWEEP_ATTACK;
        if (!blow || !(event.getEntity() instanceof Wither wither) || !(event.getDamager() instanceof Player player) || event.getFinalDamage() <= 0) {
            return;
        }
        ItemStack sword = player.getInventory().getItemInMainHand();
        if (!excalibur.is(sword) || !excalibur.ownerOf(sword).equals(player.getUniqueId()) || wielding.refusal(player, sword) != null) {
            return;
        }
        List<String> wielders = new ArrayList<>(wielders(wither));
        String id = player.getUniqueId().toString();
        if (!wielders.contains(id)) {
            wielders.add(id);
            // Kept in the Wither itself, so the fight can go on after a restart.
            wither.getPersistentDataContainer().set(wieldersKey, PersistentDataType.LIST.strings(), wielders);
        }
    }

    private List<String> wielders(Wither wither) {
        return wither.getPersistentDataContainer().getOrDefault(wieldersKey, PersistentDataType.LIST.strings(), List.of());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Wither wither)) {
            return;
        }
        for (String id : wielders(wither)) {
            Player player = Bukkit.getPlayer(UUID.fromString(id));
            if (store.makeWorthy(UUID.fromString(id)) && player != null) {
                player.sendMessage(Text.gold("O Wither caiu diante da Excalibur. Leve-a na mão, com uma estrela do Nether, até a pedra do santuário para despertá-la."));
            }
        }
    }
}
