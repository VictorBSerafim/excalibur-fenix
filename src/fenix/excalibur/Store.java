package fenix.excalibur;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * The shrine, who fought a dragon and who has a sword. It is one small file, replaced in a single step, so a crash leaves
 * either the old or the new one. Only the main thread uses it.
 *
 * <p>Each sword a player pulls has a higher number than the one before. The number is also kept in the player's own data,
 * which the server saves together with the inventory: after a crash the two always agree on whether the sword was handed over.
 * The awakening is kept in both places for the same reason.
 */
final class Store {
    /** How far the owner has come. It is about the player: a sword pulled again is as awake as the one that was lost. */
    enum Stage { PULLED, WORTHY, AWAKENED }

    /** {@code returned}: the sword went back to the stone, and the owner may pull it again. */
    record Owner(String name, int number, boolean returned, Stage stage) { }

    private final Path file;
    private final Path draft;
    private final Logger logger;
    private final NamespacedKey numberKey;
    private final NamespacedKey awakenedKey;
    private final Set<UUID> fighters = new HashSet<>();
    private final Map<UUID, Owner> owners = new HashMap<>();
    private ShrinePlace shrine;
    private boolean searchEnded;

    Store(Plugin plugin) throws IOException, InvalidConfigurationException {
        Files.createDirectories(plugin.getDataPath());
        file = plugin.getDataPath().resolve("dados.yml");
        draft = plugin.getDataPath().resolve("dados.tmp");
        logger = plugin.getLogger();
        numberKey = new NamespacedKey(plugin, "number");
        awakenedKey = new NamespacedKey(plugin, "awakened");
        if (Files.exists(file)) {
            load();
        }
    }

    private void load() throws IOException, InvalidConfigurationException {
        YamlConfiguration data = new YamlConfiguration();
        data.loadFromString(Files.readString(file));
        ConfigurationSection place = data.getConfigurationSection("shrine");
        if (place != null) {
            shrine = new ShrinePlace(UUID.fromString(place.getString("world", "")), place.getString("world-name", ""),
                place.getInt("x"), place.getInt("y"), place.getInt("z"));
        }
        searchEnded = shrine != null || data.getBoolean("search-ended");
        data.getStringList("fighters").forEach(id -> fighters.add(UUID.fromString(id)));
        ConfigurationSection list = data.getConfigurationSection("owners");
        for (String id : list == null ? List.<String>of() : list.getKeys(false)) {
            owners.put(UUID.fromString(id),
                new Owner(list.getString(id + ".name", ""), list.getInt(id + ".number"), list.getBoolean(id + ".returned"),
                    Stage.valueOf(list.getString(id + ".stage", Stage.PULLED.name()))));
        }
    }

    /** False when the disk refused it; the change then lasts only until the server stops. */
    private boolean save() {
        YamlConfiguration data = new YamlConfiguration();
        if (shrine != null) {
            data.set("shrine.world", shrine.world().toString());
            data.set("shrine.world-name", shrine.worldName());
            data.set("shrine.x", shrine.x());
            data.set("shrine.y", shrine.y());
            data.set("shrine.z", shrine.z());
        }
        data.set("search-ended", searchEnded);
        data.set("fighters", fighters.stream().map(UUID::toString).sorted().toList());
        owners.forEach((id, owner) -> {
            data.set("owners." + id + ".name", owner.name());
            data.set("owners." + id + ".number", owner.number());
            data.set("owners." + id + ".returned", owner.returned());
            data.set("owners." + id + ".stage", owner.stage().name());
        });
        try (FileChannel channel = FileChannel.open(draft, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer bytes = ByteBuffer.wrap(data.saveToString().getBytes(StandardCharsets.UTF_8));
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            channel.force(true);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not write " + draft, e);
            return false;
        }
        try {
            Files.move(draft, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not replace " + file, e);
            return false;
        }
    }

    /** Null when there is none. */
    ShrinePlace shrine() {
        return shrine;
    }

    boolean setShrine(ShrinePlace place) {
        ShrinePlace before = shrine;
        shrine = place;
        searchEnded = true;
        if (save()) {
            return true;
        }
        shrine = before;
        return false;
    }

    /** The plugin looks for a place by itself only once: not after a shrine was built, even if it was undone. */
    boolean searchEnded() {
        return searchEnded;
    }

    void endSearch() {
        searchEnded = true;
        save();
    }

    boolean isFighter(UUID player) {
        return fighters.contains(player);
    }

    void addFighters(Set<UUID> players) {
        if (fighters.addAll(players)) {
            save();
        }
    }

    Map<UUID, Owner> owners() {
        return owners;
    }

    boolean hasSword(Player player) {
        Owner owner = ownerFor(player);
        return owner != null && !owner.returned();
    }

    Stage stage(Player player) {
        Owner owner = ownerFor(player);
        return owner == null ? Stage.PULLED : owner.stage();
    }

    /** Null for who never pulled it. Catches up when the server stopped between saving the player and saving this file. */
    private Owner ownerFor(Player player) {
        PersistentDataContainer saved = player.getPersistentDataContainer();
        int number = saved.getOrDefault(numberKey, PersistentDataType.INTEGER, 0);
        boolean awakened = saved.getOrDefault(awakenedKey, PersistentDataType.BOOLEAN, false);
        Owner owner = owners.get(player.getUniqueId());
        boolean newer = number > (owner == null ? 0 : owner.number());
        if (newer || owner != null && awakened && owner.stage() != Stage.AWAKENED) {
            owner = new Owner(player.getName(), Math.max(number, owner == null ? 0 : owner.number()), !newer && owner.returned(),
                awakened ? Stage.AWAKENED : owner == null ? Stage.PULLED : owner.stage());
            owners.put(player.getUniqueId(), owner);
            save();
        }
        return owner;
    }

    int nextNumber(UUID player) {
        Owner owner = owners.get(player);
        return owner == null ? 1 : owner.number() + 1;
    }

    /** Call it right after the sword is in the inventory: the player goes to disk first, sword and number together. */
    void handedOver(Player player, int number) {
        player.getPersistentDataContainer().set(numberKey, PersistentDataType.INTEGER, number);
        player.saveData();
        Owner before = owners.get(player.getUniqueId());
        owners.put(player.getUniqueId(), new Owner(player.getName(), number, false, before == null ? Stage.PULLED : before.stage()));
        save();
    }

    /** False when it changes nothing. */
    boolean makeWorthy(UUID player) {
        Owner owner = owners.get(player);
        if (owner == null || owner.stage() != Stage.PULLED) {
            return false;
        }
        owners.put(player, new Owner(owner.name(), owner.number(), owner.returned(), Stage.WORTHY));
        save();
        return true;
    }

    /** Call it right after the sword changed and the star was spent, for the same reason as {@link #handedOver}. */
    void awakened(Player player) {
        player.getPersistentDataContainer().set(awakenedKey, PersistentDataType.BOOLEAN, true);
        player.saveData();
        Owner owner = owners.get(player.getUniqueId());
        owners.put(player.getUniqueId(), new Owner(player.getName(), owner.number(), owner.returned(), Stage.AWAKENED));
        save();
    }

    /** Lets the owner pull it again. False when this is not the sword the owner has now. */
    boolean giveBack(UUID player, int number) {
        Owner owner = owners.get(player);
        if (owner == null || owner.returned() || owner.number() != number) {
            return false;
        }
        owners.put(player, new Owner(owner.name(), number, true, owner.stage()));
        save();
        return true;
    }

    /** False for a sword that was replaced by a newer one. */
    boolean isLatest(UUID player, int number) {
        Owner owner = owners.get(player);
        return owner == null || number >= owner.number();
    }
}
