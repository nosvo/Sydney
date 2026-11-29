package me.aidan.sydney.utils.minecraft;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PacketReceiveEvent;
import me.aidan.sydney.events.impl.PacketSendEvent;
import me.aidan.sydney.modules.impl.movement.SpeedModule;
import me.aidan.sydney.modules.impl.movement.StepModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

public class BlockPlacementEngine implements IMinecraft {
    public static final BlockPlacementEngine INSTANCE = new BlockPlacementEngine();

    public record Target(PlayerEntity player, List<BlockPos> positions) { }

    private static final long TELEPORT_ARM_TIME = 5000L;
    private static final long TELEPORT_WINDOW = 1000L;

    private long pearlArmedUntil = 0L;
    private long chorusArmedUntil = 0L;
    private long lastTeleportTime = 0L;

    public BlockPlacementEngine() {
        Sydney.EVENT_HANDLER.subscribe(this);
    }

    public static class Settings {
        private NumberSetting limit;
        private NumberSetting delay;
        private NumberSetting range;
        private NumberSetting enemyRange;

        private ModeSetting autoSwitch;

        private BooleanSetting rotate;
        private BooleanSetting strictDirection;
        private BooleanSetting await;
        private BooleanSetting asynchronous;
        private BooleanSetting attack;
        private BooleanSetting selfDisable;
        private BooleanSetting itemDisable;
        private BooleanSetting jumpDisable;
        private BooleanSetting speedDisable;
        private BooleanSetting stepDisable;
        private BooleanSetting teleportDisable;
        private BooleanSetting render;
        private BooleanSetting whileEating;

        public static Settings create() {
            return new Settings();
        }

        public NumberSetting limit(int defaultValue) {
            limit = new NumberSetting("Limit", "The number of blocks that can be placed per tick.", defaultValue, 1, 20);
            return limit;
        }

        public NumberSetting delay() {
            delay = new NumberSetting("Delay", "The amount of ticks that have to be waited for between placements.", 0, 0, 20);
            return delay;
        }

        public NumberSetting range() {
            range = new NumberSetting("Range", "The maximum range at which the blocks will be placed at.", 5.0, 0.0, 12.0);
            return range;
        }

        public NumberSetting enemyRange() {
            enemyRange = new NumberSetting("EnemyRange", "The maximum distance at which the target should be at.", 8.0f, 0.0f, 16.0f);
            return enemyRange;
        }

        public ModeSetting autoSwitch() {
            autoSwitch = new ModeSetting("Switch", "The mode that will be used for automatically switching to necessary items.", "Silent", InventoryUtils.SWITCH_MODES);
            return autoSwitch;
        }

        public BooleanSetting rotate() {
            rotate = new BooleanSetting("Rotate", "Sends a packet rotation whenever placing a block.", true);
            return rotate;
        }

        public BooleanSetting strictDirection() {
            strictDirection = new BooleanSetting("StrictDirection", "Only places using directions that face you.", false);
            return strictDirection;
        }

        public BooleanSetting await() {
            await = new BooleanSetting("Await", "Waits for blocks to be registered by the client before placing on them.", false);
            return await;
        }

        public BooleanSetting asynchronous() {
            asynchronous = new BooleanSetting("Asynchronous", "Performs calculations on separate threads.", true);
            return asynchronous;
        }

        public BooleanSetting attack() {
            attack = new BooleanSetting("Attack", "Attacks any crystals that interfere with block placement.", true);
            return attack;
        }

        public BooleanSetting whileEating() {
            whileEating = new BooleanSetting("WhileEating", "Places blocks normally while eating.", true);
            return whileEating;
        }

        public BooleanSetting selfDisable() {
            selfDisable = new BooleanSetting("SelfDisable", "Toggles off the module once it is finished with placing.", false);
            return selfDisable;
        }

        public BooleanSetting itemDisable() {
            itemDisable = new BooleanSetting("ItemDisable", "Toggles off the module whenever you run out of items to place with.", true);
            return itemDisable;
        }

        public BooleanSetting jumpDisable() {
            jumpDisable = new BooleanSetting("JumpDisable", "Toggles off the module whenever you jump.", false);
            return jumpDisable;
        }

        public BooleanSetting speedDisable() {
            speedDisable = new BooleanSetting("SpeedDisable", "Toggles off the module whenever the Speed module is toggled.", false);
            return speedDisable;
        }

        public BooleanSetting stepDisable() {
            stepDisable = new BooleanSetting("StepDisable", "Toggles off the module whenever the Step module is toggled.", false);
            return stepDisable;
        }

        public BooleanSetting teleportDisable() {
            teleportDisable = new BooleanSetting("TeleportDisable", "Toggles off the module whenever you teleport with an ender pearl or a chorus fruit.", true);
            return teleportDisable;
        }

        public BooleanSetting render() {
            render = new BooleanSetting("Render", "Whether or not to render the place position.", true);
            return render;
        }

        public Options options() {
            Options options = new Options(autoSwitch != null ? autoSwitch.getValue() : "None")
                    .limit(limit != null ? limit.getValue().intValue() : 1)
                    .rotate(rotate == null || rotate.getValue())
                    .strictDirection(strictDirection != null && strictDirection.getValue())
                    .render(render == null || render.getValue());

            if (attack != null) options.attack(attack.getValue());
            if (await != null) options.await(await.getValue());

            return options;
        }

        public boolean jumpDisabled() {
            return jumpDisable != null && jumpDisable.getValue();
        }

        public boolean speedDisabled() {
            return speedDisable != null && speedDisable.getValue() && Sydney.MODULE_MANAGER.getModule(SpeedModule.class).isToggled();
        }

        public boolean stepDisabled() {
            return stepDisable != null && stepDisable.getValue() && Sydney.MODULE_MANAGER.getModule(StepModule.class).isToggled();
        }

        public boolean teleportDisabled() {
            return teleportDisable != null && teleportDisable.getValue() && INSTANCE.teleportedRecently();
        }

        public boolean disableRequested() {
            return speedDisabled() || stepDisabled() || teleportDisabled();
        }

        public int findSlot() {
            return INSTANCE.findSlot(autoSwitch.getValue(), null);
        }

        public int findSlot(Item item) {
            return INSTANCE.findSlot(autoSwitch.getValue(), item);
        }

        public boolean isHolding() {
            return INSTANCE.isHolding(autoSwitch.getValue(), null);
        }

        public boolean isHolding(Item item) {
            return INSTANCE.isHolding(autoSwitch.getValue(), item);
        }
    }

    public static class Options {
        private final String switchMode;

        private Item item = null;
        private Integer slot = null;
        private int limit = 4;
        private boolean rotate = true;
        private boolean strictDirection = false;
        private boolean attack = true;
        private boolean render = true;
        private boolean await = false;
        private boolean airPlace = false;
        private boolean trackPlaced = true;
        private ToIntFunction<BlockPos> supportOffset = null;
        private Predicate<BlockPos> filter = null;
        private Consumer<BlockPos> onPlaced = null;
        private Runnable action = null;

        public Options(String switchMode) {
            this.switchMode = switchMode;
        }

        public Options item(Item item) {
            this.item = item;
            return this;
        }

        public Options slot(int slot) {
            this.slot = slot;
            return this;
        }

        public Options limit(int limit) {
            this.limit = limit;
            return this;
        }

        public Options rotate(boolean rotate) {
            this.rotate = rotate;
            return this;
        }

        public Options strictDirection(boolean strictDirection) {
            this.strictDirection = strictDirection;
            return this;
        }

        public Options attack(boolean attack) {
            this.attack = attack;
            return this;
        }

        public Options render(boolean render) {
            this.render = render;
            return this;
        }

        public Options await(boolean await) {
            this.await = await;
            return this;
        }

        public Options airPlace(boolean airPlace) {
            this.airPlace = airPlace;
            return this;
        }

        public Options trackPlaced(boolean trackPlaced) {
            this.trackPlaced = trackPlaced;
            return this;
        }

        public Options supportOffset(ToIntFunction<BlockPos> supportOffset) {
            this.supportOffset = supportOffset;
            return this;
        }

        public Options filter(Predicate<BlockPos> filter) {
            this.filter = filter;
            return this;
        }

        public Options onPlaced(Consumer<BlockPos> onPlaced) {
            this.onPlaced = onPlaced;
            return this;
        }

        public Options action(Runnable action) {
            this.action = action;
            return this;
        }
    }

    public int place(List<BlockPos> positions, Options options) {
        if (positions.isEmpty()) return 0;

        int slot = options.slot != null ? options.slot : findSlot(options.switchMode, options.item);
        if (slot == -1) return 0;

        int previousSlot = mc.player.getInventory().selectedSlot;
        InventoryUtils.switchSlot(options.switchMode, slot, previousSlot);

        int placed = 0;
        List<BlockPos> placedPositions = new ArrayList<>();

        for (BlockPos position : positions) {
            if (placed >= options.limit) break;
            if (options.filter != null && !options.filter.test(position)) continue;

            Direction direction = getDirection(position, placedPositions, options);
            if (direction == null) {
                if (options.supportOffset == null) continue;

                BlockPos supportPosition = position.add(0, options.supportOffset.applyAsInt(position), 0);
                if (!WorldUtils.isPlaceable(supportPosition)) continue;
                if (options.filter != null && !options.filter.test(supportPosition)) continue;

                Direction supportDirection = getDirection(supportPosition, placedPositions, options);
                if (supportDirection == null) continue;

                placeBlock(supportPosition, supportDirection, options);
                placedPositions.add(supportPosition);
                placed++;

                if (options.onPlaced != null) options.onPlaced.accept(supportPosition);

                if (placed >= options.limit) break;
                if (options.await) continue;

                direction = getDirection(position, placedPositions, options);
                if (direction == null) continue;
            }

            placeBlock(position, direction, options);
            placedPositions.add(position);
            placed++;

            if (options.onPlaced != null) options.onPlaced.accept(position);
        }

        InventoryUtils.switchBack(options.switchMode, slot, previousSlot);
        return placed;
    }

    public boolean placeAt(BlockPos position, Options options) {
        int slot = options.slot != null ? options.slot : findSlot(options.switchMode, options.item);
        if (slot == -1) return false;

        Direction direction = WorldUtils.getDirection(position, options.strictDirection);
        if (direction == null && !options.airPlace) return false;

        int previousSlot = mc.player.getInventory().selectedSlot;
        InventoryUtils.switchSlot(options.switchMode, slot, previousSlot);

        placeBlock(position, direction, options);

        InventoryUtils.switchBack(options.switchMode, slot, previousSlot);
        return true;
    }

    public int findSlot(String switchMode, Item item) {
        int end = switchMode.equalsIgnoreCase("AltSwap") || switchMode.equalsIgnoreCase("AltPickup") ? InventoryUtils.INVENTORY_END : InventoryUtils.HOTBAR_END;
        return item == null ? InventoryUtils.findHardestBlock(InventoryUtils.HOTBAR_START, end) : InventoryUtils.find(item, InventoryUtils.HOTBAR_START, end);
    }

    public boolean isHolding(String switchMode, Item item) {
        if (!switchMode.equalsIgnoreCase("None")) return true;

        ItemStack stack = mc.player.getMainHandStack();
        return item == null ? stack.getItem() instanceof BlockItem : stack.getItem().equals(item);
    }

    public Target findTarget(List<AbstractClientPlayerEntity> players, double enemyRange, Predicate<PlayerEntity> filter, Function<PlayerEntity, List<BlockPos>> candidateSupplier) {
        Target optimalTarget = null;

        for (PlayerEntity player : players) {
            if (player == mc.player) continue;
            if (!player.isAlive() || player.getHealth() <= 0.0f) continue;
            if (mc.player.squaredDistanceTo(player) > MathHelper.square(enemyRange)) continue;
            if (Sydney.FRIEND_MANAGER.contains(player.getName().getString())) continue;
            if (filter != null && !filter.test(player)) continue;

            List<BlockPos> positions = candidateSupplier.apply(player);
            if (positions.isEmpty()) continue;

            if (optimalTarget == null || mc.player.squaredDistanceTo(player) < mc.player.squaredDistanceTo(optimalTarget.player())) {
                optimalTarget = new Target(player, positions);
            }
        }

        return optimalTarget;
    }

    @SubscribeEvent
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null) return;
        if (!(event.getPacket() instanceof PlayerInteractItemC2SPacket packet)) return;

        ItemStack stack = mc.player.getStackInHand(packet.getHand());
        long armedUntil = System.currentTimeMillis() + TELEPORT_ARM_TIME;

        if (stack.getItem() instanceof EnderPearlItem) pearlArmedUntil = armedUntil;
        else if (stack.getItem() == Items.CHORUS_FRUIT) chorusArmedUntil = armedUntil;
    }

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!(event.getPacket() instanceof PlaySoundS2CPacket packet)) return;

        SoundEvent sound = packet.getSound().value();
        long time = System.currentTimeMillis();

        if (sound == SoundEvents.ENTITY_ENDERMAN_TELEPORT && time <= pearlArmedUntil) lastTeleportTime = time;
        else if (sound == SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT && time <= chorusArmedUntil) lastTeleportTime = time;
    }

    public boolean teleportedRecently() {
        return System.currentTimeMillis() - lastTeleportTime <= TELEPORT_WINDOW;
    }

    private Direction getDirection(BlockPos position, List<BlockPos> placedPositions, Options options) {
        if (options.trackPlaced) return WorldUtils.getDirection(position, placedPositions, options.strictDirection);
        return WorldUtils.getDirection(position, options.strictDirection);
    }

    private void placeBlock(BlockPos position, Direction direction, Options options) {
        WorldUtils.placeBlock(position, direction, Hand.MAIN_HAND, options.action, options.rotate, options.attack, options.render);
    }
}
