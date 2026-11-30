package me.aidan.sydney.modules.impl.miscellaneous;

import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PacketReceiveEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.StringSetting;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;

@RegisterModule(name = "AutoRespawn", description = "Makes it so that you respawn immediately after dying.", category = Module.Category.MISCELLANEOUS)
public class AutoRespawnModule extends Module {
    public BooleanSetting say = new BooleanSetting("Say", "Sends a message after respawning.", false);
    public StringSetting message = new StringSetting("Message", "The message to send after respawning.", new BooleanSetting.Visibility(say, true), "/kit");

    private int sayTicks = -1;

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacket() instanceof PlayerRespawnS2CPacket) {
            sayTicks = say.getValue() ? 2 : -1;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (sayTicks < 0) return;
        if (--sayTicks > 0) return;

        sayTicks = -1;
        if (getNull() || mc.getNetworkHandler() == null) return;

        String text = message.getValue();
        if (text.startsWith("/")) mc.getNetworkHandler().sendChatCommand(text.substring(1));
        else mc.getNetworkHandler().sendChatMessage(text);
    }
}
