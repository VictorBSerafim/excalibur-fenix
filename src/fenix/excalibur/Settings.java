package fenix.excalibur;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

record Settings(Form plain, Form awakened, int durability, boolean ownerOnly, Set<NamespacedKey> forbiddenEnchantments,
                boolean needsWither, boolean announce, boolean findsGrove, int groveDistance) {
    private static final int TICKS_PER_SECOND = 20;

    static Settings from(ConfigurationSection config, Logger logger) {
        Set<NamespacedKey> forbidden = new HashSet<>();
        List<String> names = config.getStringList("espada.encantamentos-proibidos");
        for (String name : names) {
            NamespacedKey key = NamespacedKey.fromString(name);
            if (key == null) {
                logger.warning("Wrong name in espada.encantamentos-proibidos: " + name);
            } else {
                forbidden.add(key);
            }
        }
        return new Settings(
            form(config, "espada", "golpe-giratorio", logger),
            form(config, "espada-desperta", "espada-desperta.golpe-giratorio", logger),
            (int) number(config, "espada.durabilidade", 0, 1_000_000, logger),
            config.getBoolean("espada.so-o-dono-usa"),
            Set.copyOf(forbidden),
            config.getBoolean("espada-desperta.exige-derrotar-wither"),
            config.getBoolean("avisar-todos"),
            config.getBoolean("santuario.criar-sozinho"),
            (int) number(config, "santuario.distancia-maxima", 100, 50_000, logger));
    }

    private static Form form(ConfigurationSection config, String sword, String spin, Logger logger) {
        return new Form(
            number(config, sword + ".dano", 1, 100, logger),
            number(config, sword + ".bonus-contra-mortos-vivos", 0, 100, logger),
            number(config, spin + ".dano", 0, 100, logger),
            number(config, spin + ".alcance", 1, 8, logger),
            (int) Math.round(number(config, spin + ".espera", 0, 3600, logger) * TICKS_PER_SECOND));
    }

    Form form(boolean isAwakened) {
        return isAwakened ? awakened : plain;
    }

    private static double number(ConfigurationSection config, String path, double min, double max, Logger logger) {
        double value = config.getDouble(path);
        double valid = Math.clamp(value, min, max);
        if (value != valid) {
            logger.warning(path + " must be between " + min + " and " + max + "; using " + valid);
        }
        return valid;
    }
}
