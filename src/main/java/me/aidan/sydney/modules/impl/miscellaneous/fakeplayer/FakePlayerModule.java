package me.aidan.sydney.modules.impl.miscellaneous.fakeplayer;

import com.mojang.authlib.GameProfile;
import lombok.Getter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.AttackEntityEvent;
import me.aidan.sydney.events.impl.PacketReceiveEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.chat.ChatUtils;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.Hand;

import java.util.List;
import java.util.UUID;

@RegisterModule(name = "FakePlayer", description = "Spawns in a fake player entity that you can use to test modules on.", category = Module.Category.MISCELLANEOUS)
public class FakePlayerModule extends Module {
    public StringSetting name = new StringSetting("Name", "The name that will be assigned to the fake player.", "Dummy");
    public NumberSetting health = new NumberSetting("Health", "The amount of health that will be assigned to the fake player.", 20.0f, 1.0f, 20.0f);
    public NumberSetting absorption = new NumberSetting("Absorption", "The amount of absorption that will be assigned to the fake player.", 16, 0, 16);

    @Getter private GhostPlayer player = null;

    private final MovementRecorder recorder = new MovementRecorder();
    private final FakePlayerDamage damage = new FakePlayerDamage();

    @Override
    public List<String> getSubCommands() {
        return List.of("record", "play");
    }

    @Override
    public boolean onCommand(String[] args) {
        if (args.length == 0) return false;

        switch (args[0].toLowerCase()) {
            case "record" -> {
                toggleRecording();
                return true;
            }
            case "play" -> {
                togglePlayback();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void toggleRecording() {
        if (getNull()) {
            Sydney.CHAT_MANAGER.warn("You must be in a world to record the fake player's movement.");
            return;
        }

        if (recorder.isRecording()) {
            int ticks = recorder.stopRecording();
            Sydney.CHAT_MANAGER.tagged("Saved " + ChatUtils.getPrimary() + ticks + ChatUtils.getSecondary() + " ticks of movement. Use " + ChatUtils.getPrimary() + commandName("play") + ChatUtils.getSecondary() + " to loop it.", getName());
            return;
        }

        if (!isToggled()) setToggled(true);
        if (player == null) return;

        recorder.startRecording();
        Sydney.CHAT_MANAGER.tagged("Recording movement, run " + ChatUtils.getPrimary() + commandName("record") + ChatUtils.getSecondary() + " again to stop.", getName());
    }

    private void togglePlayback() {
        if (getNull()) {
            Sydney.CHAT_MANAGER.warn("You must be in a world to play back the fake player's movement.");
            return;
        }

        if (recorder.isPlaying()) {
            recorder.stopPlayback();
            Sydney.CHAT_MANAGER.tagged("Stopped playing back your movement.", getName());
            return;
        }

        if (!isToggled()) setToggled(true);
        if (player == null) return;

        if (recorder.isEmpty()) {
            Sydney.CHAT_MANAGER.warn("There is no recorded movement yet. Use " + ChatUtils.getPrimary() + commandName("record") + ChatUtils.getSecondary() + " first.");
            return;
        }

        recorder.startPlayback(player);
        Sydney.CHAT_MANAGER.tagged("Playing back " + ChatUtils.getPrimary() + recorder.size() + ChatUtils.getSecondary() + " ticks of movement in a loop, run " + ChatUtils.getPrimary() + commandName("play") + ChatUtils.getSecondary() + " again to stop.", getName());
    }

    private String commandName(String subCommand) {
        return Sydney.COMMAND_MANAGER.getPrefix() + getName().toLowerCase() + " " + subCommand;
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        recorder.record(mc.player);
        if (player == null) return;

        if (recorder.isPlaying()) recorder.tick(player);
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        damage.tick();
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        damage.handleAttack(event.getTarget());
    }

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!(event.getPacket() instanceof ExplosionS2CPacket explosion)) return;
        damage.addExplosion(explosion.center());
    }

    @Override
    public void onEnable() {
        if (mc.world == null || mc.player == null) {
            setToggled(false);
            return;
        }

        player = new GhostPlayer(mc.world, new GameProfile(UUID.randomUUID(), name.getValue()));
        player.copyPositionAndRotation(mc.player);
        player.setId(-673);
        player.copyFrom(mc.player);
        player.setHealth(health.getValue().floatValue());
        player.setAbsorptionAmount(absorption.getValue().floatValue());
        player.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));

        mc.world.addEntity(player);

        recorder.reset();
        damage.setPlayer(player);

        player.tick();
    }

    @Override
    public void onDisable() {
        recorder.reset();
        damage.reset();

        if (mc.world == null || player == null) return;

        mc.world.removeEntity(player.getId(), Entity.RemovalReason.DISCARDED);
        player = null;
    }

    @Override
    public String getMetaData() {
        return switch (recorder.getState()) {
            case RECORDING -> "REC";
            case PLAYING -> "PLAY";
            default -> "";
        };
    }
}
