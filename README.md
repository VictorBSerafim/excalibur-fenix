# Excalibur Fenix

[![English](https://img.shields.io/badge/English-1f6feb?style=for-the-badge)](README.md)
[![Mudar para português](https://img.shields.io/badge/Portugu%C3%AAs-30363d?style=for-the-badge)](README.pt-BR.md)

A Paper 1.21.4 plugin with one shrine in the whole world and a sword stuck in its stone. Everyone who helped to defeat the Ender Dragon can pull out one Excalibur, once. The sword stays in the stone for the next player. Whoever defeats the Wither with Excalibur can return to the stone and awaken it.

![The shrine](docs/shrine.png)

The idea comes from the Excalibur Remastered data pack. This plugin was written from scratch and contains none of its code, structures or textures. Both swords are original 3D models. The pictures on this page are drawings made from the plugin's own blueprint and models, not screenshots.

## Pulling the sword

![The sword in the stone](docs/sword-in-stone.png)

- Everyone who hurt a dragon that died can do it, not only the player with the last blow. The game's own "Free the End" advancement also counts, for dragons killed before the plugin was installed.
- Click the sword and stay close for 3 seconds. If you walk away, leave the game or fill your inventory, nothing is lost: click again.
- One player at a time, one sword per player.

## Awakening the sword

1. Defeat a Wither using your own Excalibur. One blow with it is enough, and everyone who does so in the same fight earns the right, not only the player with the last blow.
2. Return to the shrine with the sword in your hand and a nether star in your inventory, and click the stone.
3. Stay close, sword in hand, for 5 seconds. The star is only spent at the end.

It is the same sword: enchantments, wear and the name given on an anvil stay.

## The sword

![Excalibur, on the left, and Awakened Excalibur](docs/swords.gif)

| | Excalibur | Awakened Excalibur |
|---|---|---|
| Damage | 9 | 10 |
| Against undead, on a charged blow | +4 | +5 |
| Spin attack (right click) | 6 damage to the monsters within 3.5 blocks | 8 damage to the monsters within 4.5 blocks |
| Wait between spins | 8 seconds | 7 seconds |

Both have the normal wait of a sword between blows (1.6 per second) and 2600 durability. They never break: at the last point they become weak until repaired, with a netherite ingot on an anvil or Mending. They take any sword enchantment except Curse of Vanishing. The light in the blade goes out after a spin and returns as it recharges.

- **The spin hurts only monsters.** Players, villagers, animals, pets, golems, item frames and armor stands are safe. So are monsters on a lead, in a boat or in a minecart, and zombie villagers being cured. Endermen, piglins and zombified piglins are only hit when they are already after someone. It does not go through walls and does not affect the dragon.
- With something other than a totem in the other hand, sneak to spin. This keeps shields, food and torches working.
- Only the player who pulled it can pick it up and use it. Nobody else can take it from the ground or from a chest, including one with the items of a dead player, such as those of [Death Chest Fenix](https://github.com/VictorBSerafim/death-chest-fenix). If it still reaches other hands, it deals 1 damage.
- It stays with its owner or in their ender chest. It doesn't go into other chests, hoppers, shulker boxes, bundles or pots, so nobody can carry it away inside them.
- A grindstone removes its enchantments, so it can be enchanted again. The rest of the sword stays the same, and it can't be joined with another one.
- It can't be smelted, upgraded at a smithing table, used in recipes or spent to repair another sword.
- Dropped on the ground it doesn't despawn, burn or explode, and monsters don't pick it up. If it falls into the void, it returns to the stone and its owner can pull it again. Who has already awakened it gets another awakened one, but without the enchantments.

## Building the shrine

The first time the server starts, the plugin looks for the cherry grove nearest to the world spawn and builds the shrine near its middle. If the world itself starts in a cherry grove, it uses the next one. Groves that are too steep, too small or built up are skipped. The console shows where it went, and so does `/excalibur info`.

The search computes biomes from the seed, away from the main thread of the server, and happens only once. It doesn't change a shrine that already exists, or make another after `/excalibur desfazer`. To choose the place yourself, set `criar-sozinho: false` in `config.yml` before the first start, or undo the shrine and build another.

### Choosing the place

Stand where the sword should be, in a fairly flat spot, and use `/excalibur criar`. From afar or from the console, give the coordinates: `/excalibur criar <x> <z>`. Nothing changes until you confirm. The plugin shows the outline and warns about blocks that nature doesn't make and about [vane](https://github.com/oddlama/vane) regions; those need a separate confirmation. It refuses to build over chests, item frames and armor stands, on steep ground, or under a tree taller than the shrine.

The ground is saved first, and `/excalibur desfazer` puts it back exactly as it was. Nobody can change the shrine, administrators included.

| Command | What it does |
|---|---|
| `/excalibur` | Tells you whether you can pull or awaken the sword |
| `/excalibur criar` | Administrators: checks the place where you stand and asks for confirmation |
| `/excalibur criar <x> <z>` | The same, on the ground at those coordinates |
| `/excalibur desfazer` | Administrators: asks to remove the shrine and restore the ground |
| `/excalibur confirmar`, `/excalibur cancelar` | Administrators: answer the request, within 1 minute |
| `/excalibur info` | Administrators: where the shrine is and who has a sword |
| `/excalibur permitir <player>` | Administrators: counts the player as someone who fought the dragon |
| `/excalibur devolver <player>` | Administrators: lets a player who lost the sword pull another. The old one loses its power |

Administrators need the `excaliburfenix.admin` permission, which operators have. In-game texts are in Brazilian Portuguese.

## Installation

1. Back up your world.
2. Put [`excalibur-fenix-1.2.0.jar`](dist/excalibur-fenix-1.2.0.jar) in the server's `plugins` folder.
3. Restart the server.

Players are offered a small texture pack. Without it, both swords look like an iron sword. Damage, bonus, range, waits, durability, enchantments and the need to defeat the Wither can be changed in `plugins/ExcaliburFenix/config.yml`.

**Before you remove the plugin, undo the shrine.** Without the plugin it is made of plain blocks. The swords keep their damage, but lose the bonus, the spin and the protections.

## Building

You need JDK 21, the `libraries` folder that Paper 1.21.4 (build 232) creates on its first start, and a folder with `vane-core` and `vane-regions` 1.17.3. vane is optional on the server.

```sh
./build.sh /path/to/jdk-21/bin /path/to/server/libraries /path/to/vane-jars
```

## Test status

Tested on a separate Paper 1.21.4 server with simulated players, together with vane 1.17.3, Enderite Fenix 1.2.0, Death Chest Fenix 1.0.0, Survival Fenix 1.0.0 and other plugins:

- another player trying to take the sword from the ground, from a chest with every kind of click and from a death chest, and its owner trying to store it in each kind of container;
- the search in worlds with different seeds: starting outside and inside a cherry grove, with the server killed halfway, in a flat world, and turned off;
- building with and without confirmation, where the player stands and by coordinates from the console, every refusal, vane regions, and undoing with the ground compared block by block, including a sign and a bee nest with its bee;
- a real dragon hurt by two players: both could pull the sword, although the game gave its advancement only to the one with the last blow;
- pulling with real clicks: twice, with a full inventory, walking away, two players at once, a restart halfway through, and a server killed right after the sword was handed over;
- a Wither hurt by three players: only the one who used their own Excalibur could awaken it;
- awakening with real clicks: too early, without a star, putting the sword away, walking away, a restart halfway through, and a server killed right afterwards;
- breaking, placing, buckets, explosions, pistons, water, lava, dispensers, falling sand, fire and sped-up plant growth on the shrine;
- damage, wait between blows, wear, other players' hands, and the spin with 9 kinds of monsters next to 15 creatures and situations it must spare;
- crafting table, crafter, grindstone, smithing table, anvil, blast furnace, and losing the sword to the void.

Nothing runs while the sword is not in use. A spin costs what the game itself spends to hurt each monster: about 5 to 12 ms for 10 zombies on a desktop computer.

Seen in the game, in a test world: pulling the sword from the stone, awakening it, and the look of both. Clearing enchantments on a grindstone was only tested with simulated players.

## License

[MIT](LICENSE)
