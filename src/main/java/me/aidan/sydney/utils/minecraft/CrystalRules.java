package me.aidan.sydney.utils.minecraft;

import net.minecraft.util.math.MathHelper;

public final class CrystalRules {
    private static final float ARMOR_PROTECTION_DIVIDER = 25.0f;
    private static final float BASE_ARMOR_TOUGHNESS = 4.0f;
    private static final float MAX_ARMOR = 20.0f;
    private static final float MIN_ARMOR_RATIO = 0.2f;
    private static final float TERRAIN_BLAST_RESISTANCE = 600.0f;
    private static final int MAX_ENCHANTMENT_PROTECTION = 20;
    private static final int BLAST_PROTECTION_PER_PIECE = 8;

    private CrystalRules() {}

    public static float damageAfterArmor(float damage, float armor, float toughness) {
        float armorToughness = 2.0f + toughness / BASE_ARMOR_TOUGHNESS;
        float effectiveArmor = MathHelper.clamp(armor - damage / armorToughness, armor * MIN_ARMOR_RATIO, MAX_ARMOR);
        return damage * (1.0f - effectiveArmor / ARMOR_PROTECTION_DIVIDER);
    }

    public static float damageAfterResistance(float damage, Integer amplifier) {
        if (amplifier == null) return damage;
        return Math.max(0.0f, damage * (1.0f - (amplifier + 1) * 0.2f));
    }

    /** Assumes every worn piece has Blast Protection IV (8 protection points each). */
    public static int bestProtection(int armorPieces) {
        return Math.min(Math.max(armorPieces, 0) * BLAST_PROTECTION_PER_PIECE, MAX_ENCHANTMENT_PROTECTION);
    }

    public static boolean ignorableTerrain(float blastResistance) {
        return blastResistance < TERRAIN_BLAST_RESISTANCE;
    }
}
