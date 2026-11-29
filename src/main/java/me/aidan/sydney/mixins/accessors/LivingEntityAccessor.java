package me.aidan.sydney.mixins.accessors;

import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("leaningPitch")
    void setLeaningPitch(float leaningPitch);

    @Accessor("lastLeaningPitch")
    void setLastLeaningPitch(float lastLeaningPitch);
}