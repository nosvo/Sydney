package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.ClientConnectEvent;
import me.aidan.sydney.events.impl.PlayerDeathEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.utils.minecraft.InventoryUtils;
import net.minecraft.screen.slot.SlotActionType;

import me.aidan.sydney.events.impl.PacketReceiveEvent;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;


@RegisterModule(name = "Suicide", description = "Makes all of the combat modules target you so that you die.", category = Module.Category.COMBAT)
public class SuicideModule extends Module {
    public BooleanSetting offhandOverride = new BooleanSetting("OffhandOverride", "Changes the target offhand item in order to make it easier to die.", true);
    public BooleanSetting armorOverride = new BooleanSetting("ArmorOverride", "Unequips your armor in order to die faster.", true);
    public BooleanSetting deathDisable = new BooleanSetting("DeathDisable", "Disables the module once you have died.", true);
    public BooleanSetting loginDisable = new BooleanSetting("LoginDisable", "Disables the module when you logged in.", true);

    private static final int[] ARMOR_INVENTORY = {39, 38, 37, 36};
    private static final int[] ARMOR_SCREEN = {5, 6, 7, 8};

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!armorOverride.getValue()) return;
        if (InventoryUtils.inInventoryScreen()) return;

        for (int i = 0; i < ARMOR_INVENTORY.length; i++) {
            if (mc.player.getInventory().getStack(ARMOR_INVENTORY[i]).isEmpty()) continue;

            int syncId = mc.player.playerScreenHandler.syncId;

            if (InventoryUtils.findEmptySlot(InventoryUtils.HOTBAR_START, InventoryUtils.INVENTORY_END) != -1) {
                mc.interactionManager.clickSlot(syncId, ARMOR_SCREEN[i], 0, SlotActionType.QUICK_MOVE, mc.player);
            } else {
                mc.interactionManager.clickSlot(syncId, ARMOR_SCREEN[i], 1, SlotActionType.THROW, mc.player);
            }

            return;
        }
    }

    @SubscribeEvent
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!deathDisable.getValue()) return;
        if (event.getPlayer() != mc.player) return;

        setToggled(false);
    }

    @SubscribeEvent
    public void onPlayerLogin(ClientConnectEvent event) {
        if (loginDisable.getValue()) setToggled(false);
    }
    
    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!deathDisable.getValue()) return;

        if (event.getPacket() instanceof PlayerRespawnS2CPacket) {
            setToggled(false);
        }
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.world == null) setToggled(false);
    }
}