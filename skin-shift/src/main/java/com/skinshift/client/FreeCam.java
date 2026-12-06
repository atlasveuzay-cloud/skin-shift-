package com.skinshift.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;

/**
 * Free cam (sadece istemci): kamera oyuncudan ayrilir, oyuncu yerinde durur.
 * Yontem: sahte bir Marker varligi kamera yapilir, oyuncunun girdisi bos girdiyle degistirilir.
 */
public final class FreeCam {
    private static boolean active;
    private static Marker cam;
    private static ClientInput savedInput;
    private static float frozenYaw;
    private static float frozenPitch;
    private static float camYaw;
    private static float camPitch;
    private static double cx;
    private static double cy;
    private static double cz;

    private FreeCam() {}

    public static boolean isActive() {
        return active;
    }

    public static void toggle(Minecraft mc) {
        if (active) stop(mc);
        else start(mc);
    }

    private static void start(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;

        Vec3 eye = p.getEyePosition();
        cx = eye.x;
        cy = eye.y;
        cz = eye.z;
        camYaw = frozenYaw = p.getYRot();
        camPitch = frozenPitch = p.getXRot();

        cam = new Marker(EntityType.MARKER, mc.level);
        cam.setPos(cx, cy, cz);
        cam.setYRot(camYaw);
        cam.setXRot(camPitch);
        cam.xo = cx;
        cam.yo = cy;
        cam.zo = cz;
        cam.yRotO = camYaw;
        cam.xRotO = camPitch;

        savedInput = p.input;
        p.input = new ClientInput() {};
        mc.setCameraEntity(cam);
        active = true;
        p.sendSystemMessage(Component.literal("Free cam: AÇIK (W/A/S/D, Boşluk yukarı, Shift aşağı, Ctrl hızlı)"));
    }

    public static void stop(Minecraft mc) {
        if (!active) return;
        active = false;
        LocalPlayer p = mc.player;
        if (p != null) {
            if (savedInput != null) p.input = savedInput;
            mc.setCameraEntity(p);
            p.sendSystemMessage(Component.literal("Free cam: KAPALI"));
        }
        savedInput = null;
        cam = null;
    }

    public static void forceStop(Minecraft mc) {
        active = false;
        savedInput = null;
        cam = null;
        if (mc != null && mc.player != null) mc.setCameraEntity(mc.player);
    }

    /** Her tick'in basinda: fare donusunu kameraya aktar, oyuncuyu sabitle, kamerayi hareket ettir. */
    public static void startTick(Minecraft mc) {
        if (!active) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || cam == null) {
            forceStop(mc);
            return;
        }

        float dyaw = p.getYRot() - frozenYaw;
        float dpitch = p.getXRot() - frozenPitch;
        camYaw += dyaw;
        camPitch = Mth.clamp(camPitch + dpitch, -90.0F, 90.0F);
        p.setYRot(frozenYaw);
        p.setXRot(frozenPitch);

        Options o = mc.options;
        double fwd = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double strafe = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        double up = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        double speed = o.keySprint.isDown() ? 1.2 : 0.4;

        double yaw = Math.toRadians(camYaw);
        double pitch = Math.toRadians(camPitch);
        double dx = (-Math.sin(yaw) * Math.cos(pitch)) * fwd + Math.cos(yaw) * strafe;
        double dy = (-Math.sin(pitch)) * fwd + up;
        double dz = (Math.cos(yaw) * Math.cos(pitch)) * fwd + Math.sin(yaw) * strafe;

        cam.xo = cx;
        cam.yo = cy;
        cam.zo = cz;
        cam.xRotO = cam.getXRot();
        cam.yRotO = cam.getYRot();

        cx += dx * speed;
        cy += dy * speed;
        cz += dz * speed;
        cam.setPos(cx, cy, cz);
        cam.setYRot(camYaw);
        cam.setXRot(camPitch);
    }
}
