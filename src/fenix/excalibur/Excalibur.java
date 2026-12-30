package fenix.excalibur;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Creates and recognises the sword. It is told apart by plugin data, which survival players cannot forge. */
@SuppressWarnings("UnstableApiUsage")
final class Excalibur {
    /** Doesn't burn, can't be smelted, and has the usual speed and enchantments of a sword. */
    private static final Material BASE = Material.NETHERITE_SWORD;
    /** Its look without the texture pack. The netherite one would clash with the packs that change that sword. */
    private static final NamespacedKey PLAIN_MODEL = NamespacedKey.minecraft("iron_sword");
    private static final String PLAIN_TEXTURE = "excaliburfenix:excalibur";
    private static final String AWAKENED_TEXTURE = "excaliburfenix:awakened";
    private static final double BARE_HAND_DAMAGE = 1;

    private final Settings settings;
    private final NamespacedKey ownerKey;
    private final NamespacedKey numberKey;
    private final NamespacedKey awakenedKey;
    private final NamespacedKey cooldownGroup;

    Excalibur(Plugin plugin, Settings settings) {
        this.settings = settings;
        ownerKey = new NamespacedKey(plugin, "owner");
        numberKey = new NamespacedKey(plugin, "number");
        awakenedKey = new NamespacedKey(plugin, "awakened");
        cooldownGroup = new NamespacedKey(plugin, "spin");
    }

    /** What is seen in the stone. */
    ItemStack createModel(boolean awakened) {
        ItemStack item = new ItemStack(BASE);
        item.editMeta(meta -> {
            meta.setItemModel(PLAIN_MODEL);
            setTexture(meta, awakened);
        });
        return item;
    }

    private static void setTexture(ItemMeta meta, boolean awakened) {
        CustomModelDataComponent data = meta.getCustomModelDataComponent();
        data.setStrings(List.of(awakened ? AWAKENED_TEXTURE : PLAIN_TEXTURE));
        meta.setCustomModelDataComponent(data);
    }

    ItemStack create(UUID owner, String ownerName, int number, boolean awakened) {
        ItemStack item = createModel(awakened);
        item.editMeta(Damageable.class, meta -> {
            meta.setRarity(ItemRarity.EPIC);
            if (settings.durability() == 0) {
                meta.setUnbreakable(true);
            } else {
                meta.setMaxDamage(settings.durability());
            }
            setForm(meta, ownerName, awakened);
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(ownerKey, PersistentDataType.STRING, owner.toString());
            data.set(numberKey, PersistentDataType.INTEGER, number);
        });
        return item;
    }

    /** The same sword, with its enchantments, wear, number and the name given on an anvil. */
    void awaken(ItemStack sword, String ownerName) {
        sword.editMeta(meta -> {
            setTexture(meta, true);
            setForm(meta, ownerName, true);
        });
    }

    private void setForm(ItemMeta meta, String ownerName, boolean awakened) {
        Form form = settings.form(awakened);
        meta.itemName(Text.gold(awakened ? "Excalibur Desperta" : "Excalibur"));
        meta.setAttributeModifiers(attributes(form.damage()));
        // Its own group, so that the wait is drawn on this sword and not on every netherite sword.
        UseCooldownComponent cooldown = meta.getUseCooldown();
        cooldown.setCooldownSeconds(Math.max(form.spinCooldownTicks(), 1) / 20f);
        cooldown.setCooldownGroup(cooldownGroup);
        meta.setUseCooldown(cooldown);
        meta.lore(List.of(line("Mais forte contra mortos-vivos."), line("Botão direito: golpe giratório."),
            line((awakened ? "Despertada por " : "Tirada da pedra por ") + ownerName + ".")));
        meta.getPersistentDataContainer().set(awakenedKey, PersistentDataType.BOOLEAN, awakened);
    }

    private static Multimap<Attribute, AttributeModifier> attributes(double damage) {
        Multimap<Attribute, AttributeModifier> result = LinkedHashMultimap.create();
        for (Map.Entry<Attribute, AttributeModifier> entry : BASE.getDefaultAttributeModifiers(EquipmentSlot.HAND).entries()) {
            AttributeModifier modifier = entry.getValue();
            double amount = entry.getKey() == Attribute.ATTACK_DAMAGE ? damage - BARE_HAND_DAMAGE : modifier.getAmount();
            result.put(entry.getKey(), new AttributeModifier(modifier.getKey(), amount, modifier.getOperation(), modifier.getSlotGroup()));
        }
        return result;
    }

    private static Component line(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }

    boolean is(ItemStack item) {
        return item != null && item.getType() == BASE && item.getPersistentDataContainer().has(ownerKey);
    }

    boolean isAwakened(ItemStack sword) {
        return sword.getPersistentDataContainer().getOrDefault(awakenedKey, PersistentDataType.BOOLEAN, false);
    }

    Form formOf(ItemStack sword) {
        return settings.form(isAwakened(sword));
    }

    UUID ownerOf(ItemStack sword) {
        return UUID.fromString(sword.getPersistentDataContainer().getOrDefault(ownerKey, PersistentDataType.STRING, ""));
    }

    int numberOf(ItemStack sword) {
        return sword.getPersistentDataContainer().getOrDefault(numberKey, PersistentDataType.INTEGER, 0);
    }
}
