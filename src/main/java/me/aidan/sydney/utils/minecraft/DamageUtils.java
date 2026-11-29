package me.aidan.sydney.utils.minecraft;

import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

public class DamageUtils implements IMinecraft {
    private static final Map<String, Integer> PROTECTION_MAP = new HashMap<>() {{
        put("protection", 1);
        put("blast_protection", 2);
        put("projectile_protection", 1);
        put("feather_falling", 1);
        put("fire_protection", 1);
    }};

    private static final ThreadLocal<CrystalDamageCalculator> CRYSTAL_CALCULATOR = ThreadLocal.withInitial(CrystalDamageCalculator::new);

    public static void beginCrystalCalculation() {
        CRYSTAL_CALCULATOR.get().beginCalculation();
    }

    public static CrystalDamageCalculator.Profile getCrystalProfile(Entity entity, Box box) {
        Vec3d predictedPosition = box == null ? null : box.getCenter().add(0, -0.9, 0);
        return CrystalDamageCalculator.profile(mc.world, entity, box, predictedPosition, false);
    }

    public static float getCrystalCeiling(CrystalDamageCalculator.Profile profile, Vec3d explosion) {
        return (float) CrystalDamageCalculator.ceiling(profile, explosion);
    }

    public static float getCrystalDamage(CrystalDamageCalculator.Profile profile, Vec3d explosion, BlockPos exception, boolean ignoreTerrain) {
        return (float) CRYSTAL_CALCULATOR.get().damage(mc.world, explosion, profile, ignoreTerrain, exception);
    }

    public static float getCrystalDamage(Entity entity, Box box, EndCrystalEntity crystal, boolean ignoreTerrain) {
        return getCrystalDamage(entity, box, Vec3d.ofCenter(crystal.getBlockPos(), 0), null, ignoreTerrain);
    }

    public static float getCrystalDamage(Entity entity, Box box, BlockPos position, BlockPos exception, boolean ignoreTerrain) {
        return getCrystalDamage(entity, box, Vec3d.ofCenter(position, 1), exception, ignoreTerrain);
    }

    private static float getCrystalDamage(Entity entity, Box box, Vec3d explosion, BlockPos exception, boolean ignoreTerrain) {
        Vec3d predictedPosition = box == null ? null : box.getCenter().add(0, -0.9, 0);
        CrystalDamageCalculator calculator = CRYSTAL_CALCULATOR.get();
        return (float) calculator.damage(mc.world, explosion, entity, predictedPosition, ignoreTerrain, false, exception);
    }

    public static int getProtectionAmount(Iterable<ItemStack> armor) {
        int x = 0;
        for (ItemStack stack : armor) {
            x += getProtectionAmount(stack);
        }

        return x;
    }

    public static int getProtectionAmount(ItemStack armor) {
        int x = 0;
        ItemEnchantmentsComponent enchantments = EnchantmentHelper.getEnchantments(armor);
        for (RegistryEntry<Enchantment> enchantment : enchantments.getEnchantments()) {
            String id = enchantment.getIdAsString().replace("minecraft:", "");
            if (PROTECTION_MAP.containsKey(id)) {
                x += enchantments.getLevel(enchantment) * PROTECTION_MAP.get(id);
                break;
            }
        }

        return x;
    }
}