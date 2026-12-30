package fenix.excalibur;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Everyone who hurt a dragon that died took part, the same rule Enderite Fenix uses for its scales. The game's own advancement
 * only goes to the player with the last blow, so here it only stands in for dragons killed before the plugin was installed.
 */
final class DragonFighters implements Listener {
    /** Beds and respawn anchors do not say who set them off, so the closest player this near gets the credit. */
    private static final double EXPLOSION_RANGE = 12;

    private final Store store;
    private final NamespacedKey fightersKey;

    DragonFighters(Plugin plugin, Store store) {
        this.store = store;
        fightersKey = new NamespacedKey(plugin, "fighters");
    }

    boolean tookPart(Player player) {
        if (store.isFighter(player.getUniqueId())) {
            return true;
        }
        Advancement killedDragon = Bukkit.getAdvancement(NamespacedKey.minecraft("end/kill_dragon"));
        return killedDragon != null && player.getAdvancementProgress(killedDragon).isDone();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon) || event.getFinalDamage() <= 0) {
            return;
        }
        Entity cause = event.getDamageSource().getCausingEntity();
        if (cause == null && event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            cause = closestPlayer(dragon);
        }
        if (cause instanceof Player player) {
            List<String> fighters = new ArrayList<>(fighters(dragon));
            String id = player.getUniqueId().toString();
            if (!fighters.contains(id)) {
                fighters.add(id);
                // Kept in the dragon itself, so the fight can go on after a restart.
                dragon.getPersistentDataContainer().set(fightersKey, PersistentDataType.LIST.strings(), fighters);
            }
        }
    }

    private static Player closestPlayer(EnderDragon dragon) {
        Player closest = null;
        double best = EXPLOSION_RANGE * EXPLOSION_RANGE;
        for (Player player : dragon.getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(dragon.getLocation());
            if (distance < best) {
                best = distance;
                closest = player;
            }
        }
        return closest;
    }

    private List<String> fighters(EnderDragon dragon) {
        return dragon.getPersistentDataContainer().getOrDefault(fightersKey, PersistentDataType.LIST.strings(), List.of());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon)) {
            return;
        }
        Set<UUID> fighters = new HashSet<>();
        fighters(dragon).forEach(id -> fighters.add(UUID.fromString(id)));
        store.addFighters(fighters);
        for (UUID id : fighters) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && store.shrine() != null && !store.hasSword(player)) {
                player.sendMessage(Text.gold("Você ajudou a derrotar o dragão. A Excalibur agora aceita sair da pedra para você."));
            }
        }
    }
}
