package com.jomlom.nearbycrafting.container;

import com.jomlom.nearbycrafting.CraftingMode;
import com.jomlom.nearbycrafting.NearbyCraftingCommon;
import com.jomlom.nearbycrafting.mixin.AbstractHorseAccessor;
import com.jomlom.nearbycrafting.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.ChestRaft;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NearbyContainers {

    public static final String NAMESPACE = "minecraft";
    public static final String VISUAL_WORKBENCH = "visualworkbench";

    public static final String INVENTORY_GROUP = "inventory_containers";
    public static final String ENTITY_GROUP = "entities";

    public static final String SHULKER_BOXES = "shulker_boxes";
    public static final String BUNDLES = "bundles";
    public static final String BOAT_CHESTS = "boat_chests";
    public static final String RAFT_CHESTS = "raft_chests";
    public static final String CHEST_MINECARTS = "chest_minecarts";
    public static final String HOPPER_MINECARTS = "hopper_minecarts";
    public static final String DONKEY_CHESTS = "donkey_chests";
    public static final String MULE_CHESTS = "mule_chests";
    public static final String LLAMA_CHESTS = "llama_chests";
    public static final String OTHER_CONTAINERS = "other_containers";

    public static final List<String> INVENTORY_KEYS = List.of(SHULKER_BOXES, BUNDLES);
    public static final List<String> ENTITY_KEYS = List.of(BOAT_CHESTS, RAFT_CHESTS, CHEST_MINECARTS, HOPPER_MINECARTS, DONKEY_CHESTS, MULE_CHESTS, LLAMA_CHESTS, OTHER_CONTAINERS);

    public static String toggleId(String key) {
        return NAMESPACE + ":" + key;
    }

    public static List<String> toggleIds(List<String> keys) {
        return keys.stream().map(NearbyContainers::toggleId).toList();
    }

    public static boolean isToggleId(String blockId) {
        return toggleIds(INVENTORY_KEYS).contains(blockId) || toggleIds(ENTITY_KEYS).contains(blockId);
    }

    private static final Method LEVEL_METHOD = resolveLevelMethod();

    private static Method resolveLevelMethod() {
        for (Method method : Entity.class.getMethods()) {
            if (method.getParameterCount() == 0 && method.getReturnType() == Level.class) {
                return method;
            }
        }
        throw new IllegalStateException("No known Entity level accessor found on this version");
    }

    private static Level levelOf(Player player) {
        try {
            return (Level) LEVEL_METHOD.invoke(player);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    public static List<Container> forCraftingTable(Player player, Level level, BlockPos pos) {
        if (Services.CONFIG.mode() == CraftingMode.CONNECTED) {
            return assemble(player, connectedBlocks(level, pos, Services.CONFIG.craftingTableDepth()), List.of());
        }
        int radius = Services.CONFIG.craftingTableReach();
        return assemble(player, blocksInCube(level, pos, radius, false), entitiesInCube(level, pos, radius));
    }

    public static List<Container> forPlayer(Player player) {
        if (Services.CONFIG.mode() == CraftingMode.CONNECTED) {
            return assemble(player, List.of(), List.of());
        }
        Level level = levelOf(player);
        BlockPos pos = player.blockPosition();
        int radius = Services.CONFIG.craftingPlayerReach();
        return assemble(player, blocksInCube(level, pos, radius, true), entitiesInCube(level, pos, radius));
    }

    private static List<Container> assemble(Player player, List<Container> blocks, List<Container> entities) {
        List<Container> nearby = new ArrayList<>(blocks);
        nearby.addAll(entities);

        List<Container> own = withInventoryContainers(player.getInventory());
        List<Container> containers = new ArrayList<>();
        if (NearbyCraftingCommon.isInventoryFirst(player)) {
            containers.addAll(own);
            containers.addAll(nearby);
        } else {
            containers.addAll(nearby);
            containers.addAll(own);
        }
        return containers;
    }

    private static List<Container> blocksInCube(Level level, BlockPos center, int radius, boolean includeCenter) {
        List<Container> containers = new ArrayList<>();
        BlockPos.betweenClosedStream(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))
                .forEach(pos -> {
                    if (!includeCenter && pos.equals(center)) return;

                    Container container = enabledContainerAt(level, pos);
                    if (container != null) {
                        containers.add(container);
                    }
                });
        return containers;
    }

    private static List<Container> connectedBlocks(Level level, BlockPos origin, int depth) {
        List<Container> containers = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        visited.add(origin);
        List<BlockPos> frontier = List.of(origin);

        for (int step = 0; step < depth && !frontier.isEmpty(); step++) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos pos : frontier) {
                for (Direction direction : Direction.values()) {
                    BlockPos neighbor = pos.relative(direction);
                    if (!visited.add(neighbor) || !level.hasChunkAt(neighbor)) continue;

                    Container container = enabledContainerAt(level, neighbor);
                    if (container != null) {
                        containers.add(container);
                        next.add(neighbor);
                    }
                }
            }
            frontier = next;
        }
        return containers;
    }

    private static @Nullable Container enabledContainerAt(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof Container container)) {
            return null;
        }
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock());
        if (blockId.getNamespace().equals(VISUAL_WORKBENCH)) {
            return null;
        }
        return Services.CONFIG.isContainerBlockEnabled(blockId.getNamespace(), blockId.toString()) ? container : null;
    }

    private static List<Container> entitiesInCube(Level level, BlockPos center, int radius) {
        List<Container> containers = new ArrayList<>();
        AABB area = new AABB(center).inflate(radius);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, area, NearbyContainers::isEnabledContainerEntity)) {
            containers.add(entity instanceof AbstractChestedHorse horse ? ((AbstractHorseAccessor) horse).nearbycrafting$getInventory() : (Container) entity);
        }
        return containers;
    }

    private static List<Container> withInventoryContainers(Container inventory) {
        boolean shulkers = isEnabled(SHULKER_BOXES);
        boolean bundles = isEnabled(BUNDLES);

        List<Container> containers = new ArrayList<>();
        containers.add(inventory);
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (shulkers && ShulkerBoxContainer.isShulkerBox(stack)) {
                containers.add(new ShulkerBoxContainer(stack));
            } else if (bundles && BundleContainer.isBundle(stack)) {
                containers.add(BundleContainer.of(stack));
            }
        }
        return containers;
    }

    private static boolean isEnabledContainerEntity(Entity entity) {
        String key = entityKey(entity);
        return key != null && isEnabled(key);
    }

    private static boolean isEnabled(String key) {
        return Services.CONFIG.isContainerBlockEnabled(NAMESPACE, toggleId(key));
    }

    private static @Nullable String entityKey(Entity entity) {
        if (entity instanceof ChestRaft) {
            return RAFT_CHESTS;
        }
        if (entity instanceof AbstractChestBoat) {
            return BOAT_CHESTS;
        }
        if (entity instanceof MinecartHopper) {
            return HOPPER_MINECARTS;
        }
        if (entity instanceof AbstractMinecartContainer) {
            return CHEST_MINECARTS;
        }
        if (entity instanceof AbstractChestedHorse horse) {
            return horse.hasChest() ? mountKey(horse) : null;
        }
        return entity instanceof ContainerEntity ? OTHER_CONTAINERS : null;
    }

    private static String mountKey(AbstractChestedHorse horse) {
        if (horse instanceof Donkey) {
            return DONKEY_CHESTS;
        }
        if (horse instanceof Mule) {
            return MULE_CHESTS;
        }
        return horse instanceof Llama ? LLAMA_CHESTS : OTHER_CONTAINERS;
    }
}
