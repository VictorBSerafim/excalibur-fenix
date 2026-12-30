package fenix.excalibur;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * The sword seen in the stone and the invisible box that takes the clicks. Neither is saved with the world: they appear when
 * the chunk loads, so they can't pile up, and nothing is left behind if the plugin is removed.
 */
final class ShrineSword implements Listener {
    /** In an item frame a sword points up and to the left, and the game turns shown items half way round: this points it down. */
    private static final AxisAngle4f POINT_DOWN = new AxisAngle4f((float) Math.toRadians(-135), 0, 0, 1);
    private static final AxisAngle4f NO_TURN = new AxisAngle4f();
    private static final float SCALE = 1.5f;
    private static final double HEIGHT_OF_MIDDLE = 0.62;
    private static final float CLICK_WIDTH = 1f;
    private static final float CLICK_HEIGHT = 2f;

    private final Store store;
    private final Excalibur excalibur;
    private ItemDisplay sword;
    private Interaction clickBox;

    ShrineSword(Store store, Excalibur excalibur) {
        this.store = store;
        this.excalibur = excalibur;
    }

    /** Does nothing when there is no shrine or its chunk is not loaded. */
    void show() {
        hide();
        ShrinePlace place = store.shrine();
        World world = place == null ? null : place.loadedWorld();
        if (world == null || !world.isChunkLoaded(place.x() >> 4, place.z() >> 4)) {
            return;
        }
        Location top = place.top(world);
        sword = world.spawn(top.clone().add(0, HEIGHT_OF_MIDDLE, 0), ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(excalibur.createModel(false));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(raised(0));
            display.setBrightness(new Display.Brightness(13, 15));
        });
        clickBox = world.spawn(top, Interaction.class, box -> {
            box.setPersistent(false);
            box.setInteractionWidth(CLICK_WIDTH);
            box.setInteractionHeight(CLICK_HEIGHT);
            box.setResponsive(true);
        });
    }

    void hide() {
        if (sword != null) {
            sword.remove();
            clickBox.remove();
            sword = null;
            clickBox = null;
        }
    }

    /** Slides the sword to that height above its place, or lets it rest again with 0. */
    void raise(double height, int ticks) {
        if (sword != null) {
            sword.setInterpolationDelay(0);
            sword.setInterpolationDuration(ticks);
            sword.setTransformation(raised(height));
        }
    }

    /** Which of the two swords is seen, until the next {@link #show}. */
    void look(boolean awakened) {
        if (sword != null) {
            sword.setItemStack(excalibur.createModel(awakened));
        }
    }

    private static Transformation raised(double height) {
        return new Transformation(new Vector3f(0, (float) height, 0), POINT_DOWN, new Vector3f(SCALE), NO_TURN);
    }

    boolean isClickBox(Entity entity) {
        return entity.equals(clickBox);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        ShrinePlace place = store.shrine();
        if (place != null && event.getChunk().getX() == place.x() >> 4 && event.getChunk().getZ() == place.z() >> 4
                && event.getWorld().getUID().equals(place.world())) {
            show();
        }
    }
}
