package mixpacks;

import java.util.List;
import java.util.regex.Pattern;

/** Пути указаны относительно assets/minecraft/ */
public record Category(String id, String title, Pattern pattern, List<String> icons) {
    public static final List<Category> ALL = List.of(
            item("totem", "Тотемы", "totem_of_undying", "totem_of_undying"),
            armor("netherite", "Броня: незерит"),
            armor("diamond", "Броня: алмаз"),
            item("elytra", "Элитры", "elytra", "elytra",
                    "textures/entity/equipment/wings/elytra\\.png.*"),
            item("swords", "Мечи", "[a-z]+_sword", "netherite_sword"),
            item("mace", "Булава", "mace", "mace"),
            item("tools", "Инструменты", "[a-z]+_(pickaxe|axe|shovel|hoe)", "netherite_pickaxe"),
            item("bows", "Луки", "bow|crossbow", "bow"),
            item("trident", "Трезубец", "trident", "trident", "textures/entity/trident\\.png.*"),
            item("charka", "Чарки", "enchanted_golden_apple", "enchanted_golden_apple"),
            item("gapple", "Гэплы", "golden_apple", "golden_apple"),
            item("carrot", "Морковь", "golden_carrot", "golden_carrot"),
            item("chorus", "Хорус", "chorus_fruit", "chorus_fruit"),
            item("pearl", "Перлы", "ender_pearl", "ender_pearl"),
            item("exp", "Опыт", "experience_bottle", "experience_bottle"),
            of("glint", "Блеск чар", "textures/misc/enchanted_glint.*",
                    "textures/misc/enchanted_glint_item.png"),
            of("fire", "Огонь",
                    "textures/block/(soul_)?fire_.*|models/block/(soul_)?fire_.*|blockstates/(soul_)?fire\\.json",
                    "textures/block/fire_0.png"),
            of("inventory", "Инвентарь",
                    "textures/gui/container/.*|textures/gui/sprites/container/.*",
                    "textures/gui/container/inventory.png"),
            of("hud", "Сердца и HUD", "textures/gui/sprites/hud/.*",
                    "textures/gui/sprites/hud/heart/full.png"),
            of("fonts", "Шрифты", "font/.*|textures/font/.*", "textures/font/ascii.png"),
            of("particles", "Частицы", "particles/.*|textures/particle/.*",
                    "textures/particle/critical_hit.png"),
            of("grass", "Трава",
                    "textures/colormap/.*|textures/block/(grass_block|short_grass|tall_grass)[^/]*",
                    "textures/block/grass_block_side.png", "textures/colormap/grass.png"),
            of("sky", "Небо", "textures/environment/.*",
                    "textures/environment/sun.png", "textures/environment/clouds.png"));

    public boolean matches(String key) {
        return key.startsWith("minecraft/")
                && pattern.matcher(key.substring("minecraft/".length())).matches();
    }

    private static Category of(String id, String title, String regex, String... icons) {
        return new Category(id, title, Pattern.compile(regex), List.of(icons));
    }

    private static String itemRegex(String names) {
        return "(items|models/item|textures/item)/(" + names + ")(_[^/]*)?\\.(json|png|png\\.mcmeta)";
    }

    private static Category item(String id, String title, String names, String icon, String... extra) {
        StringBuilder regex = new StringBuilder(itemRegex(names));
        for (String e : extra) regex.append('|').append(e);
        return of(id, title, regex.toString(), "textures/item/" + icon + ".png");
    }

    private static Category armor(String material, String title) {
        return of("armor_" + material, title,
                itemRegex(material + "_(helmet|chestplate|leggings|boots)")
                        + "|equipment/" + material + "\\.json"
                        + "|textures/entity/equipment/humanoid(_leggings)?/" + material
                        + "(_[^/]*)?\\.png.*",
                "textures/item/" + material + "_chestplate.png",
                "textures/entity/equipment/humanoid/" + material + ".png");
    }
}
