package com.skinshift;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Abilities;

/**
 * Sunucu tarafi: donusumu uygular.
 * - Oyuncuyu gorunmez yapar, yerine ayni yerde duran (AI'siz) gercek bir canli koyar.
 * - Canin, hizin, saldiri gucunun, zirhin ve boyutun canliya gore ayarlanir.
 */
public final class ShiftManager {
    public static final String TAG = "skinshift_disguise";
    private static final Identifier MODIFIER_ID = SkinShift.id("shift");

    // Ayar noktalari: istersen buradan oynayabilirsin.
    private static final double PLAYER_SPEED = 0.1;   // oyuncunun normal hizi
    private static final double SPEED_REF = 0.25;     // bu hizdaki canli = normal oyuncu hizi
    private static final double PLAYER_HEIGHT = 1.8;

    private static final Map<UUID, ShiftState> STATES = new HashMap<>();
    private static final Set<UUID> ACTIVE_DISGUISES = new HashSet<>();

    private static final class ShiftState {
        EntityType<?> type;
        LivingEntity mob;
        float prevHealth;
        boolean flight;
        final List<Holder<Attribute>> modded = new ArrayList<>();
        final List<Holder<MobEffect>> effects = new ArrayList<>();
    }

    private ShiftManager() {}

    // ---------------------------------------------------------------- istemciden gelen secim

    public static void handleSelect(ServerPlayer player, String id) {
        if (id == null || id.isBlank()) {
            revert(player, true);
            return;
        }
        Identifier key = Identifier.tryParse(id);
        if (key == null) return;
        Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(key);
        if (opt.isEmpty() || !MobCatalog.isAllowed(opt.get())) {
            player.sendSystemMessage(Component.literal("Bu canlıya dönüşülemez."));
            return;
        }
        shift(player, opt.get());
    }

    // ---------------------------------------------------------------- donusum

    private static void shift(ServerPlayer p, EntityType<?> type) {
        revert(p, false);
        if (!p.isAlive() || p.isSpectator()) return;

        ShiftState st = new ShiftState();
        st.type = type;
        st.prevHealth = p.getHealth();
        st.mob = spawnDisguise(p, type);
        if (st.mob == null) {
            p.sendSystemMessage(Component.literal("Bu canlı oluşturulamadı."));
            return;
        }

        @SuppressWarnings("unchecked")
        AttributeSupplier sup = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);

        double hp = sup.hasAttribute(Attributes.MAX_HEALTH) ? sup.getBaseValue(Attributes.MAX_HEALTH) : 20.0;
        double mobSpeed = sup.hasAttribute(Attributes.MOVEMENT_SPEED)
                ? sup.getBaseValue(Attributes.MOVEMENT_SPEED) : SPEED_REF;
        double speedMul = Mth.clamp(mobSpeed / SPEED_REF, 0.4, 2.2);
        double atk = sup.hasAttribute(Attributes.ATTACK_DAMAGE) ? sup.getBaseValue(Attributes.ATTACK_DAMAGE) : 0.0;
        double scale = Mth.clamp(type.getHeight() / PLAYER_HEIGHT, 0.3, 4.0);

        setAttr(p, Attributes.MAX_HEALTH, hp, st);
        setAttr(p, Attributes.MOVEMENT_SPEED, PLAYER_SPEED * speedMul, st);
        setAttr(p, Attributes.ATTACK_DAMAGE, atk, st);
        setAttr(p, Attributes.SCALE, scale, st);
        if (sup.hasAttribute(Attributes.ARMOR)) {
            setAttr(p, Attributes.ARMOR, sup.getBaseValue(Attributes.ARMOR), st);
        }
        if (sup.hasAttribute(Attributes.KNOCKBACK_RESISTANCE)) {
            setAttr(p, Attributes.KNOCKBACK_RESISTANCE, sup.getBaseValue(Attributes.KNOCKBACK_RESISTANCE), st);
        }

        addEffect(p, MobEffects.INVISIBILITY, st);
        if (type.fireImmune()) addEffect(p, MobEffects.FIRE_RESISTANCE, st);
        if (MobCatalog.isWater(type)) {
            addEffect(p, MobEffects.WATER_BREATHING, st);
            addEffect(p, MobEffects.DOLPHINS_GRACE, st);
        }
        if (MobCatalog.canFly(type)) {
            addEffect(p, MobEffects.SLOW_FALLING, st);
            if (!p.isCreative()) {
                Abilities ab = p.getAbilities();
                if (!ab.mayfly) {
                    ab.mayfly = true;
                    p.onUpdateAbilities();
                    st.flight = true;
                }
            }
        }

        p.setHealth((float) hp);
        STATES.put(p.getUUID(), st);
        sendDisguise(p, st.mob.getId());

        p.sendSystemMessage(Component.literal("Skin Shift » ")
                .append(type.getDescription())
                .append(Component.literal(String.format(" | Can: %.0f | Hız: x%.2f | Boyut: x%.2f",
                        hp, speedMul, scale))));
    }

    private static void setAttr(ServerPlayer p, Holder<Attribute> attr, double target, ShiftState st) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        double base = inst.getBaseValue();
        inst.addOrUpdateTransientModifier(
                new AttributeModifier(MODIFIER_ID, target - base, AttributeModifier.Operation.ADD_VALUE));
        st.modded.add(attr);
    }

    private static void addEffect(ServerPlayer p, Holder<MobEffect> eff, ShiftState st) {
        if (p.hasEffect(eff)) return;
        p.addEffect(new MobEffectInstance(eff, -1, 0, false, false, false));
        st.effects.add(eff);
    }

    // ---------------------------------------------------------------- geri donus

    public static void revert(ServerPlayer p, boolean notify) {
        ShiftState st = STATES.remove(p.getUUID());
        if (st != null) cleanup(p, st, notify);
    }

    private static void cleanup(ServerPlayer p, ShiftState st, boolean notify) {
        if (st.mob != null) {
            ACTIVE_DISGUISES.remove(st.mob.getUUID());
            st.mob.discard();
        }
        for (Holder<Attribute> a : st.modded) {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null) inst.removeModifier(MODIFIER_ID);
        }
        for (Holder<MobEffect> e : st.effects) {
            p.removeEffect(e);
        }
        if (st.flight && !p.isCreative() && !p.isSpectator()) {
            Abilities ab = p.getAbilities();
            ab.mayfly = false;
            ab.flying = false;
            p.onUpdateAbilities();
        }
        if (p.isAlive()) {
            p.setHealth(Math.min(st.prevHealth, p.getMaxHealth()));
        }
        if (notify) {
            sendDisguise(p, -1);
            p.sendSystemMessage(Component.literal("Skin Shift » Normale döndün."));
        }
    }

    // ---------------------------------------------------------------- kilik varligi

    private static LivingEntity spawnDisguise(ServerPlayer p, EntityType<?> type) {
        if (!(p.level() instanceof ServerLevel level)) return null;
        Entity e = type.create(level, EntitySpawnReason.COMMAND);
        if (!(e instanceof LivingEntity mob)) {
            if (e != null) e.discard();
            return null;
        }
        if (mob instanceof Mob m) {
            m.setNoAi(true);
            m.setPersistenceRequired();
        }
        mob.setNoGravity(true);
        mob.setInvulnerable(true);
        mob.setSilent(true);
        mob.noPhysics = true;
        mob.addTag(TAG);
        mob.setPos(p.getX(), p.getY(), p.getZ());
        mob.setYRot(p.getYRot());
        mob.setXRot(p.getXRot());
        mob.setYHeadRot(p.getYHeadRot());
        mob.setYBodyRot(p.yBodyRot);
        ACTIVE_DISGUISES.add(mob.getUUID());
        level.addFreshEntity(mob);
        return mob;
    }

    private static void sendDisguise(ServerPlayer p, int entityId) {
        ServerPlayNetworking.send(p, new DisguisePayload(entityId));
    }

    // ---------------------------------------------------------------- her tick

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, ShiftState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ShiftState> entry = it.next();
            ShiftState st = entry.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            if (p == null || !p.isAlive()) {
                if (p != null) cleanup(p, st, false);
                else if (st.mob != null) {
                    ACTIVE_DISGUISES.remove(st.mob.getUUID());
                    st.mob.discard();
                }
                it.remove();
                continue;
            }
            sync(p, st);
        }
    }

    private static void sync(ServerPlayer p, ShiftState st) {
        LivingEntity m = st.mob;
        if (m == null || m.isRemoved() || m.level() != p.level()) {
            if (m != null) {
                ACTIVE_DISGUISES.remove(m.getUUID());
                m.discard();
            }
            st.mob = spawnDisguise(p, st.type);
            if (st.mob == null) return;
            sendDisguise(p, st.mob.getId());
            m = st.mob;
        }
        m.setPos(p.getX(), p.getY(), p.getZ());
        m.setYRot(p.getYRot());
        m.setXRot(p.getXRot());
        m.setYHeadRot(p.getYHeadRot());
        m.setYBodyRot(p.yBodyRot);
        m.clearFire();
    }

    // ---------------------------------------------------------------- yardimcilar

    public static boolean isDisguise(Entity e) {
        return e.getTags().contains(TAG);
    }

    /** Kilik varligina vurulursa asil oyuncuya yonlendirmek icin sahibini bulur. */
    public static ServerPlayer ownerOf(Entity disguise) {
        MinecraftServer server = disguise.level().getServer();
        if (server == null) return null;
        for (Map.Entry<UUID, ShiftState> e : STATES.entrySet()) {
            if (e.getValue().mob == disguise) {
                return server.getPlayerList().getPlayer(e.getKey());
            }
        }
        return null;
    }

    /** Sunucu acilirken diskten yuklenen artik kilik varliklari (cokme vs.) temizlenir. */
    public static boolean isOrphan(Entity e) {
        return isDisguise(e) && !ACTIVE_DISGUISES.contains(e.getUUID());
    }

    public static void clearAll() {
        for (ShiftState st : STATES.values()) {
            if (st.mob != null) st.mob.discard();
        }
        STATES.clear();
        ACTIVE_DISGUISES.clear();
    }
}
