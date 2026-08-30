package org.domaja.listeners;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class StickListener implements Listener {

    private final Plugin plugin;
    private final NamespacedKey stickKey;

    private static final double MAX_DISTANCE = 40.0;

    private static final double MIN_HEIGHT = 20.0;
    private static final double MAX_HEIGHT = 30.0;
    private static final double MIN_HORIZONTAL_DISTANCE = 25.0;
    private static final double MAX_HORIZONTAL_DISTANCE = 40.0;

    private static final int FLIGHT_TICKS = 80;
    private static final double EASE_POWER = 2.6;

    private static final int TELEPORT_DURATION = 2;

    private static final float EXPLOSION_POWER = 4.0f;
    private static final boolean SET_FIRE = false;
    private static final boolean BREAK_BLOCKS = true;

    private static final Vector3f LOCAL_FORWARD = new Vector3f(-1f, 0f, 0f);


    private static final Map<Character, Material> PALETTE = Map.of(
            'X', Material.AIR,
            'Y', Material.COBBLESTONE
    );

    private static final String[][] SHAPE = {
            {
                    "XXX",
                    "XXX",
                    "XXX"
            },
            {
                    "XYX",
                    "XYX",
                    "YYY"
            },
            {
                    "XXX",
                    "XXX",
                    "XXX"
            }
    };

    public StickListener(Plugin plugin, NamespacedKey stickKey) {
        this.plugin = plugin;
        this.stickKey = stickKey;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;

        Block clicked = event.getClickedBlock();
        if (clicked == null) return;

        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;

        Byte tag = item.getItemMeta().getPersistentDataContainer().get(stickKey, PersistentDataType.BYTE);
        if (tag == null || tag != 1) return;

        event.setCancelled(true);

        Player player = event.getPlayer();
        Location target = clicked.getLocation().add(0.5, 0.5, 0.5);

        if (target.distance(player.getLocation()) > MAX_DISTANCE) {
            player.sendMessage("§cСлишком далеко!");
            return;
        }

        launchFigure(target, null);
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType() == Material.AIR || !item.hasItemMeta()) return;

        Byte tag = item.getItemMeta().getPersistentDataContainer().get(stickKey, PersistentDataType.BYTE);
        if (tag == null || tag != 1) return;

        event.setCancelled(true);

        Location target = victim.getLocation().add(0, victim.getHeight() / 2.0, 0);

        if (target.distance(player.getLocation()) > MAX_DISTANCE) {
            player.sendMessage("§cСлишком далеко!");
            return;
        }

        launchFigure(target, victim);
    }

    private void launchFigure(Location initialTarget, LivingEntity trackedEntity) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        double angle = rnd.nextDouble(0, Math.PI * 2);
        double horizontalDistance = rnd.nextDouble(MIN_HORIZONTAL_DISTANCE, MAX_HORIZONTAL_DISTANCE);
        double offsetX = Math.cos(angle) * horizontalDistance;
        double offsetZ = Math.sin(angle) * horizontalDistance;
        double height = rnd.nextDouble(MIN_HEIGHT, MAX_HEIGHT);

        Location start = initialTarget.clone().add(offsetX, height, offsetZ);

        List<BlockDisplay> displays = new ArrayList<>();
        List<Vector3f> offsets = new ArrayList<>();

        int size = SHAPE.length;
        int half = size / 2;

        for (int y = 0; y < size; y++) {
            String[] layer = SHAPE[y];
            for (int x = 0; x < layer.length; x++) {
                String row = layer[x];
                for (int z = 0; z < row.length(); z++) {
                    char symbol = row.charAt(z);
                    if (symbol == '.') continue;

                    Material material = PALETTE.get(symbol);
                    if (material == null) continue;

                    float dx = x - half;
                    float dy = half - y;
                    float dz = z - half;

                    Location spawnLoc = start.clone().add(dx, dy, dz);
                    BlockDisplay display = start.getWorld().spawn(spawnLoc, BlockDisplay.class);
                    display.setBlock(material.createBlockData());
                    display.setInterpolationDelay(0);
                    display.setInterpolationDuration(TELEPORT_DURATION);
                    display.setTeleportDuration(TELEPORT_DURATION);

                    displays.add(display);
                    offsets.add(new Vector3f(dx, dy, dz));
                }
            }
        }

        if (displays.isEmpty()) return;

        Vector3f p0 = toVec3f(start);

        new BukkitRunnable() {
            int tick = 0;
            Location lastKnownTarget = initialTarget.clone();

            @Override
            public void run() {
                tick++;

                boolean anyInvalid = displays.stream().anyMatch(d -> !d.isValid());
                if (anyInvalid) {
                    finish(lastKnownTarget);
                    return;
                }

                if (trackedEntity != null && trackedEntity.isValid() && !trackedEntity.isDead()) {
                    lastKnownTarget = trackedEntity.getLocation().add(0, trackedEntity.getHeight() / 2.0, 0);
                }

                double f = Math.min((double) tick / FLIGHT_TICKS, 1.0);
                double t = Math.pow(f, EASE_POWER);

                Vector3f p2 = toVec3f(lastKnownTarget);
                Vector3f p1 = new Vector3f(p2.x, p0.y, p2.z);

                Vector3f center = bezierPoint(p0, p1, p2, (float) t);
                Vector3f velocity = bezierDerivative(p0, p1, p2, (float) t);

                if (velocity.lengthSquared() < 1e-6f) {
                    velocity.set(0f, -1f, 0f);
                }
                velocity.normalize();

                Quaternionf rotation = new Quaternionf().rotationTo(LOCAL_FORWARD, velocity);
                AxisAngle4f axisAngle = new AxisAngle4f().set(rotation);

                for (int i = 0; i < displays.size(); i++) {
                    BlockDisplay display = displays.get(i);
                    if (!display.isValid()) continue;

                    Vector3f rotatedOffset = new Vector3f(offsets.get(i));
                    rotation.transform(rotatedOffset);

                    Location blockLoc = new Location(
                            lastKnownTarget.getWorld(),
                            center.x + rotatedOffset.x,
                            center.y + rotatedOffset.y,
                            center.z + rotatedOffset.z
                    );
                    display.teleport(blockLoc);

                    Transformation transform = new Transformation(
                            new Vector3f(-0.5f, -0.5f, -0.5f),
                            axisAngle,
                            new Vector3f(1f, 1f, 1f),
                            new AxisAngle4f(0, 0, 0, 1)
                    );
                    display.setTransformation(transform);
                }

                if (f >= 1.0) {
                    finish(lastKnownTarget);
                }
            }

            private void finish(Location explodeAt) {
                for (BlockDisplay d : displays) {
                    if (d.isValid()) d.remove();
                }
                explodeAt.getWorld().createExplosion(explodeAt, EXPLOSION_POWER, SET_FIRE, BREAK_BLOCKS);
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private Vector3f toVec3f(Location loc) {
        return new Vector3f((float) loc.getX(), (float) loc.getY(), (float) loc.getZ());
    }

    private Vector3f bezierPoint(Vector3f p0, Vector3f p1, Vector3f p2, float t) {
        float u = 1 - t;
        Vector3f result = new Vector3f(p0).mul(u * u);
        result.add(new Vector3f(p1).mul(2 * u * t));
        result.add(new Vector3f(p2).mul(t * t));
        return result;
    }

    private Vector3f bezierDerivative(Vector3f p0, Vector3f p1, Vector3f p2, float t) {
        Vector3f d1 = new Vector3f(p1).sub(p0).mul(2 * (1 - t));
        Vector3f d2 = new Vector3f(p2).sub(p1).mul(2 * t);
        return d1.add(d2);
    }
}