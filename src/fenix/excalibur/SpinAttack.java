package fenix.excalibur;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Boat;
import org.bukkit.entity.ComplexLivingEntity;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** The right click: one look around the player, at that moment only, that hurts monsters and nothing else. */
final class SpinAttack implements Listener {
    private static final double HEIGHT = 2;
    private static final double KNOCKBACK = 0.5;
    private static final int SWEEPS = 8;

    private final Excalibur excalibur;
    private final Wielding wielding;
    private boolean striking;

    SpinAttack(Excalibur excalibur, Wielding wielding) {
        this.excalibur = excalibur;
        this.wielding = wielding;
    }

    /** True while the damage being dealt comes from the spin. */
    boolean isStriking() {
        return striking;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent event) {
        // Clicks in the air always arrive as cancelled, so only the answer about the item matters.
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick() || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack sword = event.getItem();
        if (!excalibur.is(sword) || !isMeantAsAttack(event) || player.hasCooldown(sword) || !wielding.answers(player, sword)) {
            return;
        }
        Form form = excalibur.formOf(sword);
        player.setCooldown(sword, form.spinCooldownTicks());
        spin(player, form);
    }

    /** Opening a chest, raising a shield, eating or placing a torch from the other hand come first; sneaking spins anyway. */
    @SuppressWarnings("deprecation") // The list is not perfect, but there is no other way to know before the click is handled.
    private static boolean isMeantAsAttack(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (player.isSneaking()) {
            return true;
        }
        Block block = event.getClickedBlock();
        if (block != null && event.useInteractedBlock() != Event.Result.DENY && block.getType().isInteractable()) {
            return false;
        }
        ItemStack other = player.getInventory().getItemInOffHand();
        return other.isEmpty() || other.getType() == Material.TOTEM_OF_UNDYING;
    }

    private void spin(Player player, Form form) {
        player.swingMainHand();
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1, 0.7f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, SoundCategory.PLAYERS, 0.5f, 1.4f);
        Location middle = player.getLocation().add(0, 1, 0);
        for (int i = 0; i < SWEEPS; i++) {
            double angle = 2 * Math.PI * i / SWEEPS;
            double distance = form.spinRange() * 0.6;
            player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, middle.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance), 1);
        }
        boolean hit = false;
        striking = true;
        try {
            for (Entity entity : player.getNearbyEntities(form.spinRange(), HEIGHT, form.spinRange())) {
                if (isTarget(entity) && isInReach(player, entity, form.spinRange()) && player.hasLineOfSight(entity)) {
                    strike(player, (LivingEntity) entity, form.spinDamage());
                    hit = true;
                }
            }
        } finally {
            striking = false;
        }
        if (hit) {
            player.damageItemStack(EquipmentSlot.HAND, 1);
        }
    }

    private boolean isInReach(Player player, Entity entity, double range) {
        double distance = Math.hypot(entity.getX() - player.getX(), entity.getZ() - player.getZ());
        return distance <= range + entity.getWidth() / 2;
    }

    private void strike(Player player, LivingEntity target, double damage) {
        target.damage(damage,
            DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build());
        if (target.isValid()) {
            target.knockback(KNOCKBACK, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
    }

    /** The dragon is left out because its outline is far bigger than its body. */
    private static boolean isTarget(Entity entity) {
        if (!(entity instanceof Enemy) || !(entity instanceof LivingEntity living) || living.isDead() || entity instanceof ComplexLivingEntity) {
            return false;
        }
        boolean kept = living.isLeashed() || entity.getVehicle() instanceof Boat || entity.getVehicle() instanceof Minecart
            || entity instanceof Tameable pet && pet.isTamed()
            || entity instanceof ZombieVillager villager && villager.isConverting();
        boolean peaceful = (entity instanceof Enderman || entity instanceof PigZombie || entity instanceof Piglin)
            && ((Mob) entity).getTarget() == null;
        return !kept && !peaceful;
    }
}
