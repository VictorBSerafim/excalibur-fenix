package fenix.excalibur;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExcaliburPlugin extends JavaPlugin implements Listener {
    private TexturePack texturePack;
    private PullScene scene;
    private ShrineSword shrineSword;

    /** An unreadable data file stops the plugin here, before anything could overwrite it. */
    @Override
    public void onEnable() {
        saveDefaultConfig();
        Store store;
        try {
            store = new Store(this);
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            throw new IllegalStateException("Could not read dados.yml", e);
        }
        try {
            texturePack = getConfig().getBoolean("texturas.enabled")
                ? TexturePack.from(Objects.requireNonNull(getConfig().getConfigurationSection("texturas"))) : null;
        } catch (IllegalArgumentException e) {
            getLogger().severe("Wrong value in config.yml, the texture is off: " + e.getMessage());
        }
        Settings settings = Settings.from(getConfig(), getLogger());
        RegionAccess regions = Bukkit.getPluginManager().isPluginEnabled("vane-regions") ? new VaneRegionAccess() : RegionAccess.NONE;
        Excalibur excalibur = new Excalibur(this, settings);
        Wielding wielding = new Wielding(excalibur, store, settings);
        SpinAttack spin = new SpinAttack(excalibur, wielding);
        DragonFighters fighters = new DragonFighters(this, store);
        shrineSword = new ShrineSword(store, excalibur);
        scene = new PullScene(this, store, excalibur, wielding, fighters, shrineSword, settings);
        for (Listener listener : List.of(this, spin, new SwordListener(excalibur, wielding, spin, store, settings), fighters,
                new WitherTrial(this, store, excalibur, wielding), shrineSword, scene, new ShrineProtection(store))) {
            Bukkit.getPluginManager().registerEvents(listener, this);
        }
        if (settings.ownerOnly()) {
            Bukkit.getPluginManager().registerEvents(new SwordLock(excalibur, wielding, store), this);
        }
        PluginCommand command = Objects.requireNonNull(getCommand("excalibur"));
        ShrineBuilder builder = new ShrineBuilder(getDataFolder(), regions);
        ExcaliburCommand executor = new ExcaliburCommand(this, store, fighters, builder, shrineSword, scene);
        command.setExecutor(executor);
        shrineSword.show();
        if (settings.findsGrove() && !store.searchEnded()) {
            new GroveSearch(this, store, builder, place -> executor.raise(Bukkit.getConsoleSender(), place),
                Bukkit.getWorlds().getFirst(), settings.groveDistance()).start();
        }
    }

    @Override
    public void onDisable() {
        if (scene != null) {
            scene.stop();
            shrineSword.hide();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (texturePack != null) {
            texturePack.offer(event.getPlayer());
        }
    }
}
