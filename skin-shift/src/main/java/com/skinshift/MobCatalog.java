package com.skinshift;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/**
 * Oyundaki tum canlilari (diger modlarinkiler dahil) otomatik tarar.
 * Varsayilan ozellikleri (DefaultAttributes) olan her canli secilebilir.
 */
public final class MobCatalog {
    private static final Set<String> BANNED = Set.of(
            "minecraft:player", "minecraft:armor_stand", "minecraft:mannequin");

    private static final Set<String> FLYERS = Set.of(
            "minecraft:bat", "minecraft:bee", "minecraft:parrot", "minecraft:allay",
            "minecraft:vex", "minecraft:ghast", "minecraft:happy_ghast", "minecraft:phantom",
            "minecraft:blaze", "minecraft:ender_dragon", "minecraft:wither");

    private MobCatalog() {}

    public static String idOf(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    public static boolean isAllowed(EntityType<?> type) {
        return !BANNED.contains(idOf(type)) && DefaultAttributes.hasSupplier(type);
    }

    public static boolean canFly(EntityType<?> type) {
        return FLYERS.contains(idOf(type));
    }

    public static boolean isWater(EntityType<?> type) {
        MobCategory c = type.getCategory();
        return c == MobCategory.WATER_CREATURE || c == MobCategory.WATER_AMBIENT
                || c == MobCategory.UNDERGROUND_WATER_CREATURE || c == MobCategory.AXOLOTLS;
    }

    public static List<EntityType<?>> sortedTypes() {
        List<EntityType<?>> list = new ArrayList<>();
        for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
            if (isAllowed(t)) list.add(t);
        }
        list.sort(Comparator.comparing((EntityType<?> t) -> t.getDescription().getString()));
        return list;
    }
}
