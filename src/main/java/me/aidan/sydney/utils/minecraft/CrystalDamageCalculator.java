package me.aidan.sydney.utils.minecraft;

import net.minecraft.block.BlockState;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.Map;

public final class CrystalDamageCalculator {
    private static final double EXPLOSION_RADIUS = 12.0;

    private final Map<Key, Double> cache = new HashMap<>();

    public void beginCalculation() {
        cache.clear();
    }

    public static final class Profile {
        private final Box box;
        private final Vec3d position;
        private final boolean immune;
        private final boolean player;
        private final Difficulty difficulty;
        private final boolean living;
        private final float armor;
        private final float toughness;
        private final Integer resistance;
        private final int protection;

        private Profile(World world, Entity entity, Box predictedBox, Vec3d predictedPosition, boolean assumeBestArmor) {
            this.immune = entity.isImmuneToExplosion(null)
                    || (entity instanceof PlayerEntity creative && !(creative instanceof OtherClientPlayerEntity)
                    && EntityUtils.getGameMode(creative) == GameMode.CREATIVE);

            this.box = predictedBox != null ? predictedBox : entity.getBoundingBox();
            this.position = predictedPosition == null ? entity.getPos() : predictedPosition;
            this.player = entity instanceof PlayerEntity;
            this.difficulty = this.player ? world.getDifficulty() : null;

            if (entity instanceof LivingEntity livingEntity) {
                StatusEffectInstance effect = livingEntity.getStatusEffect(StatusEffects.RESISTANCE);

                this.living = true;
                this.armor = livingEntity.getArmor();
                this.toughness = (float) livingEntity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
                this.resistance = effect == null ? null : effect.getAmplifier();
                this.protection = assumeBestArmor ? bestProtection(livingEntity) : blastProtection(livingEntity);
            } else {
                this.living = false;
                this.armor = 0.0f;
                this.toughness = 0.0f;
                this.resistance = null;
                this.protection = 0;
            }
        }
    }

    public static Profile profile(World world, Entity entity, Box predictedBox, Vec3d predictedPosition, boolean assumeBestArmor) {
        return new Profile(world, entity, predictedBox, predictedPosition, assumeBestArmor);
    }


    public double damage(World world, Vec3d explosion, Entity entity, Vec3d predictedPosition,
                         boolean destroyBlocks, boolean assumeBestArmor, BlockPos ignoredBlock) {
        return damage(world, explosion, profile(world, entity, null, predictedPosition, assumeBestArmor), destroyBlocks, ignoredBlock);
    }


    public double damage(World world, Vec3d explosion, Profile profile, boolean destroyBlocks, BlockPos ignoredBlock) {
        if (profile.immune) return 0;

        double distance = profile.position.distanceTo(explosion);

        double normalized = distance / EXPLOSION_RADIUS;
        if (!(normalized <= 1.0)) return 0;

        double exposure = cachedExposure(world, explosion, profile.box, destroyBlocks, ignoredBlock);
        return mitigated(profile, distance, exposure);
    }

    public static double ceiling(Profile profile, Vec3d explosion) {
        if (profile.immune) return 0;

        double distance = profile.position.distanceTo(explosion);

        double normalized = distance / EXPLOSION_RADIUS;
        if (!(normalized <= 1.0)) return 0;

        return mitigated(profile, distance, 1.0);
    }

    private static float mitigated(Profile profile, double distance, double exposure) {
        float raw = (float) CrystalMath.rawExplosionDamage(distance, exposure);

        if (profile.player) {
            if (profile.difficulty == Difficulty.PEACEFUL) raw = 0.0f;
            else if (profile.difficulty == Difficulty.EASY) raw = Math.min(raw / 2.0f + 1.0f, raw);
            else if (profile.difficulty == Difficulty.HARD) raw *= 1.5f;
        }

        float reduced = raw;
        if (profile.living) {
            reduced = CrystalRules.damageAfterArmor(raw, profile.armor, profile.toughness);
            reduced = CrystalRules.damageAfterResistance(reduced, profile.resistance);

            if (profile.protection > 0) reduced = DamageUtil.getInflictedDamage(reduced, profile.protection);
        }

        return Math.max(reduced, 0.0f);
    }

    public static int blastProtection(LivingEntity entity) {
        int total = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmorSlot()) continue;

            ItemStack stack = entity.getEquippedStack(slot);
            if (stack.isEmpty()) continue;

            ItemEnchantmentsComponent enchantments = EnchantmentHelper.getEnchantments(stack);
            for (RegistryEntry<Enchantment> enchantment : enchantments.getEnchantments()) {
                int level = enchantments.getLevel(enchantment);
                if (enchantment.matchesKey(Enchantments.PROTECTION)) total += level;
                if (enchantment.matchesKey(Enchantments.BLAST_PROTECTION)) total += level * 2;
            }
        }

        return total;
    }

    private static int bestProtection(LivingEntity entity) {
        int pieces = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmorSlot() && !entity.getEquippedStack(slot).isEmpty()) pieces++;
        }
        return CrystalRules.bestProtection(pieces);
    }

    public static double exposure(World world, Vec3d explosion, Box box, boolean destroyBlocks, BlockPos ignoredBlock) {
        double sx = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double sy = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double sz = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        if (sx < 0.0 || sy < 0.0 || sz < 0.0) return 0.0;

        double ox = (1.0 - Math.floor(1.0 / sx) * sx) / 2.0;
        double oz = (1.0 - Math.floor(1.0 / sz) * sz) / 2.0;

        int clear = 0;
        int samples = 0;

        for (double x = 0.0; x <= 1.0; x += sx) {
            for (double y = 0.0; y <= 1.0; y += sy) {
                for (double z = 0.0; z <= 1.0; z += sz) {
                    Vec3d sample = new Vec3d(
                            box.minX + (box.maxX - box.minX) * x + ox,
                            box.minY + (box.maxY - box.minY) * y,
                            box.minZ + (box.maxZ - box.minZ) * z + oz);
                    if (clearRay(world, sample, explosion, destroyBlocks, ignoredBlock)) clear++;
                    samples++;
                }
            }
        }

        return samples == 0 ? 0.0 : (double) clear / (double) samples;
    }

    private double cachedExposure(World world, Vec3d explosion, Box box, boolean destroyBlocks, BlockPos ignoredBlock) {
        Key key = new Key(explosion, box, destroyBlocks, ignoredBlock);
        Double known = cache.get(key);
        if (known == null) {
            known = exposure(world, explosion, box, destroyBlocks, ignoredBlock);
            cache.put(key, known);
        }
        return known;
    }

    public static boolean clearRay(World world, Vec3d start, Vec3d end, boolean destroyBlocks, BlockPos ignoredBlock) {
        int x = floor(start.x), y = floor(start.y), z = floor(start.z);
        int endX = floor(end.x), endY = floor(end.y), endZ = floor(end.z);
        Vec3d current = start;
        WorldChunk chunk = null;

        for (int count = 0; count <= 33; count++) {
            BlockPos position = new BlockPos(x, y, z);
            int chunkX = x >> 4, chunkZ = z >> 4;
            if (chunk == null || chunk.getPos().x != chunkX || chunk.getPos().z != chunkZ) {
                chunk = world.getChunk(chunkX, chunkZ);
            }

            BlockState state = chunk.getBlockState(position);
            boolean ignored = position.equals(ignoredBlock)
                    || (destroyBlocks && CrystalRules.ignorableTerrain(state.getBlock().getBlastResistance()));
            if (!ignored) {
                VoxelShape shape = state.getCollisionShape(world, position);
                if (!shape.isEmpty() && shape.raycast(start, end, position) != null) return false;
            }

            if (x == endX && y == endY && z == endZ) return true;
            if (count == 33) break;

            Vec3d delta = end.subtract(current);
            double bx = x + ((x - endX) >>> 31), by = y + ((y - endY) >>> 31), bz = z + ((z - endZ) >>> 31);
            double tx = endX == x ? 2.0 : (bx - current.x) / delta.x;
            double ty = endY == y ? 2.0 : (by - current.y) / delta.y;
            double tz = endZ == z ? 2.0 : (bz - current.z) / delta.z;

            if (tx < ty && tx < tz) {
                current = new Vec3d(bx, current.y + delta.y * tx, current.z + delta.z * tx);
                x = floor(current.x) - ((endX - x) >>> 31);
                y = floor(current.y);
                z = floor(current.z);
            } else if (ty < tz) {
                current = new Vec3d(current.x + delta.x * ty, by, current.z + delta.z * ty);
                x = floor(current.x);
                y = floor(current.y) - ((endY - y) >>> 31);
                z = floor(current.z);
            } else {
                current = new Vec3d(current.x + delta.x * tz, current.y + delta.y * tz, bz);
                x = floor(current.x);
                y = floor(current.y);
                z = floor(current.z) - ((endZ - z) >>> 31);
            }
        }

        return true;
    }

    private static int floor(double value) {
        return (int) (value + 1073741824.0) - 1073741824;
    }

    private record Key(Vec3d explosion, Box box, boolean destroyBlocks, BlockPos ignoredBlock) {}
}
