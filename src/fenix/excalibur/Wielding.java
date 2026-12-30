package fenix.excalibur;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/** Whether the sword answers to the player who holds it. */
final class Wielding {
    private static final long MILLIS_BETWEEN_NOTICES = 15_000;

    private final Excalibur excalibur;
    private final Store store;
    private final Settings settings;
    private final Map<UUID, Long> lastNotice = new HashMap<>();

    Wielding(Excalibur excalibur, Store store, Settings settings) {
        this.excalibur = excalibur;
        this.store = store;
        this.settings = settings;
    }

    /** Tells the player why when it does not, but not on every blow. */
    boolean answers(Player player, ItemStack sword) {
        String reason = refusal(player, sword);
        if (reason == null) {
            return true;
        }
        tell(player, reason);
        return false;
    }

    /** At most one notice in a while. */
    void tell(Player player, String reason) {
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(player.getUniqueId());
        if (last == null || now - last >= MILLIS_BETWEEN_NOTICES) {
            lastNotice.put(player.getUniqueId(), now);
            player.sendMessage(Text.red(reason));
        }
    }

    /** Null when it answers. */
    String refusal(Player player, ItemStack sword) {
        UUID owner = excalibur.ownerOf(sword);
        if (settings.ownerOnly() && !owner.equals(player.getUniqueId())) {
            return "Esta Excalibur só obedece a quem a tirou da pedra.";
        }
        if (!store.isLatest(owner, excalibur.numberOf(sword))) {
            return "Esta Excalibur perdeu o poder: o dono tirou outra da pedra.";
        }
        if (isWornOut(sword)) {
            return "A Excalibur está gasta. Conserte com uma barra de netherite na bigorna, ou com Remendo.";
        }
        return null;
    }

    /** It stays at its last point instead of breaking. */
    static boolean isWornOut(ItemStack sword) {
        return sword.getItemMeta() instanceof Damageable meta && !meta.isUnbreakable() && meta.hasMaxDamage()
            && meta.getDamage() >= meta.getMaxDamage() - 1;
    }
}
