package fenix.excalibur;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.time.Duration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * A click on the sword, and the few seconds until it is in the player's hands or, for who comes back with it, until it awakens.
 * Nothing is taken, given or recorded before the end, so a player who leaves halfway loses nothing.
 */
final class PullScene implements Listener {
    static final String HOW_TO_AWAKEN = "Para despertá-la, derrote um Wither usando-a e volte à pedra com ela na mão e uma estrela do Nether.";
    private static final int STEP_TICKS = 2;
    private static final int RISE_AT = 10;
    private static final int PULL_TICKS = 60;
    private static final int AWAKENING_TICKS = 100;
    /** When the sword in the stone changes, in the awakening. */
    private static final int CHANGE_AT = 60;
    private static final int BACK_IN_STONE_TICKS = 10;
    private static final double RISE = 1.3;
    private static final double MAX_DISTANCE = 6;

    private final Plugin plugin;
    private final Store store;
    private final Excalibur excalibur;
    private final Wielding wielding;
    private final DragonFighters fighters;
    private final ShrineSword shrineSword;
    private final Settings settings;
    private Player puller;
    private boolean awakening;
    private BukkitTask task;
    private int tick;

    PullScene(Plugin plugin, Store store, Excalibur excalibur, Wielding wielding, DragonFighters fighters, ShrineSword shrineSword,
              Settings settings) {
        this.plugin = plugin;
        this.store = store;
        this.excalibur = excalibur;
        this.wielding = wielding;
        this.fighters = fighters;
        this.shrineSword = shrineSword;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (shrineSword.isClickBox(event.getRightClicked())) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                click(event.getPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPunch(PrePlayerAttackEntityEvent event) {
        if (shrineSword.isClickBox(event.getAttacked())) {
            event.setCancelled(true);
            click(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClickStone(PlayerInteractEvent event) {
        ShrinePlace place = store.shrine();
        if (place != null && event.getAction() == Action.RIGHT_CLICK_BLOCK && place.isStone(event.getClickedBlock())) {
            event.setUseItemInHand(Event.Result.DENY);
            if (event.getHand() == EquipmentSlot.HAND) {
                click(event.getPlayer());
            }
        }
    }

    private void click(Player player) {
        if (player.equals(puller) || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        boolean brought = store.hasSword(player) && isOwn(player, player.getInventory().getItemInMainHand());
        Component refusal = refusal(player, brought);
        if (refusal != null) {
            player.sendMessage(refusal);
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_HIT, SoundCategory.BLOCKS, 1, 0.6f);
            return;
        }
        puller = player;
        awakening = brought;
        tick = 0;
        shrineSword.look(!awakening && store.stage(player) == Store.Stage.AWAKENED);
        World world = player.getWorld();
        world.playSound(store.shrine().top(world), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1, 0.8f);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::step, 1, STEP_TICKS);
    }

    private boolean isOwn(Player player, ItemStack item) {
        return excalibur.is(item) && excalibur.ownerOf(item).equals(player.getUniqueId());
    }

    /** Null when the player may do it now. */
    private Component refusal(Player player, boolean toAwaken) {
        Component refusal = toAwaken ? refusalToAwaken(player) : refusalToPull(player);
        if (refusal == null && puller != null && !puller.equals(player)) {
            return Text.gray(puller.getName() + " está com a espada da pedra. Tente de novo em alguns segundos.");
        }
        return refusal;
    }

    private Component refusalToAwaken(Player player) {
        ItemStack sword = player.getInventory().getItemInMainHand();
        if (!isOwn(player, sword)) {
            return Text.gray("Você guardou a Excalibur, e a luz se apagou. Fique com ela na mão até o fim.");
        }
        String weakness = wielding.refusal(player, sword);
        if (weakness != null) {
            return Text.red(weakness);
        }
        if (excalibur.isAwakened(sword)) {
            return Text.gold("Sua Excalibur já está desperta.");
        }
        if (settings.needsWither() && store.stage(player) == Store.Stage.PULLED) {
            return Text.gray("A Excalibur ainda dorme. " + HOW_TO_AWAKEN);
        }
        return starSlot(player) < 0 ? Text.gray("Falta uma estrela do Nether para despertar a Excalibur.") : null;
    }

    /** Only a plain star: the ones with a name or data may be special items of other plugins. */
    private static int starSlot(Player player) {
        ItemStack star = new ItemStack(Material.NETHER_STAR);
        ItemStack[] items = player.getInventory().getContents();
        for (int slot = 0; slot < items.length; slot++) {
            if (star.isSimilar(items[slot])) {
                return slot;
            }
        }
        return -1;
    }

    private Component refusalToPull(Player player) {
        if (store.hasSword(player)) {
            return Text.gray("Você já tirou a sua Excalibur. " + (store.stage(player) == Store.Stage.AWAKENED
                ? "A que ficou na pedra espera por outra pessoa." : HOW_TO_AWAKEN));
        }
        if (!fighters.tookPart(player)) {
            return Text.gray("A espada nem se mexe. Só quem ajudou a derrotar o dragão do End consegue tirá-la da pedra.");
        }
        if (player.getInventory().firstEmpty() < 0) {
            return Text.red("Libere um espaço no inventário para tirar a espada.");
        }
        return null;
    }

    private void step() {
        ShrinePlace place = store.shrine();
        World world = place.loadedWorld();
        if (!puller.isOnline() || puller.isDead() || !puller.getWorld().equals(world)
                || puller.getLocation().distanceSquared(place.top(world)) > MAX_DISTANCE * MAX_DISTANCE) {
            puller.sendMessage(Text.gray("Você se afastou, e a espada voltou para a pedra."));
            stop();
            return;
        }
        // The one thing that can be watched for: putting the sword away. The rest is looked at again in the end.
        if (awakening && !isOwn(puller, puller.getInventory().getItemInMainHand())) {
            puller.sendMessage(refusalToAwaken(puller));
            stop();
            return;
        }
        int lastTick = awakening ? AWAKENING_TICKS : PULL_TICKS;
        tick += STEP_TICKS;
        Location top = place.top(world);
        if (tick == RISE_AT) {
            shrineSword.raise(RISE, PULL_TICKS - RISE_AT);
            world.playSound(top, Sound.BLOCK_GRINDSTONE_USE, SoundCategory.BLOCKS, 0.7f, 0.5f);
        }
        double turn = tick * 0.35;
        double height = 1.8 * tick / lastTick;
        for (int side = 0; side < 2; side++) {
            double angle = turn + side * Math.PI;
            world.spawnParticle(Particle.END_ROD, top.clone().add(Math.cos(angle) * 0.8, height, Math.sin(angle) * 0.8), 1, 0, 0, 0, 0);
        }
        world.spawnParticle(Particle.ENCHANT, top.clone().add(0, 1, 0), 6, 0.3, 0.3, 0.3, 0.5);
        if (awakening && tick == CHANGE_AT) {
            shrineSword.look(true);
            world.spawnParticle(Particle.FLASH, top.clone().add(0, 2, 0), 1);
            world.spawnParticle(Particle.END_ROD, top.clone().add(0, 2, 0), 50, 0.2, 0.4, 0.2, 0.15);
            world.playSound(top, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1, 0.7f);
            world.playSound(top, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.BLOCKS, 0.4f, 1.4f);
        }
        if (tick >= lastTick) {
            finish(top);
        }
    }

    private void finish(Location top) {
        Player player = puller;
        stop();
        // The inventory and the rules may have changed since the click.
        Component refusal = refusal(player, awakening);
        if (refusal != null) {
            player.sendMessage(refusal);
        } else if (awakening) {
            awaken(player, top);
        } else {
            handOver(player, top);
        }
    }

    private void awaken(Player player, Location top) {
        PlayerInventory inventory = player.getInventory();
        int slot = starSlot(player);
        ItemStack stars = inventory.getItem(slot);
        inventory.setItem(slot, stars.getAmount() > 1 ? stars.asQuantity(stars.getAmount() - 1) : null);
        ItemStack sword = inventory.getItemInMainHand();
        excalibur.awaken(sword, player.getName());
        inventory.setItemInMainHand(sword);
        store.awakened(player);
        plugin.getLogger().info(player.getName() + " awakened Excalibur number " + excalibur.numberOf(sword));
        celebrate(player, top, "Excalibur Desperta", "A luz da espada agora é sua.", " despertou a Excalibur!");
    }

    private void handOver(Player player, Location top) {
        int number = store.nextNumber(player.getUniqueId());
        player.getInventory().addItem(excalibur.create(player.getUniqueId(), player.getName(), number, store.stage(player) == Store.Stage.AWAKENED));
        store.handedOver(player, number);
        plugin.getLogger().info(player.getName() + " pulled Excalibur number " + number);
        celebrate(player, top, "Excalibur", "A pedra reconheceu a sua coragem.", " tirou a Excalibur da pedra!");
    }

    private void celebrate(Player player, Location top, String title, String subtitle, String news) {
        World world = top.getWorld();
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, top.clone().add(0, 1.5, 0), 60, 0.3, 0.5, 0.3, 0.4);
        world.playSound(top, Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1, 1);
        world.playSound(top, Sound.ITEM_TRIDENT_RETURN, SoundCategory.PLAYERS, 1, 0.6f);
        player.showTitle(Title.title(Text.gold(title), Text.gray(subtitle),
            Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofSeconds(1))));
        if (settings.announce()) {
            Bukkit.broadcast(Text.gold(player.getName() + news));
        }
    }

    /** Also called when the shrine goes away or the server stops: the player just has to click again. */
    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
            puller = null;
            shrineSword.look(false);
            shrineSword.raise(0, BACK_IN_STONE_TICKS);
        }
    }
}
