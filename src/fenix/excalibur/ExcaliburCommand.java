package fenix.excalibur;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

final class ExcaliburCommand implements TabExecutor {
    private static final String ADMIN = "excaliburfenix.admin";
    private static final String CONFIRM_LOSS = "apagar-construcoes";
    private static final List<String> ADMIN_ACTIONS = List.of("criar", "desfazer", "confirmar", "cancelar", "info", "permitir", "devolver");
    private static final long CONFIRMATION_MILLIS = 60_000;
    private static final int OUTLINE_SECONDS = 20;
    private static final int LISTED_MATERIALS = 6;
    /** Up to seven digits, which is well inside the largest world. */
    private static final String COORDINATE = "-?\\d{1,7}";

    /** What the player, or the console, was asked to confirm. {@code place} is null when it is about undoing. */
    private record Request(String asker, ShrinePlace place, long expiresAt) { }

    private final Plugin plugin;
    private final Store store;
    private final DragonFighters fighters;
    private final ShrineBuilder builder;
    private final ShrineSword sword;
    private final PullScene scene;
    private Request request;

    ExcaliburCommand(Plugin plugin, Store store, DragonFighters fighters, ShrineBuilder builder, ShrineSword sword, PullScene scene) {
        this.plugin = plugin;
        this.store = store;
        this.fighters = fighters;
        this.builder = builder;
        this.sword = sword;
        this.scene = scene;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sender.hasPermission(ADMIN) && ADMIN_ACTIONS.contains(action)) {
            administer(sender, action, args);
        } else if (sender instanceof Player player) {
            status(player);
        } else {
            sender.sendMessage("/excalibur info | criar <x> <z> | desfazer | permitir <jogador> | devolver <jogador>");
        }
        return true;
    }

    private void status(Player player) {
        if (store.hasSword(player)) {
            player.sendMessage(Text.gold(switch (store.stage(player)) {
                case PULLED -> "Você já tirou a sua Excalibur da pedra. " + PullScene.HOW_TO_AWAKEN;
                case WORTHY -> "Sua Excalibur pode despertar. Leve-a na mão, com uma estrela do Nether, até a pedra do santuário.";
                case AWAKENED -> "Sua Excalibur está desperta.";
            }));
        } else if (fighters.tookPart(player)) {
            player.sendMessage(Text.gold("Você ajudou a derrotar o dragão. A Excalibur espera por você no santuário."));
        } else {
            player.sendMessage(Text.gray("A Excalibur está cravada em um santuário na floresta. Só quem ajudou a derrotar o dragão do End consegue tirá-la."));
        }
        if (player.hasPermission(ADMIN)) {
            player.sendMessage(Text.gray("Administração: /excalibur " + String.join(" | ", ADMIN_ACTIONS)));
        }
    }

    private void administer(CommandSender sender, String action, String[] args) {
        switch (action) {
            case "info" -> info(sender);
            case "permitir" -> allow(sender, args);
            case "devolver" -> giveBack(sender, args);
            case "criar" -> chooseGround(sender, args);
            case "desfazer" -> askToUndo(sender);
            case "confirmar" -> confirm(sender, args.length > 1 && args[1].equalsIgnoreCase(CONFIRM_LOSS));
            default -> {
                request = null;
                sender.sendMessage(Text.gray("Cancelado. Nada mudou."));
            }
        }
    }

    private void info(CommandSender sender) {
        ShrinePlace place = store.shrine();
        sender.sendMessage(Text.gold(place == null ? "Ainda não há santuário." : "Santuário em " + place.label() + "."));
        store.owners().values().stream().sorted(Comparator.comparing(Store.Owner::name, String.CASE_INSENSITIVE_ORDER))
            .forEach(owner -> sender.sendMessage(Text.gray("- " + owner.name() + (owner.returned() ? ": pode tirar outra" : ": tem a espada")
                + (owner.stage() == Store.Stage.AWAKENED ? ", desperta" : owner.stage() == Store.Stage.WORTHY ? ", pronta para despertar" : "")
                + (owner.number() > 1 ? " (nº " + owner.number() + ")" : ""))));
    }

    private void allow(CommandSender sender, String[] args) {
        OfflinePlayer player = args.length == 2 ? Bukkit.getOfflinePlayerIfCached(args[1]) : null;
        if (player == null) {
            sender.sendMessage(Text.gray(args.length == 2 ? args[1] + " nunca entrou no servidor." : "/excalibur permitir <jogador>"));
            return;
        }
        store.addFighters(Set.of(player.getUniqueId()));
        plugin.getLogger().info(sender.getName() + " allowed " + args[1] + " to pull the sword");
        sender.sendMessage(Text.gray(args[1] + " agora conta como quem ajudou a derrotar o dragão."));
    }

    private void giveBack(CommandSender sender, String[] args) {
        Map.Entry<UUID, Store.Owner> found = args.length != 2 ? null : store.owners().entrySet().stream()
            .filter(entry -> entry.getValue().name().equalsIgnoreCase(args[1])).findFirst().orElse(null);
        if (found == null) {
            sender.sendMessage(Text.gray(args.length == 2 ? args[1] + " não tirou nenhuma Excalibur." : "/excalibur devolver <jogador>"));
        } else if (store.giveBack(found.getKey(), found.getValue().number())) {
            plugin.getLogger().info(sender.getName() + " let " + args[1] + " pull the sword again");
            sender.sendMessage(Text.gray(found.getValue().name() + " pode tirar outra Excalibur. Quando fizer isso, a antiga perde o poder."));
        } else {
            sender.sendMessage(Text.gray(found.getValue().name() + " já pode tirar outra."));
        }
    }

    /** Where the player stands, or the surface at the given x and z. */
    private void chooseGround(CommandSender sender, String[] args) {
        request = null;
        if (store.shrine() != null) {
            sender.sendMessage(Text.red("Já existe um santuário em " + store.shrine().label() + ". Desfaça aquele primeiro."));
            return;
        }
        if (args.length == 1 && sender instanceof Player player) {
            // Half blocks and carpets leave the feet inside the block that is stood on, so this looks from a little higher.
            askToBuild(sender, ShrinePlace.of(player.getLocation().add(0, 0.6, 0).getBlock().getRelative(0, -1, 0)));
            return;
        }
        if (args.length != 3 || !args[1].matches(COORDINATE) || !args[2].matches(COORDINATE)) {
            sender.sendMessage(Text.gray("/excalibur criar <x> <z>"));
            return;
        }
        World world = sender instanceof Player player ? player.getWorld() : Bukkit.getWorlds().getFirst();
        ShrinePlace column = new ShrinePlace(world.getUID(), world.getName(), Integer.parseInt(args[1]), 0, Integer.parseInt(args[2]));
        sender.sendMessage(Text.gray("Carregando o terreno..."));
        column.whenLoaded(() -> {
            Block floor = ShrineBuilder.surface(world, column.x(), column.z());
            if (floor == null) {
                sender.sendMessage(Text.red("Não há chão seco nesse ponto. Escolha outro."));
            } else {
                askToBuild(sender, ShrinePlace.of(floor));
            }
        });
    }

    private void askToBuild(CommandSender sender, ShrinePlace place) {
        ShrineBuilder.Survey survey = survey(sender, place);
        if (survey == null) {
            return;
        }
        sender.sendMessage(Text.gold("O santuário ocuparia 17 x 17 blocos, com a espada em " + place.label() + "."));
        sender.sendMessage(Text.gray("Árvores e plantas do círculo saem. O terreno de agora fica guardado, e /excalibur desfazer o traz de volta."));
        String answer = "/excalibur confirmar";
        if (survey.touchesPlayers()) {
            sender.sendMessage(warning(survey));
            answer += " " + CONFIRM_LOSS;
        }
        sender.sendMessage(Text.gold("Para construir, use " + answer + " em até 1 minuto."));
        request = new Request(sender.getName(), place, System.currentTimeMillis() + CONFIRMATION_MILLIS);
        if (sender instanceof Player player) {
            outline(player, place);
        }
    }

    /** Null, and the player already knows why, when it cannot be built there. */
    private ShrineBuilder.Survey survey(CommandSender sender, ShrinePlace place) {
        if (!place.isLoaded()) {
            sender.sendMessage(Text.red("O terreno em volta ainda está carregando. Tente de novo em alguns segundos."));
            return null;
        }
        ShrineBuilder.Survey survey = builder.survey(place);
        if (!survey.refusals().isEmpty()) {
            sender.sendMessage(Text.red("Não dá para construir aqui:"));
            survey.refusals().forEach(reason -> sender.sendMessage(Text.gray("- " + reason)));
            return null;
        }
        return survey;
    }

    private static Component warning(ShrineBuilder.Survey survey) {
        Component text = Text.red("ATENÇÃO: isto parece ser de jogadores.");
        if (!survey.built().isEmpty()) {
            text = text.append(Text.red(" Blocos que a natureza não cria: " + survey.built().entrySet().stream()
                .sorted(Map.Entry.<org.bukkit.Material, Integer>comparingByValue().reversed()).limit(LISTED_MATERIALS)
                .map(entry -> entry.getValue() + " " + entry.getKey().getKey().getKey()).collect(Collectors.joining(", "))
                + ", o primeiro em " + ShrineBuilder.position(survey.example()) + "."));
        }
        if (!survey.regions().isEmpty()) {
            text = text.append(Text.red(" Regiões: " + String.join(", ", survey.regions()) + "."));
        }
        return text;
    }

    private void askToUndo(CommandSender sender) {
        request = null;
        if (store.shrine() == null) {
            sender.sendMessage(Text.gray("Ainda não há santuário."));
        } else {
            request = new Request(sender.getName(), null, System.currentTimeMillis() + CONFIRMATION_MILLIS);
            sender.sendMessage(Text.gold("O santuário sai e o terreno volta a ser como era. As espadas já tiradas continuam com os donos. "
                + "Para desfazer, use /excalibur confirmar em até 1 minuto."));
        }
    }

    private void confirm(CommandSender sender, boolean acceptsLoss) {
        Request asked = request;
        if (asked == null || !asked.asker().equals(sender.getName()) || System.currentTimeMillis() > asked.expiresAt()) {
            sender.sendMessage(Text.gray("Não há nada para confirmar. Use /excalibur criar ou /excalibur desfazer."));
        } else if (asked.place() == null) {
            request = null;
            if (store.shrine() != null) {
                store.shrine().whenLoaded(() -> undo(sender));
            }
        } else {
            asked.place().whenLoaded(() -> build(sender, asked.place(), acceptsLoss));
        }
    }

    private void build(CommandSender sender, ShrinePlace place, boolean acceptsLoss) {
        // Looks again: someone may have built there in the meantime.
        ShrineBuilder.Survey survey = store.shrine() == null ? survey(sender, place) : null;
        if (survey == null) {
            request = null;
            return;
        }
        if (survey.touchesPlayers() && !acceptsLoss) {
            sender.sendMessage(warning(survey));
            sender.sendMessage(Text.gold("Se quiser mesmo assim, use /excalibur confirmar " + CONFIRM_LOSS + "."));
            return;
        }
        request = null;
        raise(sender, place);
    }

    /** Keeps the ground, then builds. */
    void raise(CommandSender sender, ShrinePlace place) {
        try {
            builder.saveGround(place);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save the ground", e);
            sender.sendMessage(Text.red("Não foi possível guardar o terreno. Nada foi construído."));
            return;
        }
        if (!store.setShrine(place)) {
            sender.sendMessage(Text.red("Não foi possível salvar. Nada foi construído."));
            return;
        }
        builder.build(place);
        sword.show();
        plugin.getLogger().info(sender.getName() + " built the shrine at " + place.label());
        sender.sendMessage(Text.gold("Santuário construído em " + place.label() + "."));
    }

    private void undo(CommandSender sender) {
        ShrinePlace place = store.shrine();
        if (place == null || !place.isLoaded()) {
            sender.sendMessage(Text.red("O terreno do santuário não carregou. Tente de novo."));
            return;
        }
        try {
            builder.restoreGround(place);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not read the saved ground", e);
            sender.sendMessage(Text.red("Não foi possível ler o terreno guardado. O santuário continua."));
            return;
        }
        scene.stop();
        sword.hide();
        if (!store.setShrine(null)) {
            sender.sendMessage(Text.red("O terreno voltou, mas não foi possível salvar. Desfaça de novo depois de reiniciar."));
            return;
        }
        plugin.getLogger().info(sender.getName() + " undid the shrine at " + place.label());
        sender.sendMessage(Text.gold("Santuário desfeito. O terreno voltou a ser como era."));
    }

    /** Only the player who asked sees it. */
    private void outline(Player player, ShrinePlace place) {
        Request shown = request;
        World world = player.getWorld();
        new BukkitRunnable() {
            private int seconds;

            @Override
            public void run() {
                if (request != shown || !player.isOnline() || !player.getWorld().equals(world) || seconds++ >= OUTLINE_SECONDS) {
                    cancel();
                    return;
                }
                for (int degrees = 0; degrees < 360; degrees += 6) {
                    double x = place.x() + 0.5 + Math.cos(Math.toRadians(degrees)) * (Blueprint.RADIUS + 0.5);
                    double z = place.z() + 0.5 + Math.sin(Math.toRadians(degrees)) * (Blueprint.RADIUS + 0.5);
                    for (int y = 1; y <= Blueprint.HEIGHT; y += 4) {
                        player.spawnParticle(Particle.END_ROD, new Location(world, x, place.y() + y, z), 1, 0, 0, 0, 0);
                    }
                }
            }
        }.runTaskTimer(plugin, 0, 20);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(ADMIN_ACTIONS);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("permitir")) {
            Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("devolver")) {
            store.owners().values().forEach(owner -> options.add(owner.name()));
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
