package com.astrix;

import java.util.ArrayList;
import java.util.List;

/** Every switch in the menu, with its styles and sliders. */
public final class Features {
    public static final int VISUALS = 0, HUD = 1, UTILITIES = 2, HIDDEN = -1;

    /** panel >= 0 means a HUD panel, otherwise a feature stored under key. */
    public record Feature(int tab, int panel, String key, String name, String[] styles, String[] sliders, float[] defaults) {
        public boolean on() {
            String[] inside = children(key);
            if (inside != null) return java.util.Arrays.stream(inside).anyMatch(Config::flag);
            return panel >= 0 ? Config.on[panel] : Config.flag(key);
        }

        public void toggle() {
            if (panel >= 0) {
                Config.on[panel] = !Config.on[panel];
                Config.save();
            } else if (children(key) == null) Config.toggle(key);
        }
    }

    public static final List<Feature> ALL = new ArrayList<>();

    private static String[] s(String... values) {
        return values;
    }

    private static void add(int tab, String key, String name, String[] styles, String[] sliders, float... defaults) {
        ALL.add(new Feature(tab, -1, key, name, styles, sliders, defaults));
    }

    private static void panel(int tab, int id) {
        ALL.add(new Feature(tab, id, null, Config.NAMES[id], s(), s(), new float[0]));
    }

    public static int style(String key) {
        return (int) Config.num(key + ".style", 0);
    }

    /** Switches inside a group card, or null for an ordinary feature. */
    public static String[] children(String key) {
        if (key == null) return null;
        return switch (key) {
            case "grp.animations" -> s("animTab", "animChat", "animInventory", "animEsc", "animF5", "handAnim");
            case "grp.weather" -> s("weather", "snowGround", "footprints", "puddles");
            case "grp.world" -> s("sky", "time", "fog", "fogBlur");
            case "grp.removals" -> s("noShake", "noNausea", "noSpeed", "noDarkness", "noVignette", "noFire", "noFreeze",
                    "noScoreboard", "noBossBar");
            default -> null;
        };
    }

    public static Feature find(String key) {
        for (Feature f : ALL) if (key.equals(f.key)) return f;
        throw new IllegalArgumentException(key);
    }

    /** Second selector of a feature: its config key and names, or null. */
    public static String[] extra(String key) {
        if ("particles".equals(key)) return s("comet", "Кометы: все виды", "Кометы: летающие точки", "Кометы: пролетающие", "Кометы: вокруг тебя", "Кометы: падающие");
        if ("killEffect".equals(key)) return s("killWho", "Мои убийства", "Все смерти рядом");
        if ("trails".equals(key) && style("trails") == 6) {
            return s("swordSide", "Вокруг: справа, слева, сзади", "Только сзади", "Только справа", "Только слева");
        }
        return null;
    }

    /** Slider value 0..1. */
    public static float value(String key, int index) {
        for (Feature f : ALL) {
            if (key.equals(f.key)) return Config.num(key + "." + index, f.defaults[index]);
        }
        return 0.5f;
    }

    static {
        int v = VISUALS;
        add(HIDDEN, "animTab", "Анимация Tab", s(), s());
        add(HIDDEN, "animChat", "Анимация чата", s(), s());
        add(HIDDEN, "animInventory", "Анимация инвентаря", s(), s());
        add(HIDDEN, "animEsc", "Анимация меню ESC", s(), s());
        add(HIDDEN, "animF5", "Анимация F5", s(), s());
        add(v, "grp.animations", "Animations", s(), s());
        add(v, "grp.weather", "Weather", s(), s());
        add(v, "grp.world", "World Customizer", s(), s());
        add(v, "grp.removals", "Removals", s(), s());
        add(v, "aspect", "Aspect Ratio", s(), s("Растяжение"), 0.65f);
        add(v, "blockOverlay", "Block Overlay", s("Заливка", "Рамка", "Пульс", "Паутина", "Космос", "Волны", "Скан"), s("Яркость", "Края"), 0.4f, 0.3f);
        add(v, "chinaHat", "China Hat", s("Конус", "Радуга", "Каркас"), s("Ширина", "Высота"), 0.5f, 0.35f);
        add(v, "crosshair", "Crosshair", s("Точка", "Крест", "Круг", "Т", "Стрелка"), s("Длина", "Зазор", "Толщина", "Разлёт"), 0.4f, 0.3f, 0.2f, 0.5f);
        add(v, "enchant", "Custom Enchant", s("Горизонтальные", "Вертикальные", "Волны"), s("Яркость", "Скорость"), 0.6f, 0.5f);
        add(v, "hand", "Custom Hand", s(), s("Влево / вправо", "Вниз / вверх", "Дальность", "Размер"), 0.5f, 0.5f, 0.5f, 0.5f);
        add(HIDDEN, "handAnim", "Hand Animations", s("Вращение", "Разрез", "Пульс", "Толчок"), s("Сила"), 0.5f);
        add(v, "motionBlur", "Motion Blur", s(), s("Сила"), 0.4f);
        add(v, "hitSound", "Hit Sounds", s("Опыт", "Колокол", "Аметист", "Стрела", "Ксилофон"), s("Тон"), 0.5f);
        add(v, "fullBright", "Full Bright", s(), s());
        add(v, "hitBubble", "Hit Bubble", s("Кольцо", "Вспышка", "Звёзды"), s("Размер"), 0.5f);
        add(v, "hitColor", "Hit Color", s(), s("Прозрачность"), 0.65f);
        add(v, "hitbox", "Hitbox Customizer", s("Рамка", "Углы", "Заливка"), s("Толщина"), 0.3f);
        add(v, "hitRange", "Hit Range", s("Неон", "Тонкое кольцо", "Пунктир", "Заполненный", "Неон + заливка"), s("Толщина", "Яркость"), 0.35f, 0.7f);
        add(v, "jumpCircle", "Jump Circle", s("Кольцо", "Двойное", "Волна", "Звёздный", "Неон", "Логотип", "Портал", "Руны", "Мандала", "Пульсар", "Шестигранник", "Атомы", "Спираль", "Лотос", "Иней"), s("Радиус", "Время"), 0.5f, 0.5f);
        add(v, "nimb", "Nimb", s("Кольцо", "Двойной", "Звёзды"), s("Радиус"), 0.4f);
        add(v, "targetEsp", "Target ESP", s("Кольцо", "Призраки", "Кристаллы", "Квадрат", "Спираль", "Атом", "Печать", "Корона", "Молнии", "Захват", "Звездопад", "Сфера", "Кометы по орбитам", "Лепестки", "Вихрь"), s("Размер", "Скорость"), 0.5f, 0.5f);
        add(v, "trails", "Trails", s("Лента", "Звёзды", "Кометы", "Точки", "Двойная", "Бабочки", "Мечи", "Свет", "Молнии", "Дым"), s("Ширина", "Длина", "Высота", "Размытие", "Количество", "Сияние"), 0.4f, 0.5f, 0.6f, 0.5f, 0.4f, 0.5f);
        add(v, "particles", "World Particles", s("Светлячки", "Звёзды", "Пузыри"), s("Количество", "Размер", "Звёзды", "Кометы", "Скорость"), 0.4f, 0.4f, 0.25f, 0.25f, 0.4f);
        add(v, "killEffect", "Kill Effects", s("Ангел", "Демон: чёрные перья", "Демон: перепонки", "Случайно", "Огненный мечник", "Водный мечник", "Удар молнии", "Гроб", "Стекло", "Призрак", "Сгорание", "Сингулярность"), s("Крылья", "Длительность"), 0.5f, 0.5f);
        add(HIDDEN, "weather", "Weather", s("Дождь", "Снег", "Звёздный дождь"), s("Количество"), 0.5f);
        add(HIDDEN, "snowGround", "Снег на земле", s(), s("Толщина"), 0.5f);
        add(HIDDEN, "footprints", "Следы на снегу", s(), s("Время"), 0.5f);
        add(HIDDEN, "puddles", "Лужи", s(), s("Блеск", "Количество"), 0.6f, 0.5f);
        add(HIDDEN, "fogBlur", "Fog Blur", s(), s("Расстояние", "Сила"), 0.143f, 0.5f);
        add(HIDDEN, "time", "Время суток", s(), s("Время"), 0.25f);
        add(HIDDEN, "sky", "Небо", s("Космос", "Солнечная система", "Чёрная дыра", "Галактика", "Туманность", "Аврора", "Закат", "Шейдер: полосы", "Шейдер: вихрь", "Halloween", "Лава", "Galaxy"),
                s("Размер дыры", "Ширина полос", "Количество", "Изгиб", "Скорость"), 0.5f, 0.35f, 0.4f, 0.5f, 0.4f);
        add(HIDDEN, "fog", "Туман в цвет", s(), s("Расстояние"), 0.3f);
        add(HIDDEN, "noShake", "Убрать тряску", s(), s());
        add(HIDDEN, "noNausea", "Убрать тошноту", s(), s());
        add(HIDDEN, "noSpeed", "Убрать эффект скорости", s(), s());
        add(HIDDEN, "noDarkness", "Убрать пульсацию тьмы", s(), s());
        add(HIDDEN, "noVignette", "Убрать затемнение краёв", s(), s());
        add(HIDDEN, "noFire", "Убрать огонь на экране", s(), s());
        add(HIDDEN, "noFreeze", "Убрать обледенение", s(), s());
        add(HIDDEN, "noScoreboard", "Убрать скорборд", s(), s());
        add(HIDDEN, "noBossBar", "Убрать полосы боссов", s(), s());

        for (int id : new int[]{Config.BRAND, Config.ARMOR, Config.TARGET, Config.COOLDOWNS, Config.EFFECTS, Config.TNT,
                Config.SATURATION, Config.INVENTORY, Config.TOTEMS, Config.KEYSTROKES, Config.KEYS, Config.FALL,
                Config.HITS, Config.PROGRESS, Config.COMBO, Config.COORDS, Config.SPOTIFY, Config.HOTBAR}) panel(HUD, id);
        add(HUD, "lowHp", "Low HP", s("Края", "Пульс"), s("Порог", "Яркость"), 0.4f, 0.5f);

        add(UTILITIES, "glow", "Сияние интерфейса", s(), s("Сила"), 0.5f);
        add(UTILITIES, "optimize", "Оптимизация", s(), s());
        add(UTILITIES, "zoom", "Zoom", s(), s("Приближение"), 0.6f);
        add(UTILITIES, "autoSprint", "Auto Sprint", s(), s());
    }
}
