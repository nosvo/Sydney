package me.aidan.sydney.modules.impl.combat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.*;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.miscellaneous.fakeplayer.FakePlayerModule;
import me.aidan.sydney.modules.impl.player.SpeedMineModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.minecraft.CrystalDamageCalculator;
import me.aidan.sydney.utils.minecraft.DamageUtils;
import me.aidan.sydney.utils.minecraft.InventoryUtils;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.rotations.RotationUtils;
import me.aidan.sydney.utils.system.Counter;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.particle.ParticleTypes;

import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RegisterModule(name = "AutoCrystal", description = "Automatically places and attacks crystals to annihilate your opponents.", category = Module.Category.COMBAT)
public class AutoCrystalModule extends Module {
    public BooleanSetting attack = new BooleanSetting("Attack", "Attack", "Automatically attacks crystals that are deemed safe.", true);
    public NumberSetting attackSpeed = new NumberSetting("AttackSpeed", "Speed", "The speed at which crystals will be attacked.", 20.0f, 0.1f, 20.0f);
    public NumberSetting attackRange = new NumberSetting("AttackRange", "Range", "The maximum distance at which crystals will be attacked.", 4.5, 0.0, 6.0);
    public NumberSetting attackWallsRange = new NumberSetting("AttackWallsRange", "WallsRange", "The maximum distance at which crystals will be attacked through walls.", 4.5, 0.0, 6.0);
    public NumberSetting minBreakDamage = new NumberSetting("MinBreakDamage", "MinBreak", "The minimum damage that has to be dealt to enemies when breaking crystals.", new BooleanSetting.Visibility(attack, true), 6.0, 0.0, 36.0);
    public NumberSetting maxSelfBreakDamage = new NumberSetting("MaxSelfBreakDamage", "MaxSelfBreak", "The maximum damage that can be dealt to you when breaking crystals.", new BooleanSetting.Visibility(attack, true), 10.0, 0.0, 36.0);
    public ModeSetting antiWeakness = new ModeSetting("AntiWeakness", "Allows you to attack crystals when weaknessed.", "None", new String[]{"None", "Normal", "Silent"});
    public BooleanSetting instant = new BooleanSetting("Instant", "Instantly attacks crystals once they spawn.", true);
    public BooleanSetting simulate = new BooleanSetting("Simulate", "ItsMahir tech lol", false);
    public BooleanSetting await = new BooleanSetting("Await", "Only attacks crystals that you placed while they are still within the ping window.", new BooleanSetting.Visibility(instant, true), true);
    public BooleanSetting inhibit = new BooleanSetting("Inhibit", "Prevents excessive attacks on crystals by blacklisting crystals when attacking them.", true);

    public BooleanSetting place = new BooleanSetting("Place", "Place", "Automatically places crystals on positions that are deemed safe and lethal enough.", true);
    public NumberSetting placeSpeed = new NumberSetting("PlaceSpeed", "Speed", "The speed at which crystals will be placed.", 20.0f, 0.1f, 20.0f);
    public NumberSetting placeRange = new NumberSetting("PlaceRange", "Range", "The maximum distance at which positions will be placed on.", 4.5, 0.0, 6.0);
    public NumberSetting placeWallsRange = new NumberSetting("PlaceWallsRange", "WallsRange", "The maximum distance at which positions will be placed on through walls.", 4.5, 0.0, 6.0);
    public NumberSetting minPlaceDamage = new NumberSetting("MinPlaceDamage", "MinPlace", "The minimum damage that has to be dealt to enemies when placing crystals.", new BooleanSetting.Visibility(place, true), 6.0, 0.0, 36.0);
    public NumberSetting maxSelfPlaceDamage = new NumberSetting("MaxSelfPlaceDamage", "MaxSelfPlace", "The maximum damage that can be dealt to you when placing crystals.", new BooleanSetting.Visibility(place, true), 10.0, 0.0, 36.0);
    public ModeSetting placements = new ModeSetting("Placements", "The version of the game that will be used for crystal placement calculations.", "Native", new String[]{"Native", "Protocol"});
    public BooleanSetting blockDestruction = new BooleanSetting("BlockDestruction", "Places crystals on top of mined blocks in order to damage opponents.", true);
    public ModeSetting autoSwitch = new ModeSetting("Switch", "Automatically switches to a crystal if you aren't currently holding one.", "None", new String[]{"None", "Normal", "Silent", "AltSwap"});
    public BooleanSetting switchBack = new BooleanSetting("SwitchBack", "Switches back to the previous slot once there is nothing left to place.", new ModeSetting.Visibility(autoSwitch, "Normal"), false);

    public ModeSetting sequential = new ModeSetting("Sequential", "The sequence that the module's processes will be run in.", "Strong", new String[]{"None", "Strict", "Strong"});
    public ModeSetting rotate = new ModeSetting("Rotate", "Automatically rotates to the crystal whenever attacking or placing.", "Normal", new String[]{"None", "Normal", "Packet"});
    public ModeSetting swing = new ModeSetting("Swing", "The hand that will be used for swinging.", "Default", new String[]{"Default", "None", "Packet", "Mainhand", "Offhand", "Both"});
    public BooleanSetting yawStep = new BooleanSetting("YawStep", "Performs your rotations over multiple ticks.", false);
    public NumberSetting yawStepThreshold = new NumberSetting("YawStepThreshold", "Threshold", "The threshold in order for yaw to be modified.", new BooleanSetting.Visibility(yawStep, true), 75, 1, 180);
    public NumberSetting extrapolation = new NumberSetting("Extrapolation", "Extrapolates the target's position to calculate positions ahead of time.", 0, 0, 20);
    public NumberSetting selfExtrapolation = new NumberSetting("SelfExtrapolation", "Extrapolates your own position to calculate self damage ahead of time.", 0, 0, 20);
    public NumberSetting enemyRange = new NumberSetting("EnemyRange", "The maximum distance at which enemies can be at.", 10.0, 0.0, 24.0);
    public BooleanSetting whileEating = new BooleanSetting("WhileEating", "Places and attacks crystals while eating or using items.", true);

    public BooleanSetting facePlace = new BooleanSetting("FacePlace", "Whether or not to faceplace when the target's health or armor durability is low.", true);
    public NumberSetting health = new NumberSetting("Health", "The health that the target needs to be at in order for the module to start faceplacing.", new BooleanSetting.Visibility(facePlace, true), 8.0f, 0.0f, 36.0f);
    public NumberSetting durability = new NumberSetting("Durability", "The percentage that one of the target's armor pieces needs to be at in order to start faceplacing.", new BooleanSetting.Visibility(facePlace, true), 10, 1, 100);

    public BooleanSetting antiSuicide = new BooleanSetting("AntiSuicide", "Prevents crystals from accidentally killing you when you're low on health.", true);
    public BooleanSetting ignoreTerrain = new BooleanSetting("IgnoreTerrain", "Ignores terrain that can be destroyed when calculating damage.", true);

    public ModeSetting animationMode = new ModeSetting("Animation", "The animation that will be applied to the rendering.", "Static", new String[]{"Static", "Slide"});
    public ModeSetting mode = new ModeSetting("Mode", "The mode for the auto crystal render.", "Fade", new String[]{"Fade", "Shrink"});
    public NumberSetting duration = new NumberSetting("Duration", "The duration for the place render.", 300, 0, 1000);
    public NumberSetting slideSmoothness = new NumberSetting("Smoothness", "The smoothness for the slide while place position is changing.", 1, 0, 20);
    public ModeSetting renderMode = new ModeSetting("RenderMode", "The rendering that will be applied to the target position.", "Both", new String[]{"None", "Fill", "Outline", "Both"});
    public ColorSetting fillColor = new ColorSetting("FillColor", "The color that will be used for the fill rendering.", new ModeSetting.Visibility(renderMode, "Fill", "Both"), ColorUtils.getDefaultFillColor());
    public ColorSetting outlineColor = new ColorSetting("OutlineColor", "The color that will be used for the outline rendering.", new ModeSetting.Visibility(renderMode, "Outline", "Both"), ColorUtils.getDefaultOutlineColor());
    public BooleanSetting renderDamage = new BooleanSetting("RenderDamage", "Damage", "Renders the damage that the position will do to the opponent.", false);
    public BooleanSetting icon = new BooleanSetting("Icon", "Renders a customizable crystal icon on the rendered position.", false);
    public ColorSetting iconColor = new ColorSetting("IconColor", "The color that will be used for the crystal icon rendering.", new BooleanSetting.Visibility(icon, true), ColorUtils.getDefaultColor());

    private final Map<Integer, Long> attackedCrystals = new ConcurrentHashMap<>();
    private final Map<BlockPos, Long> placedCrystals = new ConcurrentHashMap<>();
    private final Map<BlockPos, Long> countedCrystals = new ConcurrentHashMap<>();
    private final Map<BlockPos, EndCrystalEntity> simulatedCrystals = new ConcurrentHashMap<>();
    private final Map<BlockPos, Long> simulatedCrystalTimes = new ConcurrentHashMap<>();
    private final Set<Integer> simulatedCrystalIds = ConcurrentHashMap.newKeySet();
    private final Map<Integer, HiddenCrystal> overlapHiddenCrystals = new ConcurrentHashMap<>();

    private final Timer attackTimer = new Timer();
    private final Timer placeTimer = new Timer();

    private boolean alternate = false;

    private int switchBackSlot = -1;
    private int nextSimulatedCrystalId = -1;

    @Getter private PlayerEntity target = null;

    private EndCrystalEntity attackTarget = null;
    private PlaceTarget placeTarget = null;

    private String calculationTime = "0.00ms";
    private int calculationCount = 0;
    @Getter private String calculationDamage = "0.0";

    private final Counter crystalCounter = new Counter();
    private int crystalsPerSecond = 0;

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (!simulate.getValue()) clearSimulatedCrystals();
        else {
            long now = System.currentTimeMillis();
            expireSimulatedCrystals(now);
            maintainSimulatedCrystalVisibility();
        }

        long now = System.currentTimeMillis();
        long ping = Sydney.SERVER_MANAGER.getPing();

        attackedCrystals.entrySet().removeIf(entry -> now - entry.getValue() > ping + 100L);
        placedCrystals.entrySet().removeIf(entry -> now - entry.getValue() > ping * 2L + (20 - attackSpeed.getValue().floatValue()) * 50L);
        countedCrystals.entrySet().removeIf(entry -> now - entry.getValue() > ping * 2L);

        crystalsPerSecond = crystalCounter.getCount();

        long startTime = System.nanoTime();

        attackTarget = calculateCrystals();
        placeTarget = calculatePlacements(null);

        calculationTime = new DecimalFormat("0.00").format((System.nanoTime() - startTime) / 1000000.0) + "ms";
        calculationCount = placeTarget == null ? 0 : placeTarget.getCalculations();
        calculationDamage = placeTarget == null ? "0.0" : new DecimalFormat("0.0").format(placeTarget.getDamage());

        target = placeTarget == null ? null : placeTarget.getPlayer();

        if (sequential.getValue().equalsIgnoreCase("None")) {
            alternate = !alternate;

            if (alternate) {
                if (attack.getValue()) attackCrystals();
            } else if (place.getValue()) {
                placeCrystals(false);
            }

            return;
        }

        if (attack.getValue()) attackCrystals();
        if (place.getValue()) placeCrystals(false);
    }

    @SubscribeEvent
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!(event.getEntity() instanceof EndCrystalEntity crystal)) return;
        if (simulatedCrystalIds.contains(crystal.getId())) return;

        if (simulate.getValue()) hideActualCrystal(crystal);

        if (!attack.getValue() || !instant.getValue()) return;
        if (!attackTimer.hasTimeElapsed(1000.0f - attackSpeed.getValue().floatValue() * 50.0f))
            return;

        if (inhibit.getValue() && attackedCrystals.containsKey(crystal.getId())) return;
        if (await.getValue() && !placedCrystals.containsKey(crystal.getBlockPos().down())) return;
        if (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackRange.getValue().doubleValue())) return;
        if (!mc.world.getWorldBorder().contains(crystal.getBlockPos())) return;
        if (!WorldUtils.canSee(crystal) && (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackWallsRange.getValue().doubleValue())))
            return;

        if (rotate.getValue().equalsIgnoreCase("Packet")) Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(Vec3d.ofCenter(crystal.getBlockPos(), 0)));
        if (rotate.getValue().equalsIgnoreCase("Normal")) Sydney.ROTATION_MANAGER.rotate(calculateRotations(Vec3d.ofCenter(crystal.getBlockPos(), 0)), Sydney.ROTATION_MANAGER.getModulePriority(this));

        attack(crystal);

        if (sequential.getValue().equalsIgnoreCase("Strong") && place.getValue()) {
            placeCrystals(true);
        }
    }

    @SubscribeEvent
    public void onDestroyBlock(DestroyBlockEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (!blockDestruction.getValue()) return;
        if (!placeTimer.hasTimeElapsed(1000.0f - placeSpeed.getValue().floatValue() * 50.0f)) return;

        BlockPos minedPosition = event.getPosition();
        if (minedPosition == null) return;

        int slot = InventoryUtils.findHotbar(Items.END_CRYSTAL);
        int previousSlot = mc.player.getInventory().selectedSlot;
        boolean switched = false;

        if (!autoSwitch.getValue().equalsIgnoreCase("None") && slot == -1 && (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL && mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL))
            return;

        PlaceTarget mineTarget = calculatePlacements(minedPosition);
        if (mineTarget == null || mineTarget.getPosition() == null) {
            Sydney.RENDER_MANAGER.setRenderPosition(null);
            return;
        }

        BlockPos position = mineTarget.getPosition();
        Sydney.RENDER_MANAGER.setRenderPosition(position);

        if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeRange.getValue().doubleValue())) return;
        if (!WorldUtils.canSeeBlockFace(position) && (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeWallsRange.getValue().doubleValue())))
            return;

        if (rotate.getValue().equalsIgnoreCase("Normal")) Sydney.ROTATION_MANAGER.rotate(calculateRotations(Vec3d.ofCenter(position, 1)), this, Sydney.ROTATION_MANAGER.getModulePriority(this) + 1);
        if (rotate.getValue().equalsIgnoreCase("Packet")) Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(Vec3d.ofCenter(position, 1)));
        for (Entity entity : mc.world.getOtherEntities(null, new Box(position.up())).stream().filter(entity -> entity instanceof EndCrystalEntity).toList()) {
            if (rotate.getValue().equalsIgnoreCase("Packet")) Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(entity));
            mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.attack(entity, mc.player.isSneaking()));
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));

            break;
        }

        SpeedMineModule module = Sydney.MODULE_MANAGER.getModule(SpeedMineModule.class);
        boolean flag = module.switchReset.getValue() && (module.switchMode.getValue().equalsIgnoreCase("Normal") || module.switchMode.getValue().equalsIgnoreCase("AltSwap") || module.switchMode.getValue().equalsIgnoreCase("AltPickup"));

        if (!autoSwitch.getValue().equalsIgnoreCase("None") && mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL && mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL) {
            if (!flag && shouldSwitchBack()) switchBackSlot = previousSlot;
            InventoryUtils.switchSlot(flag ? "AltSwap" : autoSwitch.getValue(), slot, previousSlot);
            switched = true;
        }

        place(position);

        if (switched && (flag || !autoSwitch.getValue().equalsIgnoreCase("Normal"))) {
            InventoryUtils.switchBack(flag ? "AltSwap" : autoSwitch.getValue(), slot, previousSlot);
        }
    }

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (event.getPacket() instanceof EntitySpawnS2CPacket packet) {
            BlockPos position = BlockPos.ofFloored(packet.getX(), packet.getY(), packet.getZ()).add(0, -1, 0);
            if (countedCrystals.containsKey(position)) {
                countedCrystals.remove(position);

                crystalCounter.increment();
                crystalsPerSecond = crystalCounter.getCount();
            }
        }
    }

    @Override
    public void onEnable() {
        switchBackSlot = -1;
    }

    @Override
    public void onDisable() {
        restorePreviousSlot();

        Sydney.RENDER_MANAGER.setRenderPosition(null);

        attackedCrystals.clear();
        placedCrystals.clear();
        countedCrystals.clear();
        clearSimulatedCrystals();

        alternate = false;

        target = null;
        attackTarget = null;
        placeTarget = null;

        calculationTime = "0.00ms";
        calculationCount = 0;
        calculationDamage = "0.0";

        crystalCounter.reset();
    }

    @Override
    public String getMetaData() {
        return calculationTime + ", " + calculationCount + ", " + calculationDamage + ", " + crystalsPerSecond;
    }

    private void attackCrystals() {
        EndCrystalEntity overrideCrystal = null;

        boolean flag = placeTarget != null && placeTarget.obstructions != null && !placeTarget.obstructions.isEmpty();
        for (Entity entity : flag ? placeTarget.obstructions : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal)) continue;
            if (simulatedCrystalIds.contains(crystal.getId())) continue;
            if (!crystal.isAlive()) continue;
            if (inhibit.getValue() && attackedCrystals.containsKey(entity.getId())) continue;
            if (!flag && !placedCrystals.containsKey(crystal.getBlockPos().down())) continue;
            if (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackRange.getValue().doubleValue())) continue;
            if (!mc.world.getWorldBorder().contains(crystal.getBlockPos())) continue;
            if (!WorldUtils.canSee(crystal) && (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackWallsRange.getValue().doubleValue())))
                continue;

            overrideCrystal = crystal;
            break;
        }

        EndCrystalEntity crystal = overrideCrystal == null ? attackTarget : overrideCrystal;
        if (crystal == null || !crystal.isAlive()) return;

        if (rotate.getValue().equalsIgnoreCase("Normal")) Sydney.ROTATION_MANAGER.rotate(calculateRotations(Vec3d.ofCenter(crystal.getBlockPos(), 0)), Sydney.ROTATION_MANAGER.getModulePriority(this));

        if (!attackTimer.hasTimeElapsed(1000.0f - attackSpeed.getValue().floatValue() * 50.0f)) return;

        if (rotate.getValue().equalsIgnoreCase("Packet")) Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(Vec3d.ofCenter(crystal.getBlockPos(), 0)));

        attack(crystal);
    }

    private void placeCrystals(boolean chained) {
        PlaceTarget placeTarget = this.placeTarget;
        if (placeTarget == null || placeTarget.getPosition() == null) {
            Sydney.RENDER_MANAGER.setRenderPosition(null);
            if (!chained && place.getValue() && !shouldPause()) restorePreviousSlot();
            return;
        }

        int slot = InventoryUtils.findHotbar(Items.END_CRYSTAL);
        int previousSlot = mc.player.getInventory().selectedSlot;

        if (!autoSwitch.getValue().equalsIgnoreCase("None") && slot == -1 && (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL && mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL))
            return;

        BlockPos position = placeTarget.getPosition();
        Sydney.RENDER_MANAGER.setRenderPosition(position);

        if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeRange.getValue().doubleValue())) return;
        if (!mc.world.getWorldBorder().contains(position)) return;
        if (mc.world.getBlockState(position).getBlock() != Blocks.OBSIDIAN && mc.world.getBlockState(position).getBlock() != Blocks.BEDROCK) return;
        if (!mc.world.getBlockState(position.add(0, 1, 0)).isAir() || (placements.getValue().equalsIgnoreCase("Protocol") && !mc.world.getBlockState(position.add(0, 2, 0)).isAir())) return;
        if (!WorldUtils.canSeeBlockFace(position) && (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeWallsRange.getValue().doubleValue()))) return;
        if (mc.world.getOtherEntities(null, new Box(position.add(0, 1, 0))).stream().anyMatch(entity -> entity.isAlive() && !(entity instanceof ExperienceOrbEntity) && !(entity instanceof EndCrystalEntity))) return;

        if (rotate.getValue().equalsIgnoreCase("Normal")) Sydney.ROTATION_MANAGER.rotate(calculateRotations(Vec3d.ofCenter(position, 1)), Sydney.ROTATION_MANAGER.getModulePriority(this));

        if (!chained && !placeTimer.hasTimeElapsed(1000.0f - placeSpeed.getValue().floatValue() * 50.0f)) return;

        boolean switched = false;

        if (rotate.getValue().equalsIgnoreCase("Packet")) Sydney.ROTATION_MANAGER.packetRotate(RotationUtils.getRotations(Vec3d.ofCenter(position, 1)));

        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL && mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL) {
            if (shouldSwitchBack()) switchBackSlot = previousSlot;
            InventoryUtils.switchSlot(autoSwitch.getValue(), slot, previousSlot);
            switched = true;
        }

        place(position);

        if (switched && !autoSwitch.getValue().equalsIgnoreCase("Normal")) {
            InventoryUtils.switchBack(autoSwitch.getValue(), slot, previousSlot);
        }
    }

    private EndCrystalEntity calculateCrystals() {
        if (!attack.getValue()) return null;
        if (shouldPause()) return null;

        DamageUtils.beginCrystalCalculation();

        List<PlayerEntity> players = getPlayers();
        if (players.isEmpty()) return null;

        List<Enemy> enemies = createEnemies(players, minBreakDamage.getValue().floatValue());
        SelfContext self = createSelf(maxSelfBreakDamage.getValue().floatValue());
        boolean terrain = ignoreTerrain.getValue();

        EndCrystalEntity optimalCrystal = null;
        float optimalDamage = 0.0f;

        for (Entity entity : mc.world.getEntities()) {
            if (simulatedCrystalIds.contains(entity.getId())) continue;
            if (!(entity instanceof EndCrystalEntity crystal)) continue;
            if (!crystal.isAlive()) continue;
            if (inhibit.getValue() && attackedCrystals.containsKey(entity.getId())) continue;
            if (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackRange.getValue().doubleValue())) continue;
            if (!mc.world.getWorldBorder().contains(crystal.getBlockPos())) continue;
            if (!WorldUtils.canSee(crystal) && (crystal.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > MathHelper.square(attackWallsRange.getValue().doubleValue())))
                continue;

            Vec3d explosion = Vec3d.ofCenter(crystal.getBlockPos(), 0);
            Boolean selfSafe = null;

            for (Enemy enemy : enemies) {
                float ceiling = DamageUtils.getCrystalCeiling(enemy.profile, explosion);
                if (!enemy.accepts(ceiling) || ceiling <= optimalDamage) continue;

                float damage = DamageUtils.getCrystalDamage(enemy.profile, explosion, null, terrain);
                if (!enemy.accepts(damage) || !(damage > optimalDamage)) continue;

                if (self != null && selfSafe == null) selfSafe = self.accepts(DamageUtils.getCrystalDamage(self.profile, explosion, null, terrain));
                if (selfSafe != null && !selfSafe) break;

                optimalCrystal = crystal;
                optimalDamage = damage;
            }
        }

        return optimalCrystal;
    }

    private PlaceTarget calculatePlacements(BlockPos exception) {
        if (!place.getValue()) return null;

        DamageUtils.beginCrystalCalculation();

        if (shouldPause() || ((autoSwitch.getValue().equalsIgnoreCase("None") || InventoryUtils.findHotbar(Items.END_CRYSTAL) == -1) && (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL && mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL)))
            return null;

        List<PlayerEntity> players = getPlayers();
        if (players.isEmpty()) return null;

        List<Enemy> enemies = createEnemies(players, minPlaceDamage.getValue().floatValue());
        SelfContext self = createSelf(maxSelfPlaceDamage.getValue().floatValue());
        boolean terrain = ignoreTerrain.getValue();

        List<Candidate> candidates = new ArrayList<>();
        List<Candidate> obstructed = new ArrayList<>();

        for (int i = 0; i < Sydney.WORLD_MANAGER.getRadius(Math.max(placeRange.getValue().doubleValue(), placeWallsRange.getValue().doubleValue())); i++) {
            BlockPos position = mc.player.getBlockPos().add(Sydney.WORLD_MANAGER.getOffset(i));

            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeRange.getValue().doubleValue())) continue;
            if (!mc.world.getWorldBorder().contains(position)) continue;
            if (mc.world.getBlockState(position).getBlock() != Blocks.OBSIDIAN && mc.world.getBlockState(position).getBlock() != Blocks.BEDROCK) continue;
            if (!mc.world.getBlockState(position.add(0, 1, 0)).isAir() || (placements.getValue().equalsIgnoreCase("Protocol") && !mc.world.getBlockState(position.add(0, 2, 0)).isAir())) continue;

            if (!WorldUtils.canSeeBlockFace(position) && (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(placeWallsRange.getValue().doubleValue()))) continue;
            if (mc.world.getOtherEntities(null, new Box(position.add(0, 1, 0))).stream().anyMatch(entity -> entity.isAlive() && !(entity instanceof ExperienceOrbEntity) && !(entity instanceof EndCrystalEntity))) continue;

            Entity obstruction = mc.world.getOtherEntities(null, new Box(position.add(0, 1, 0))).stream().filter(entity -> entity instanceof EndCrystalEntity crystal && crystal.age >= (20 - attackSpeed.getValue().intValue()) + 15).findFirst().orElse(null);

            Vec3d explosion = Vec3d.ofCenter(position, 1);
            Candidate candidate = new Candidate(i, position, explosion, obstruction, enemies.size());

            boolean viable = false;
            for (int e = 0; e < enemies.size(); e++) {
                float ceiling = DamageUtils.getCrystalCeiling(enemies.get(e).profile, explosion);
                candidate.ceilings[e] = ceiling;

                if (enemies.get(e).accepts(ceiling)) {
                    viable = true;
                    candidate.ceiling = Math.max(candidate.ceiling, ceiling);
                }
            }

            if (!viable) continue;

            if (exception == null && obstruction != null) obstructed.add(candidate);
            else candidates.add(candidate);
        }

        List<Entity> obstructions = new ArrayList<>();
        int calculations = 0;

        for (Candidate candidate : obstructed) {
            for (int e = 0; e < enemies.size(); e++) {
                Enemy enemy = enemies.get(e);
                if (!enemy.accepts(candidate.ceilings[e])) continue;

                calculations++;
                if (!enemy.accepts(DamageUtils.getCrystalDamage(enemy.profile, candidate.explosion, exception, terrain))) continue;

                if (isSelfSafe(self, candidate, exception)) obstructions.add(candidate.obstruction);
                break;
            }
        }

        candidates.sort((a, b) -> {
            int byCeiling = Float.compare(b.ceiling, a.ceiling);
            return byCeiling != 0 ? byCeiling : Integer.compare(a.index, b.index);
        });

        BlockPos optimalPosition = null;
        PlayerEntity optimalPlayer = null;
        float optimalDamage = 0.0f;
        int optimalKey = Integer.MAX_VALUE;

        for (Candidate candidate : candidates) {
            if (candidate.ceiling < optimalDamage) break;

            for (int e = 0; e < enemies.size(); e++) {
                Enemy enemy = enemies.get(e);

                float ceiling = candidate.ceilings[e];
                if (!enemy.accepts(ceiling)) continue;
                if (ceiling < optimalDamage || (ceiling == optimalDamage && optimalPosition == null)) continue;

                calculations++;
                float damage = DamageUtils.getCrystalDamage(enemy.profile, candidate.explosion, exception, terrain);
                if (!enemy.accepts(damage)) continue;

                int key = candidate.index * enemies.size() + e;
                if (!(damage > optimalDamage || (damage == optimalDamage && optimalPosition != null && key < optimalKey))) continue;

                if (!isSelfSafe(self, candidate, exception)) break;

                optimalPosition = candidate.position;
                optimalPlayer = enemy.player;
                optimalDamage = damage;
                optimalKey = key;
            }
        }

        if (optimalPosition == null) return new PlaceTarget(null, null, obstructions, null, 0.0f, calculations);
        return new PlaceTarget(optimalPosition, optimalPlayer, obstructions, exception, optimalDamage, calculations);
    }

    private List<Enemy> createEnemies(List<PlayerEntity> players, float baseMinimum) {
        int ticks = extrapolation.getValue().intValue();

        List<Enemy> enemies = new ArrayList<>(players.size());
        for (PlayerEntity player : players) {
            enemies.add(new Enemy(
                    player,
                    DamageUtils.getCrystalProfile(player, PositionUtils.extrapolate(player, ticks)),
                    getMinimumDamage(player, baseMinimum),
                    player.getHealth() + player.getAbsorptionAmount()));
        }

        return enemies;
    }

    private SelfContext createSelf(float maximum) {
        if (Sydney.MODULE_MANAGER.getModule(SuicideModule.class).isToggled()) return null;

        Box predicted = PositionUtils.extrapolate(mc.player, selfExtrapolation.getValue().intValue());

        return new SelfContext(
                DamageUtils.getCrystalProfile(mc.player, predicted),
                maximum,
                mc.player.getHealth() + mc.player.getAbsorptionAmount(),
                antiSuicide.getValue());
    }

    private boolean isSelfSafe(SelfContext self, Candidate candidate, BlockPos exception) {
        if (self == null) return true;

        if (candidate.selfSafe == null) {
            candidate.selfSafe = self.accepts(DamageUtils.getCrystalDamage(self.profile, candidate.explosion, exception, ignoreTerrain.getValue()));
        }

        return candidate.selfSafe;
    }

    private float[] calculateRotations(Vec3d vec3d) {
        float[] rotations = RotationUtils.getRotations(vec3d);

        if (yawStep.getValue()) {
            float yaw;

            float difference = Sydney.ROTATION_MANAGER.getServerYaw() - rotations[0];
            if (Math.abs(difference) > 180.0f) difference += difference > 0.0f ? -360.0f : 360.0f;

            float deltaYaw = (difference > 0.0f ? -1 : 1) * yawStepThreshold.getValue().floatValue();

            if (Math.abs(difference) > yawStepThreshold.getValue().floatValue()) yaw = Sydney.ROTATION_MANAGER.getServerYaw() + deltaYaw;
            else yaw = rotations[0];

            rotations[0] = yaw;
        }

        return RotationUtils.sanitize(rotations[0], rotations[1]);
    }

    private void attack(EndCrystalEntity crystal) {
        int previousSlot = mc.player.getInventory().selectedSlot;
        boolean switched = false;

        if (!antiWeakness.getValue().equalsIgnoreCase("None") && mc.player.hasStatusEffect(StatusEffects.WEAKNESS)) {
            int slot = InventoryUtils.findBestSword(InventoryUtils.HOTBAR_START, InventoryUtils.HOTBAR_END);
            if (slot != -1) {
                InventoryUtils.switchSlot(antiWeakness.getValue(), slot, previousSlot);
                switched = true;
            }
        }

        mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(crystal, mc.player.isSneaking()));
        mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));

        if (simulate.getValue()) simulateCrystalBreak(crystal);

        if (switched) {
            InventoryUtils.switchBack(antiWeakness.getValue(), 0, previousSlot);
        }

        attackedCrystals.put(crystal.getId(), System.currentTimeMillis());
        attackTimer.reset();
    }

    private void place(BlockPos position) {
        Hand hand = mc.player.getOffHandStack().getItem() == Items.END_CRYSTAL ? Hand.OFF_HAND : Hand.MAIN_HAND;
        Direction direction = WorldUtils.getClosestDirection(position, true);

        mc.getNetworkHandler().sendPacket(new PlayerInteractBlockC2SPacket(hand, new BlockHitResult(WorldUtils.getHitVector(position, direction), direction, position, false), 0));

        switch (swing.getValue()) {
            case "Default" -> mc.player.swingHand(hand);
            case "Packet" -> mc.getNetworkHandler().sendPacket(new HandSwingC2SPacket(hand));
            case "Mainhand" -> mc.player.swingHand(Hand.MAIN_HAND);
            case "Offhand" -> mc.player.swingHand(Hand.OFF_HAND);
            case "Both" -> {
                mc.player.swingHand(Hand.MAIN_HAND);
                mc.player.swingHand(Hand.OFF_HAND);
            }
        }

        placedCrystals.put(position, System.currentTimeMillis());
        countedCrystals.put(position, System.currentTimeMillis());
        if (simulate.getValue()) simulateCrystalPlace(position);
        placeTimer.reset();
    }

    private void simulateCrystalPlace(BlockPos position) {
        clearSimulatedCrystalVisuals();

        EndCrystalEntity crystal = new EndCrystalEntity(mc.world,
                position.getX() + 0.5, position.getY() + 1.0, position.getZ() + 0.5);
        crystal.setShowBottom(false);
        crystal.setId(nextSimulatedCrystalId--);
        if (nextSimulatedCrystalId >= 0) nextSimulatedCrystalId = -1;

        simulatedCrystals.put(position.toImmutable(), crystal);
        simulatedCrystalTimes.put(position.toImmutable(), System.currentTimeMillis());
        simulatedCrystalIds.add(crystal.getId());
        maintainSimulatedCrystalVisibility();
        ((ClientWorld) mc.world).addEntity(crystal);
        mc.world.playSound(position.getX() + 0.5, position.getY() + 1.0, position.getZ() + 0.5,
                SoundEvents.BLOCK_GLASS_PLACE, SoundCategory.BLOCKS, 0.7f, 1.0f, false);
    }

    private void simulateCrystalBreak(EndCrystalEntity crystal) {
        clearSimulatedCrystalVisuals();
        hideActualCrystal(crystal);

        mc.world.playSound(crystal.getX(), crystal.getY(), crystal.getZ(),
                SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 4.0f,
                (1.0f + (mc.world.random.nextFloat() - mc.world.random.nextFloat()) * 0.2f) * 0.7f, false);
        mc.world.addParticle(ParticleTypes.EXPLOSION, crystal.getX(), crystal.getY(), crystal.getZ(), 0.0, 0.0, 0.0);
    }

    private void hideActualCrystal(EndCrystalEntity crystal) {
        overlapHiddenCrystals.computeIfAbsent(crystal.getId(), id -> {
            return new HiddenCrystal(crystal, crystal.isInvisible());
        });
        crystal.setInvisible(true);
    }

    private void maintainSimulatedCrystalVisibility() {
        for (Map.Entry<Integer, HiddenCrystal> entry : overlapHiddenCrystals.entrySet()) {
            HiddenCrystal hidden = entry.getValue();
            if (mc.world.getEntityById(entry.getKey()) != hidden.crystal()) {
                overlapHiddenCrystals.remove(entry.getKey());
                continue;
            }

            hidden.crystal().setInvisible(true);
        }

        // Simulate replaces every server-rendered crystal locally, so stacked real entities
        // can never show through or multiply around the single preview crystal.
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EndCrystalEntity crystal && !simulatedCrystalIds.contains(crystal.getId())) {
                hideActualCrystal(crystal);
            }
        }
    }

    private void expireSimulatedCrystals(long now) {
        for (Map.Entry<BlockPos, Long> entry : simulatedCrystalTimes.entrySet()) {
            if (now - entry.getValue() <= 100L) continue;
            EndCrystalEntity crystal = simulatedCrystals.remove(entry.getKey());
            simulatedCrystalTimes.remove(entry.getKey());
            if (crystal != null) removeSimulatedCrystal(crystal);
        }
    }

    private void removeSimulatedCrystal(EndCrystalEntity crystal) {
        simulatedCrystalIds.remove(crystal.getId());
        if (mc.world != null) mc.world.removeEntity(crystal.getId(), Entity.RemovalReason.DISCARDED);
    }

    private void clearSimulatedCrystalVisuals() {
        if (mc.world != null) simulatedCrystals.values().forEach(this::removeSimulatedCrystal);
        simulatedCrystals.clear();
        simulatedCrystalTimes.clear();
    }

    private void clearSimulatedCrystals() {
        clearSimulatedCrystalVisuals();
        simulatedCrystalIds.clear();
        overlapHiddenCrystals.forEach((id, hidden) -> {
            if (mc.world != null && mc.world.getEntityById(id) == hidden.crystal()) {
                hidden.crystal().setInvisible(hidden.wasInvisible());
            }
        });
        overlapHiddenCrystals.clear();
    }

    private record HiddenCrystal(EndCrystalEntity crystal, boolean wasInvisible) { }

    private boolean shouldSwitchBack() {
        return autoSwitch.getValue().equalsIgnoreCase("Normal") && switchBack.getValue();
    }

    private void restorePreviousSlot() {
        if (mc.player == null || mc.world == null) return;
        if (!shouldSwitchBack() || switchBackSlot == -1) return;

        InventoryUtils.switchSlot("Normal", switchBackSlot, mc.player.getInventory().selectedSlot);
        switchBackSlot = -1;
    }

    private List<PlayerEntity> getPlayers() {
        List<PlayerEntity> players = new ArrayList<>();
        if (Sydney.MODULE_MANAGER.getModule(SuicideModule.class).isToggled()) {
            players.add(mc.player);
            return players;
        }

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (isValidTarget(player)) players.add(player);
        }

        FakePlayerModule fakePlayer = Sydney.MODULE_MANAGER.getModule(FakePlayerModule.class);
        if (fakePlayer.isToggled() && fakePlayer.getPlayer() != null && isValidTarget(fakePlayer.getPlayer())) {
            players.add(fakePlayer.getPlayer());
        }

        return players;
    }

    private boolean isValidTarget(PlayerEntity player) {
        if (player == mc.player) return false;
        if (!player.isAlive()) return false;
        if (mc.player.squaredDistanceTo(player) > MathHelper.square(enemyRange.getValue().doubleValue())) return false;
        return !Sydney.FRIEND_MANAGER.contains(player.getName().getString());
    }

    private boolean shouldPause() {
        return !whileEating.getValue() && mc.player.isUsingItem();
    }

    private float getMinimumDamage(PlayerEntity player, float minimumDamage) {
        if (player == null || !facePlace.getValue()) return minimumDamage;

        if ((player.getHealth() + player.getAbsorptionAmount()) <= health.getValue().floatValue()) return Math.min(minimumDamage, 2.0f);

        for (ItemStack stack : player.getArmorItems()) {
            if (stack == null || !(stack.getItem() instanceof ArmorItem)) continue;
            if (Math.round(((stack.getMaxDamage() - stack.getDamage()) * 100.0) / stack.getMaxDamage()) <= durability.getValue().intValue()) {
                return Math.min(minimumDamage, 2.0f);
            }
        }

        return minimumDamage;
    }

    @Getter @AllArgsConstructor
    public static class PlaceTarget {
        private BlockPos position;
        private PlayerEntity player;
        private List<Entity> obstructions;
        private BlockPos exception;
        private float damage;
        private int calculations;

        public PlaceTarget clone() {
            return new PlaceTarget(position, player, obstructions, exception, damage, calculations);
        }
    }

    private static final class Enemy {
        private final PlayerEntity player;
        private final CrystalDamageCalculator.Profile profile;
        private final float minimumDamage;
        private final float health;

        private Enemy(PlayerEntity player, CrystalDamageCalculator.Profile profile, float minimumDamage, float health) {
            this.player = player;
            this.profile = profile;
            this.minimumDamage = minimumDamage;
            this.health = health;
        }

        private boolean accepts(float damage) {
            return !(damage < minimumDamage && damage < health);
        }
    }

    private static final class SelfContext {
        private final CrystalDamageCalculator.Profile profile;
        private final float maximum;
        private final float health;
        private final boolean antiSuicide;

        private SelfContext(CrystalDamageCalculator.Profile profile, float maximum, float health, boolean antiSuicide) {
            this.profile = profile;
            this.maximum = maximum;
            this.health = health;
            this.antiSuicide = antiSuicide;
        }

        private boolean accepts(float damage) {
            if (damage > maximum) return false;
            return !(antiSuicide && damage > health);
        }
    }

    private static final class Candidate {
        private final int index;
        private final BlockPos position;
        private final Vec3d explosion;
        private final Entity obstruction;
        private final float[] ceilings;

        private float ceiling = Float.NEGATIVE_INFINITY;
        private Boolean selfSafe = null;

        private Candidate(int index, BlockPos position, Vec3d explosion, Entity obstruction, int enemies) {
            this.index = index;
            this.position = position;
            this.explosion = explosion;
            this.obstruction = obstruction;
            this.ceilings = new float[enemies];
        }
    }
}
