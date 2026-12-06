package com.skinshift.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skinshift.DisguisePayload;
import com.skinshift.SelectPayload;
import com.skinshift.SkinShift;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

public class SkinShiftClient implements ClientModInitializer {
    /** Y'ye bu kadar tick (8 tick = 0.4 sn) basili tutulursa menu acilir. */
    private static final int HOLD_TICKS = 8;

    private static KeyMapping shiftKey;
    private static KeyMapping freecamKey;
    private static int holdTicks = 0;
    private static volatile int disguiseId = -1;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(SkinShift.id("main"));

        shiftKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skinshift.shift", InputConstants.Type.KEYSYM, InputConstants.KEY_Y, category));
        freecamKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skinshift.freecam", InputConstants.Type.KEYSYM, InputConstants.KEY_H, category));

        ClientPlayNetworking.registerGlobalReceiver(DisguisePayload.TYPE,
                (payload, context) -> disguiseId = payload.entityId());

        ClientTickEvents.START_CLIENT_TICK.register(FreeCam::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(SkinShiftClient::endTick);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            disguiseId = -1;
            holdTicks = 0;
            FreeCam.forceStop(client);
        });
    }

    private static void endTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            holdTicks = 0;
            return;
        }

        while (freecamKey.consumeClick()) {
            FreeCam.toggle(mc);
        }

        handleShiftKey(mc);
        updateDisguiseVisibility(mc);
    }

    private static void handleShiftKey(Minecraft mc) {
        // Birikmis tiklari bosalt
        while (shiftKey.consumeClick()) {
            // bos
        }

        if (mc.gui.screen() != null) {
            holdTicks = 0;
            return;
        }

        if (shiftKey.isDown()) {
            holdTicks++;
            if (holdTicks == HOLD_TICKS) {
                mc.gui.setScreen(new MobSelectScreen());
            }
        } else {
            if (holdTicks > 0 && holdTicks < HOLD_TICKS) {
                // Kisa basis: normale don
                ClientPlayNetworking.send(new SelectPayload(""));
            }
            holdTicks = 0;
        }
    }

    /** Birinci sahis bakista kendi kilik varligimizi gizle (kameranin icinde kalmasin). */
    private static void updateDisguiseVisibility(Minecraft mc) {
        int id = disguiseId;
        if (id < 0 || mc.level == null) return;
        Entity e = mc.level.getEntity(id);
        if (e == null) return;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        e.setInvisible(firstPerson && !FreeCam.isActive());
    }
}
