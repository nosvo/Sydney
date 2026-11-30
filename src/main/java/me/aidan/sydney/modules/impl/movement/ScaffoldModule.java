/*
 * by ItsMahir
 */
package me.aidan.sydney.modules.impl.movement;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerMoveEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.chat.ChatUtils;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer3D;
import me.aidan.sydney.utils.minecraft.InventoryUtils;
import me.aidan.sydney.utils.minecraft.IdentifierUtils;
import me.aidan.sydney.utils.minecraft.MovementUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.rotations.RotationUtils;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@RegisterModule(name = "Scaffold", description = "Places blocks beneath and ahead of you while bridging.", category = Module.Category.MOVEMENT)
public class ScaffoldModule extends Module {
    public ModeSetting mode = new ModeSetting("Mode", "The placement pattern to use.", "Single", new String[]{"Single", "Multi"});
    public NumberSetting size = new NumberSetting("Size", "The radius used by multi placement.", new ModeSetting.Visibility(mode, "Multi"), 1, 1, 4);
    public NumberSetting frequency = new NumberSetting("Limit", "The maximum blocks placed in one update.", new ModeSetting.Visibility(mode, "Multi"), 1, 1, 9);
    public NumberSetting offset = new NumberSetting("Offset", "How far ahead to search for a placement position.", 1, 0, 3);
    public NumberSetting delay = new NumberSetting("Delay", "The minimum time between placement batches in milliseconds.", 0, 0, 300);
    public ModeSetting swap = new ModeSetting("Switch", "How blocks are selected and switched to.", "Silent", InventoryUtils.SWITCH_MODES);
    public ModeSetting selection = new ModeSetting("Selection", "Choose whether block selection uses the whitelist.", "Whitelist", new String[]{"Any", "Whitelist", "Blacklist"});
    public ModeSetting tower = new ModeSetting("Tower", "How vertical building behaves while jumping in place.", "None", new String[]{"None", "Normal", "Fast", "GrimV3"});
    public BooleanSetting safeWalk = new BooleanSetting("SafeWalk", "Prevents walking off an unsupported edge.", true);
    public BooleanSetting airPlace = new BooleanSetting("AirPlace", "Allows placement without an adjacent support block.", false);
    public BooleanSetting telly = new BooleanSetting("Telly", "Keeps placement aligned to the last grounded height while jumping.", false);
    public BooleanSetting rotate = new BooleanSetting("Rotate", "Turns toward the placement face before placing.", true);
    public BooleanSetting strictDirection = new BooleanSetting("StrictDirection", "Uses only support faces visible from your position.", false);
    public BooleanSetting attack = new BooleanSetting("Attack", "Attacks end crystals blocking a placement position.", true);
    public BooleanSetting whileEating = new BooleanSetting("WhileEating", "Continues placing while using an item.", true);
    public BooleanSetting render = new BooleanSetting("Render", "Highlights the current placement position.", true);
    public ModeSetting renderMode = new ModeSetting("RenderMode", "The placement highlight style.", "Both", new String[]{"Fill", "Outline", "Both"});
    public ColorSetting fillColor = new ColorSetting("FillColor", "The placement highlight fill color.", new ModeSetting.Visibility(renderMode, "Fill", "Both"), ColorUtils.getDefaultFillColor());
    public ColorSetting outlineColor = new ColorSetting("OutlineColor", "The placement highlight outline color.", new ModeSetting.Visibility(renderMode, "Outline", "Both"), ColorUtils.getDefaultOutlineColor());

    private final Timer placementTimer = new Timer();
    private final Map<BlockPos, Long> pendingPlacements = new ConcurrentHashMap<>();
    private final List<PlacementTarget> targets = new ArrayList<>();
    private final Set<Block> whitelist = new HashSet<>();
    private BlockPos renderPosition;
    private int blockSlot = -1;
    private double tellyBaseY;

    public ScaffoldModule() {
        whitelist.add(Blocks.OBSIDIAN);
    }

    @Override
    public void resetValues() {
        super.resetValues();
        whitelist.clear();
        whitelist.add(Blocks.OBSIDIAN);
    }

    @Override
    public List<String> getSubCommands() {
        return List.of("whitelist");
    }

    public List<String> getWhitelistIds() {
        return whitelist.stream().map(block -> Registries.BLOCK.getId(block).toString()).sorted().toList();
    }

    public void setWhitelistIds(List<String> blockIds) {
        whitelist.clear();
        for (String id : blockIds) {
            Block block = IdentifierUtils.getBlock(id);
            if (block != null) whitelist.add(block);
        }
    }

    @Override
    public boolean onCommand(String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("whitelist")) return false;

        if (args.length == 3 && args[1].equalsIgnoreCase("add")) {
            Block block = IdentifierUtils.getBlock(args[2]);
            if (block == null) {
                Sydney.CHAT_MANAGER.tagged("Please input a valid block ID.", getName());
            } else if (!whitelist.add(block)) {
                Sydney.CHAT_MANAGER.tagged(ChatUtils.getPrimary() + Registries.BLOCK.getId(block).toString() + ChatUtils.getSecondary() + " is already in the scaffold whitelist.", getName());
            } else {
                Sydney.CHAT_MANAGER.tagged("Added " + ChatUtils.getPrimary() + Registries.BLOCK.getId(block) + ChatUtils.getSecondary() + " to the scaffold whitelist.", getName());
            }
            return true;
        }

        if (args.length == 3 && (args[1].equalsIgnoreCase("del") || args[1].equalsIgnoreCase("remove"))) {
            Block block = IdentifierUtils.getBlock(args[2]);
            if (block == null) {
                Sydney.CHAT_MANAGER.tagged("Please input a valid block ID.", getName());
            } else if (whitelist.remove(block)) {
                Sydney.CHAT_MANAGER.tagged("Removed " + ChatUtils.getPrimary() + Registries.BLOCK.getId(block) + ChatUtils.getSecondary() + " from the scaffold whitelist.", getName());
            } else {
                Sydney.CHAT_MANAGER.tagged(ChatUtils.getPrimary() + Registries.BLOCK.getId(block).toString() + ChatUtils.getSecondary() + " is not in the scaffold whitelist.", getName());
            }
            return true;
        }

        if (args.length == 2 && args[1].equalsIgnoreCase("clear")) {
            whitelist.clear();
            Sydney.CHAT_MANAGER.tagged("Cleared the scaffold whitelist.", getName());
            return true;
        }

        if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
            if (whitelist.isEmpty()) {
                Sydney.CHAT_MANAGER.tagged("The scaffold whitelist is empty.", getName());
            } else {
                String values = String.join(", ", getWhitelistIds());
                Sydney.CHAT_MANAGER.message("Scaffold whitelist [" + whitelist.size() + "]: " + values, "scaffold-whitelist");
            }
            return true;
        }

        Sydney.CHAT_MANAGER.info(getName().toLowerCase() + " whitelist <add|del> <block> | <list|clear>");
        return true;
    }

    @Override
    public void onEnable() {
        placementTimer.reset();
        pendingPlacements.clear();
        targets.clear();
        renderPosition = null;
        blockSlot = -1;
        if (mc.player != null) tellyBaseY = mc.player.getY();
    }

    @Override
    public void onDisable() {
        pendingPlacements.clear();
        targets.clear();
        renderPosition = null;
        blockSlot = -1;
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (getNull()) return;
        if (!whileEating.getValue() && mc.player.isUsingItem()) return;

        if (mc.player.isOnGround()) tellyBaseY = mc.player.getY();
        pendingPlacements.entrySet().removeIf(entry ->
                !mc.world.getBlockState(entry.getKey()).isReplaceable()
                        || System.currentTimeMillis() - entry.getValue() > 350L);

        blockSlot = findBlockSlot();
        targets.clear();
        if (blockSlot == -1) {
            renderPosition = null;
            return;
        }

        targets.addAll(findTargets());
        renderPosition = targets.isEmpty() ? null : targets.getFirst().position();
        updateTower();

        if (targets.isEmpty() || !placementTimer.hasTimeElapsed(delay.getValue())) return;
        placeTargets();
    }

    private int findBlockSlot() {
        boolean inventorySwap = swap.getValue().equalsIgnoreCase("AltSwap") || swap.getValue().equalsIgnoreCase("AltPickup");
        int start = InventoryUtils.HOTBAR_START;
        int end = inventorySwap ? InventoryUtils.INVENTORY_END : InventoryUtils.HOTBAR_END;
        if (swap.getValue().equalsIgnoreCase("None")) start = end = mc.player.getInventory().selectedSlot;

        int bestSlot = -1;
        int bestScore = 0;
        for (int slot = start; slot <= end; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            int score = scoreBlock(stack);
            if (score > bestScore) {
                bestSlot = slot;
                bestScore = score;
            }
        }
        return bestSlot;
    }

    private int scoreBlock(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) return 0;
        Block block = blockItem.getBlock();
        if (!isBlockSelected(block)) return 0;
        if (block == Blocks.POWDER_SNOW && !mc.player.isSneaking()) return 0;
        if (block instanceof FallingBlock && mc.player.fallDistance > 1.0f) return 0;
        if (!block.getDefaultState().isSolidBlock(mc.world, mc.player.getBlockPos())) return 0;

        return isFullCube(block) ? 2 : 1;
    }

    private boolean isBlockSelected(Block block) {
        boolean listed = whitelist.contains(block);
        return switch (selection.getValue()) {
            case "Whitelist" -> listed;
            case "Blacklist" -> !listed;
            default -> true;
        };
    }

    private boolean isFullCube(Block block) {
        Box box = block.getDefaultState().getCollisionShape(mc.world, mc.player.getBlockPos()).getBoundingBox();
        return Math.abs(box.minX) < 1.0e-6 && Math.abs(box.minY) < 1.0e-6 && Math.abs(box.minZ) < 1.0e-6
                && Math.abs(box.maxX - 1.0) < 1.0e-6 && Math.abs(box.maxY - 1.0) < 1.0e-6 && Math.abs(box.maxZ - 1.0) < 1.0e-6;
    }

    private List<PlacementTarget> findTargets() {
        BlockPos center = findCenterPosition();
        if (center == null) return List.of();

        List<PlacementTarget> candidates = new ArrayList<>();
        if (mode.getValue().equalsIgnoreCase("Multi")) {
            int radius = size.getValue().intValue() - 1;
            Set<BlockPos> seen = new HashSet<>();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos position = center.add(x, 0, z);
                    if (!seen.add(position)) continue;
                    PlacementTarget target = makeTarget(position);
                    if (target != null) candidates.add(target);
                }
            }
            Vec3d origin = mc.player.getPos();
            candidates.sort(Comparator.comparingDouble(target -> target.position().toCenterPos().squaredDistanceTo(origin)));
            return candidates.stream().limit(frequency.getValue().intValue()).toList();
        }

        PlacementTarget target = makeTarget(center);
        if (target != null) return List.of(target);
        return List.of();
    }

    private BlockPos findCenterPosition() {
        double baseY = telly.getValue() ? Math.floor(tellyBaseY) - 1.0 : Math.floor(mc.player.getY()) - 1.0;
        org.joml.Vector2d movement = MovementUtils.forward(1.0);
        int maxOffset = offset.getValue().intValue();
        for (int step = 0; step <= maxOffset; step++) {
            double x = mc.player.getX() + movement.x * step;
            double z = mc.player.getZ() + movement.y * step;
            BlockPos position = BlockPos.ofFloored(x, baseY, z);
            if (!canPlaceAt(position)) continue;
            if (airPlace.getValue() || WorldUtils.getDirection(position, strictDirection.getValue()) != null) return position;
        }
        return null;
    }

    private PlacementTarget makeTarget(BlockPos position) {
        if (!canPlaceAt(position)) return null;
        Direction direction = WorldUtils.getDirection(position, strictDirection.getValue());
        if (direction == null && !airPlace.getValue()) return null;
        return new PlacementTarget(position.toImmutable(), direction);
    }

    private boolean canPlaceAt(BlockPos position) {
        if (position == null || !mc.world.getWorldBorder().contains(position)) return false;
        if (!mc.world.getBlockState(position).isReplaceable()) return false;
        if (!WorldUtils.isPlaceable(position, true)) return false;
        if (pendingPlacements.containsKey(position)) return false;

        ItemStack stack = mc.player.getInventory().getStack(blockSlot);
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        return blockItem.getBlock().getDefaultState().canPlaceAt(mc.world, position);
    }

    private void placeTargets() {
        int previousSlot = mc.player.getInventory().selectedSlot;
        InventoryUtils.switchSlot(swap.getValue(), blockSlot, previousSlot);
        int placed = 0;
        int limit = mode.getValue().equalsIgnoreCase("Multi") ? frequency.getValue().intValue() : 1;

        for (PlacementTarget target : targets) {
            if (placed >= limit || !canPlaceAt(target.position())) continue;
            if (rotate.getValue()) {
                Vec3d hit = target.direction() == null
                        ? Vec3d.ofCenter(target.position())
                        : WorldUtils.getHitVector(target.position(), target.direction());
                Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(hit));
            }
            WorldUtils.placeBlock(target.position(), target.direction(), Hand.MAIN_HAND, false, attack.getValue(), render.getValue());
            pendingPlacements.put(target.position(), System.currentTimeMillis());
            placed++;
        }

        InventoryUtils.switchBack(swap.getValue(), blockSlot, previousSlot);
        if (placed > 0) placementTimer.reset();
    }

    private void updateTower() {
        if (tower.getValue().equalsIgnoreCase("None") || !mc.options.jumpKey.isPressed()) return;
        if (mc.player.input.movementForward != 0.0f || mc.player.input.movementSideways != 0.0f || !mc.player.isOnGround()) return;

        double jump = tower.getValue().equalsIgnoreCase("GrimV3") ? 0.36813 : 0.41999998688698;
        if (tower.getValue().equalsIgnoreCase("Fast")) jump = Math.min(0.5, jump + 0.04);
        mc.player.setVelocity(mc.player.getVelocity().x, jump, mc.player.getVelocity().z);
    }

    @SubscribeEvent
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!safeWalk.getValue() || getNull() || !mc.player.isOnGround() || mc.player.isSneaking()) return;

        Box bounds = mc.player.getBoundingBox().expand(-0.001, 0.0, -0.001);
        double x = event.getX();
        double z = event.getZ();
        double step = 0.05;
        while (x != 0.0 && mc.world.isSpaceEmpty(bounds.offset(x, -1.0, 0.0))) x = reduceToZero(x, step);
        while (z != 0.0 && mc.world.isSpaceEmpty(bounds.offset(0.0, -1.0, z))) z = reduceToZero(z, step);
        while (x != 0.0 && z != 0.0 && mc.world.isSpaceEmpty(bounds.offset(x, -1.0, z))) {
            x = reduceToZero(x, step);
            z = reduceToZero(z, step);
        }
        if (x != event.getX() || z != event.getZ()) {
            event.setCancelled(true);
            event.setMovement(new Vec3d(x, event.getY(), z));
        }
    }

    private double reduceToZero(double value, double amount) {
        if (value > 0.0) return Math.max(0.0, value - amount);
        return Math.min(0.0, value + amount);
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        if (!render.getValue() || getNull() || renderPosition == null) return;
        Box box = new Box(renderPosition);
        String style = renderMode.getValue();
        if (style.equalsIgnoreCase("Fill") || style.equalsIgnoreCase("Both")) {
            Renderer3D.renderBox(event.getMatrices(), box, fillColor.getColor());
        }
        if (style.equalsIgnoreCase("Outline") || style.equalsIgnoreCase("Both")) {
            Renderer3D.renderBoxOutline(event.getMatrices(), box, outlineColor.getColor());
        }
    }

    private record PlacementTarget(BlockPos position, Direction direction) { }
}
