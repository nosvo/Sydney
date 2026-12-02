package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PacketReceiveEvent;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.graphics.Renderer3D;
import me.aidan.sydney.utils.graphics.ScalingUtils;
import me.aidan.sydney.utils.minecraft.EntityUtils;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.awt.*;
import java.util.ArrayList;

@RegisterModule(name = "TextESP", description = "Renders text ESP on the world.", category = Module.Category.VISUALS)
public class TextESPModule extends Module {
    public BooleanSetting items = new BooleanSetting("Items", "Renders text ESP on item entities.", true);
    public BooleanSetting pearls = new BooleanSetting("Pearls", "Renders text ESP on pearl entities.", true);
    public BooleanSetting chorus = new BooleanSetting("Chorus", "Renders text ESP on chorus sounds.", true);

    public BooleanSetting dynamic = new BooleanSetting("Dynamic", "Scales the text with distance so it stays readable from afar.", true);
    public NumberSetting scale = new NumberSetting("Scale", "The size of the text.", 1.0f, 0.25f, 2.0f);
    public ColorSetting color = new ColorSetting("Color", "The color that will be used for the text ESP rendering.", new ColorSetting.Color(Color.WHITE, false, false));

    private final ArrayList<Chorus> chorusList = new ArrayList<>();

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if(getNull()) return;

        synchronized (chorusList) {
            if (event.getPacket() instanceof PlaySoundS2CPacket packet) {
                SoundEvent sound = packet.getSound().value();

                if (sound == SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT || sound == SoundEvents.ENTITY_ENDERMAN_TELEPORT) {
                    chorusList.add(new Chorus(mc.getSoundManager().get(sound.id()).getSubtitle().getString(), new Vec3d(packet.getX(), packet.getY(), packet.getZ())));
                }
            }
        }
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        if(getNull()) return;

        for(Entity e : mc.world.getEntities()) {
            if(!Renderer3D.isFrustumVisible(e.getBoundingBox())) continue;

            if(e instanceof ItemEntity item && items.getValue()) {
                Vec3d pos = EntityUtils.getRenderPos(item, event.getTickDelta());
                String s = item.getName().getString() + (item.getStack().getCount() > 1 ? " x" + item.getStack().getCount() : "");
                renderText(event.getMatrices(), s, pos);
            } else if(e instanceof EnderPearlEntity pearl && pearl.getOwner() != null && pearls.getValue()) {
                Vec3d pos = EntityUtils.getRenderPos(pearl, event.getTickDelta());
                renderText(event.getMatrices(), pearl.getOwner().getName().getString(), pos);
            }
        }

        if(chorus.getValue()) {
            synchronized (chorusList) {
                chorusList.removeIf(c -> System.currentTimeMillis() - c.time >= 1500);

                for (Chorus c : chorusList) {
                    renderText(event.getMatrices(), c.subtitle, c.pos);
                }
            }
        }
    }

    private void renderText(MatrixStack matrices, String text, Vec3d pos) {
        Vec3d camera = mc.getEntityRenderDispatcher().camera.getPos();
        VertexConsumerProvider.Immediate vertexConsumers = mc.getBufferBuilders().getEntityVertexConsumers();
        float scaling = ScalingUtils.getScaling(pos, dynamic.getValue()) * scale.getValue().floatValue();
        int width = Sydney.FONT_MANAGER.getWidth(text);

        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.multiply(mc.getEntityRenderDispatcher().getRotation());
        matrices.scale(scaling, -scaling, scaling);

        Sydney.FONT_MANAGER.drawTextWithShadow(matrices, text, -width / 2, -Sydney.FONT_MANAGER.getHeight(), vertexConsumers, color.getColor());

        matrices.pop();
    }

    private class Chorus {
        private final String subtitle;
        private final Vec3d pos;
        private final long time;

        public Chorus(String subtitle, Vec3d pos) {
            this.subtitle = subtitle;
            this.pos = pos;
            this.time = System.currentTimeMillis();
        }
    }
}