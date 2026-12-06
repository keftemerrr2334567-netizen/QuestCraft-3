package com.questcraft;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Настраиваемые квесты, цены, шансы зачарований, автошахта и магазин: config/questcraft.json. */
public class Config {
    public int refreshMinutes = 20;
    public int offersShown = 4;
    public List<Offer> cherrikPool = new ArrayList<>();
    public List<Quest> quests = new ArrayList<>();

    // Зачарования: шанс в процентах по уровням (I, II, III)
    public int[] crusherChances = {25, 10, 5};
    public int[] lumberjackChances = {40, 65, 87};
    public int maxTreeBlocks = 128;
    public float destroyerMaxHardness = 5.0f;

    // Автошахта
    public int mineRefreshMinutes = 10;
    public int mineSize = 9;
    public int mineDepth = 3;
    public List<String> mineBlocks = defaultMineBlocks();

    // Магазин
    public List<ShopEntry> shop = defaultShop();

    public static class Offer {
        public String item;
        public int amount;
        public int price;
        public int limit;

        public Offer() {}

        public Offer(String item, int amount, int price, int limit) {
            this.item = item;
            this.amount = amount;
            this.price = price;
            this.limit = limit;
        }
    }

    public static class Quest {
        public String id;
        public String title;
        public String description;
        public String item;          // для квестов на сдачу предметов
        public int amount;
        public String killType;      // для квестов на убийство мобов, например minecraft:zombie
        public int killAmount;
        public int coins;
        public String bonusItem = null;
        public int bonusCount = 0;
        public boolean elytraShulker = false;
        public boolean oneTime = true;

        public Quest() {}

        public Quest(String id, String title, String description, String item, int amount, int coins) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.item = item;
            this.amount = amount;
            this.coins = coins;
        }

        public boolean isKill() {
            return killType != null;
        }
    }

    public static class ShopEntry {
        public String title;
        public String description = "";
        public String kind = "item";   // "item" — выдать предмет, "upgrade" — улучшить предмет в руке
        public String item;
        public int count = 1;
        public String enchant;         // crusher | destroyer | lumberjack
        public int level = 1;
        public int price;

        public ShopEntry() {}

        public ShopEntry(String title, String description, String kind, String item, int count, String enchant, int level, int price) {
            this.title = title;
            this.description = description;
            this.kind = kind;
            this.item = item;
            this.count = count;
            this.enchant = enchant;
            this.level = level;
            this.price = price;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Config instance = defaults();

    public static Config get() {
        return instance;
    }

    public static int chance(int[] arr, int level) {
        if (arr == null || arr.length == 0) return 0;
        int idx = Math.min(Math.max(level, 1), arr.length) - 1;
        return Math.max(0, Math.min(100, arr[idx]));
    }

    public static Item itemOf(String id) {
        if (id == null) return null;
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !Registries.ITEM.containsId(ident)) return null;
        return Registries.ITEM.get(ident);
    }

    private static boolean isOre(String id) {
        return id.endsWith("_ore") || id.contains("ancient_debris") || id.contains("raw_") || id.endsWith("_ore_block");
    }

    private static List<String> defaultMineBlocks() {
        return new ArrayList<>(List.of(
                "minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:mossy_cobblestone",
                "minecraft:cobblestone", "minecraft:oak_log", "minecraft:spruce_log",
                "minecraft:stone_bricks", "minecraft:bricks", "minecraft:andesite"));
    }

    private static List<ShopEntry> defaultShop() {
        List<ShopEntry> s = new ArrayList<>();
        s.add(new ShopEntry("Катана", "Быстрая атака, умеренный урон", "item", "questcraft:katana", 1, null, 1, 600));
        s.add(new ShopEntry("Катана «Крушитель I»", "Шанс мгновенного убийства 25%", "item", "questcraft:katana", 1, "crusher", 1, 1500));
        s.add(new ShopEntry("Катана «Крушитель II»", "Шанс мгновенного убийства 10%", "item", "questcraft:katana", 1, "crusher", 2, 2000));
        s.add(new ShopEntry("Катана «Крушитель III»", "Шанс мгновенного убийства 5%", "item", "questcraft:katana", 1, "crusher", 3, 2500));
        s.add(new ShopEntry("Кирка «Разрушитель»", "Копает область 3×3 (Shift — один блок)", "item", "minecraft:diamond_pickaxe", 1, "destroyer", 1, 3000));
        s.add(new ShopEntry("Топор «Дровосек I»", "Shift: срубить дерево, шанс 40%", "item", "minecraft:diamond_axe", 1, "lumberjack", 1, 1500));
        s.add(new ShopEntry("Топор «Дровосек II»", "Shift: срубить дерево, шанс 65%", "item", "minecraft:diamond_axe", 1, "lumberjack", 2, 2200));
        s.add(new ShopEntry("Топор «Дровосек III»", "Shift: срубить дерево, шанс 87%", "item", "minecraft:diamond_axe", 1, "lumberjack", 3, 3200));
        s.add(new ShopEntry("Улучшение: Крушитель I", "Применяется к мечу/катане в руке", "upgrade", null, 1, "crusher", 1, 1000));
        s.add(new ShopEntry("Улучшение: Разрушитель", "Применяется к кирке в руке", "upgrade", null, 1, "destroyer", 1, 1500));
        s.add(new ShopEntry("Улучшение: Дровосек III", "Применяется к топору в руке", "upgrade", null, 1, "lumberjack", 3, 2000));
        s.add(new ShopEntry("Элитры", "Редкий предмет", "item", "minecraft:elytra", 1, null, 1, 8000));
        s.add(new ShopEntry("Золотые яблоки ×8", "", "item", "minecraft:golden_apple", 8, null, 1, 300));
        s.add(new ShopEntry("Незеритовый слиток", "Редкий предмет", "item", "minecraft:netherite_ingot", 1, null, 1, 2500));
        s.add(new ShopEntry("Яйцо автошахты", "Создаёт зону добычи стройматериалов", "item", "questcraft:automine_egg", 1, null, 1, 500));
        return s;
    }

    private static Config defaults() {
        Config c = new Config();
        c.cherrikPool.add(new Offer("minecraft:copper_ingot", 16, 40, 3));
        c.cherrikPool.add(new Offer("minecraft:sand", 32, 25, 4));
        c.cherrikPool.add(new Offer("minecraft:oak_log", 16, 35, 4));
        c.cherrikPool.add(new Offer("minecraft:cobblestone", 64, 30, 5));
        c.cherrikPool.add(new Offer("minecraft:coal", 32, 45, 3));
        c.cherrikPool.add(new Offer("minecraft:iron_ingot", 8, 60, 2));
        c.cherrikPool.add(new Offer("minecraft:wheat", 32, 28, 4));
        c.cherrikPool.add(new Offer("minecraft:sandstone", 32, 38, 3));

        c.quests.add(new Quest("build_stone", "Каменщик", "Принеси 64 булыжника для фундамента.", "minecraft:cobblestone", 64, 100));
        c.quests.add(new Quest("build_wood", "Лесоруб", "Нужно 32 дубовых бревна на балки.", "minecraft:oak_log", 32, 120));
        c.quests.add(new Quest("build_sand", "Песчаный карьер", "Добудь 64 песчаника для стен.", "minecraft:sandstone", 64, 150));
        Quest bricks = new Quest("build_bricks", "Кирпичная кладка", "Сдай 32 каменных кирпича.", "minecraft:stone_bricks", 32, 200);
        bricks.bonusItem = "minecraft:bread";
        bricks.bonusCount = 16;
        c.quests.add(bricks);

        Quest zombies = killQuest("kill_zombie", "Охотник на зомби", "Убей 20 зомби.", "minecraft:zombie", 20, 250);
        c.quests.add(zombies);
        Quest skeletons = killQuest("kill_skeleton", "Костяной король", "Убей 15 скелетов.", "minecraft:skeleton", 15, 300);
        skeletons.bonusItem = "minecraft:arrow";
        skeletons.bonusCount = 32;
        c.quests.add(skeletons);
        c.quests.add(killQuest("kill_creeper", "Страх крипера", "Убей 10 криперов.", "minecraft:creeper", 10, 400));

        Quest iron = new Quest("rare_iron", "Кузнечный заказ", "Принеси 32 железных слитка.", "minecraft:iron_ingot", 32, 350);
        iron.bonusItem = "minecraft:golden_apple";
        iron.bonusCount = 4;
        c.quests.add(iron);
        Quest diamonds = new Quest("rare_diamonds", "Сокровище мастера", "Сдай 16 алмазов — получишь шалкер с элитрами!", "minecraft:diamond", 16, 800);
        diamonds.elytraShulker = true;
        c.quests.add(diamonds);
        return c;
    }

    private static Quest killQuest(String id, String title, String desc, String type, int amount, int coins) {
        Quest q = new Quest(id, title, desc, null, 0, coins);
        q.killType = type;
        q.killAmount = amount;
        return q;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("questcraft.json");
        Config loaded = null;
        if (Files.exists(path)) {
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(r, Config.class);
            } catch (Exception e) {
                QuestCraft.LOG.error("Ошибка чтения config/questcraft.json, используются значения по умолчанию", e);
            }
        }
        if (loaded == null) {
            loaded = defaults();
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(loaded, w);
            } catch (Exception e) {
                QuestCraft.LOG.error("Не удалось записать config/questcraft.json", e);
            }
        }
        if (loaded.cherrikPool == null) loaded.cherrikPool = new ArrayList<>();
        if (loaded.quests == null) loaded.quests = new ArrayList<>();
        if (loaded.shop == null) loaded.shop = defaultShop();
        if (loaded.mineBlocks == null) loaded.mineBlocks = defaultMineBlocks();

        loaded.cherrikPool.removeIf(o -> o == null || itemOf(o.item) == null || o.amount <= 0 || o.price <= 0 || o.limit <= 0);
        loaded.quests.removeIf(q -> {
            if (q == null || q.id == null || q.coins < 0) return true;
            if (q.isKill()) {
                Identifier id = Identifier.tryParse(q.killType);
                return id == null || !Registries.ENTITY_TYPE.containsId(id) || q.killAmount <= 0;
            }
            return itemOf(q.item) == null || q.amount <= 0;
        });
        loaded.shop.removeIf(e -> {
            if (e == null || e.title == null || e.price <= 0) return true;
            boolean enchOk = e.enchant == null || Enchants.byName(e.enchant) != null;
            if (!enchOk) return true;
            if ("upgrade".equals(e.kind)) return e.enchant == null;
            return itemOf(e.item) == null;
        });
        if (loaded.shop.size() > 18) loaded.shop = new ArrayList<>(loaded.shop.subList(0, 18));

        // Автошахта: только существующие блоки и никаких руд.
        loaded.mineBlocks.removeIf(b -> {
            Identifier id = Identifier.tryParse(b == null ? "" : b);
            return id == null || !Registries.BLOCK.containsId(id) || isOre(id.getPath());
        });
        if (loaded.mineBlocks.isEmpty()) loaded.mineBlocks = defaultMineBlocks();
        if (loaded.mineSize < 3) loaded.mineSize = 3;
        if (loaded.mineSize > 15) loaded.mineSize = 15;
        if (loaded.mineSize % 2 == 0) loaded.mineSize++;
        if (loaded.mineDepth < 1) loaded.mineDepth = 1;
        if (loaded.mineDepth > 6) loaded.mineDepth = 6;
        if (loaded.mineRefreshMinutes < 1) loaded.mineRefreshMinutes = 10;
        if (loaded.maxTreeBlocks < 1) loaded.maxTreeBlocks = 128;
        if (loaded.maxTreeBlocks > 512) loaded.maxTreeBlocks = 512;
        if (loaded.destroyerMaxHardness <= 0) loaded.destroyerMaxHardness = 5.0f;

        if (loaded.refreshMinutes < 1) loaded.refreshMinutes = 20;
        if (loaded.offersShown < 1) loaded.offersShown = 4;
        if (loaded.offersShown > 9) loaded.offersShown = 9;
        if (loaded.quests.size() > 18) loaded.quests = new ArrayList<>(loaded.quests.subList(0, 18));
        instance = loaded;
    }
}
