package me.aidan.sydney.modules.impl.miscellaneous.fakeplayer;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.PlayerPopEvent;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public class FakePlayerDamage implements IMinecraft {
    private static final int HURT_DURATION = 10;
    private static final float TOTEM_HEALTH = 10.0f;
    private static final double EXPLOSION_RADIUS = 12.0;

    private final List<Vec3d> explosions = new ArrayList<>();
    private GhostPlayer player = null;

    public void setPlayer(GhostPlayer player) {
        this.player = player;
        explosions.clear();
    }

    public void reset() {
        player = null;
        explosions.clear();
    }

    public void tick() {
        if (player == null || mc.world == null) return;

        if (player.getOffHandStack().getItem() != Items.TOTEM_OF_UNDYING) {
            player.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        }

        if (explosions.isEmpty()) return;

        List<Vec3d> pendingExplosions = new ArrayList<>(explosions);
        explosions.clear();

        for (Vec3d center : pendingExplosions) {
            if (player.hurtTime > 0) continue;
            damage(explosionDamage(center));
        }
    }

    public boolean handleAttack(Entity target) {
        if (player == null || mc.world == null) return false;
        if (target != player) return false;
        if (player.hurtTime > 0) return true;

        mc.world.playSound(mc.player, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1.0f, 1.0f);
        if (mc.player.fallDistance > 0.0f) {
            mc.world.playSound(mc.player, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.0f);
        }

        damage(hitDamage());
        return true;
    }

    public void addExplosion(Vec3d center) {
        if (player == null) return;
        explosions.add(center);
    }

    private void damage(float amount) {
        if (amount <= 0.0f || player == null) return;

        player.hurtTime = HURT_DURATION;
        player.maxHurtTime = HURT_DURATION;

        float absorbed = Math.min(player.getAbsorptionAmount(), amount);
        player.setAbsorptionAmount(player.getAbsorptionAmount() - absorbed);
        player.setHealth(player.getHealth() - (amount - absorbed));

        if (player.getHealth() > 0.0f) return;

        popTotem();
    }

    private void popTotem() {
        ItemStack offHandStack = player.getOffHandStack();
        boolean usedTotem = offHandStack.isOf(Items.TOTEM_OF_UNDYING);

        if (usedTotem) offHandStack.decrement(1);

        player.clearStatusEffects();
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 900, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 100, 1));
        player.setHealth(TOTEM_HEALTH);

        if (!usedTotem) return;

        spawnTotemEffects();

        int pops = Sydney.WORLD_MANAGER.getPoppedTotems().getOrDefault(player.getUuid(), 0) + 1;
        Sydney.WORLD_MANAGER.getPoppedTotems().put(player.getUuid(), pops);
        Sydney.EVENT_HANDLER.post(new PlayerPopEvent(player, pops));
    }

    private void spawnTotemEffects() {
        if (mc.getNetworkHandler() != null) {
            new EntityStatusS2CPacket(player, EntityStatuses.USE_TOTEM_OF_UNDYING).apply(mc.getNetworkHandler());
            return;
        }

        for (int i = 0; i < 30; i++) {
            double offsetX = (mc.world.random.nextDouble() - 0.5) * player.getWidth();
            double offsetY = mc.world.random.nextDouble() * player.getHeight();
            double offsetZ = (mc.world.random.nextDouble() - 0.5) * player.getWidth();

            mc.world.addParticle(ParticleTypes.TOTEM_OF_UNDYING, player.getX() + offsetX, player.getY() + offsetY, player.getZ() + offsetZ, 0.0, 0.0, 0.0);
        }

        mc.world.playSound(mc.player, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    private float hitDamage() {
        float damage = 1.0f;
        ItemStack weapon = mc.player.getMainHandStack();

        if (weapon.isIn(ItemTags.SWORDS)) damage = 7.0f;
        else if (weapon.isIn(ItemTags.AXES)) damage = 9.0f;

        if (mc.player.fallDistance > 0.0f) damage += damage / 2.0f;
        if (mc.player.hasStatusEffect(StatusEffects.STRENGTH)) {
            damage += 3.0f * (mc.player.getStatusEffect(StatusEffects.STRENGTH).getAmplifier() + 1);
        }

        return afterArmor(damage);
    }

    private float explosionDamage(Vec3d center) {
        double distance = Math.sqrt(player.squaredDistanceTo(center));
        if (distance > EXPLOSION_RADIUS) return 0.0f;

        double exposure = 1.0 - distance / EXPLOSION_RADIUS;
        return afterArmor((float) ((exposure * exposure + exposure) / 2.0 * 7.0 * EXPLOSION_RADIUS + 1.0));
    }

    private float afterArmor(float damage) {
        float armor = (float) player.getAttributeValue(EntityAttributes.ARMOR);
        float toughness = (float) player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float reduction = MathHelper.clamp(armor * 0.04f - toughness / 25.0f, 0.0f, 0.8f);

        return Math.max(damage * (1.0f - reduction), 0.0f);
    }
}
