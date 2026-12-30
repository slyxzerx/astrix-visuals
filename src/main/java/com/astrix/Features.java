package com.astrix;

import java.util.ArrayList;
import java.util.List;

/** Every switch in the menu, with its styles and sliders. */
public final class Features {
    public static final int VISUALS = 0, HUD = 1, UTILITIES = 2, WORLD = 3, WEATHER = 4, REMOVALS = 5;

    /** panel >= 0 means a HUD panel, otherwise a feature stored under key. */
    public record Feature(int tab, int panel, String key, String name, String[] styles, String[] sliders, float[] defaults) {
        public boolean on() {
            return panel >= 0 ? Config.on[panel] : Config.flag(key);
        }

        public void toggle() {
            if (panel >= 0) {
                Config.on[panel] = !Config.on[panel];
                Config.save();
            } else Config.toggle(key);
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

    /** Second selector of a feature: its config key and names, or null. */
    public static String[] extra(String key) {
        if ("particles".equals(key)) return s("comet", "Кометы: все виды", "Кометы: летающие точки", "Кометы: пролетающие", "Кометы: вокруг тебя", "Кометы: падающие");
        if ("killEffect".equals(key)) return s("killWho", "Мои убийства", "Все смерти рядом");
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
        add(VISUALS, "animTab", "Анимация Tab", s(), s());
        add(VISUALS, "animChat", "Анимация чата", s(), s());
        add(VISUALS, "animInventory", "Анимация инвентаря", s(), s());
        add(VISUALS, "animEsc", "Анимация меню ESC", s(), s());
        add(VISUALS, "animF5", "Анимация F5", s(), s());
        add(v, "aspect", "Aspect Ratio", s(), s("Растяжение"), 0.65f);
        add(v, "blockOverlay", "Block Overlay", s("Заливка", "Рамка", "Пульс", "Паутина", "Космос", "Волны", "Скан"), s("Яркость", "Края"), 0.4f, 0.3f);
        add(v, "chinaHat", "China Hat", s("Конус", "Радуга", "Каркас"), s("Ширина", "Высота"), 0.5f, 0.35f);
        add(v, "crosshair", "Crosshair", s("Точка", "Крест", "Круг", "Т", "Стрелка"), s("Длина", "Зазор", "Толщина", "Разлёт"), 0.4f, 0.3f, 0.2f, 0.5f);
        add(v, "enchant", "Custom Enchant", s("Волны", "Искры", "Сетка", "Галактика", "Молнии", "Пламя", "Радуга", "Кристалл", "Соты", "Полоски", "Кольца", "Пузыри", "Кометы"), s("Яркость", "Скорость"), 0.6f, 0.5f);
        add(v, "hand", "Custom Hand", s(), s("Влево / вправо", "Вниз / вверх", "Дальность", "Размер"), 0.5f, 0.5f, 0.5f, 0.5f);
        add(VISUALS, "handAnim", "Hand Animations", s("Вращение", "Разрез", "Пульс", "Толчок"), s("Сила"), 0.5f);
        add(v, "motionBlur", "Motion Blur", s(), s("Сила"), 0.4f);
        add(v, "hitSound", "Hit Sounds", s("Опыт", "Колокол", "Аметист", "Стрела", "Ксилофон"), s("Тон"), 0.5f);
        add(v, "fullBright", "Full Bright", s(), s());
        add(v, "hitBubble", "Hit Bubble", s("Кольцо", "Вспышка", "Звёзды"), s("Размер"), 0.5f);
        add(v, "hitColor", "Hit Color", s(), s("Прозрачность"), 0.65f);
        add(v, "hitbox", "Hitbox Customizer", s("Рамка", "Углы", "Заливка"), s("Толщина"), 0.3f);
        add(v, "hitRange", "Hit Range", s(), s());
        add(v, "jumpCircle", "Jump Circle", s("Кольцо", "Двойное", "Волна", "Звёздный", "Неон", "Логотип", "Портал", "Руны", "Мандала", "Пульсар", "Шестигранник"), s("Радиус", "Время"), 0.5f, 0.5f);
        add(v, "nimb", "Nimb", s("Кольцо", "Двойной", "Звёзды"), s("Радиус"), 0.4f);
        add(v, "targetEsp", "Target ESP", s("Кольцо", "Призраки", "Кристаллы", "Квадрат", "Спираль", "Атом", "Печать", "Корона", "Молнии", "Захват", "Звездопад"), s("Размер", "Скорость"), 0.5f, 0.5f);
        add(v, "trails", "Trails", s("Лента", "Звёзды", "Кометы", "Точки", "Двойная", "Бабочки", "Мечи"), s("Ширина", "Длина", "Высота", "Размытие", "Количество", "Сияние"), 0.4f, 0.5f, 0.6f, 0.5f, 0.4f, 0.5f);
        add(WORLD, "particles", "World Particles", s("Светлячки", "Звёзды", "Пузыри"), s("Количество", "Размер", "Звёзды", "Кометы", "Скорость"), 0.4f, 0.4f, 0.25f, 0.25f, 0.4f);
        add(v, "killEffect", "Kill Effects", s("Ангел", "Демон: чёрные перья", "Демон: перепонки", "Случайно", "Грозовой мечник", "Водный мечник", "Тёмная печать", "Удар молнии", "Гроб", "Стекло"), s("Крылья", "Длительность"), 0.5f, 0.5f);
        add(WEATHER, "weather", "Weather", s("Дождь", "Снег", "Звёздный дождь"), s("Количество"), 0.5f);
        add(WEATHER, "snowGround", "Снег на земле", s(), s("Толщина"), 0.5f);
        add(WEATHER, "footprints", "Следы на снегу", s(), s("Время"), 0.5f);
        add(WEATHER, "puddles", "Лужи", s(), s("Блеск", "Количество"), 0.6f, 0.5f);
        add(WORLD, "fogBlur", "Fog Blur", s(), s("Расстояние", "Сила"), 0.143f, 0.5f);
        add(WORLD, "time", "Время суток", s(), s("Время"), 0.25f);
        add(WORLD, "sky", "Небо", s("Космос", "Солнечная система", "Чёрная дыра", "Галактика", "Туманность", "Сияние", "Закат"), s("Размер дыры"), 0.5f);
        add(WORLD, "fog", "Туман в цвет", s(), s("Расстояние"), 0.3f);
        add(REMOVALS, "noShake", "Убрать тряску", s(), s());
        add(REMOVALS, "noNausea", "Убрать тошноту", s(), s());
        add(REMOVALS, "noSpeed", "Убрать эффект скорости", s(), s());
        add(REMOVALS, "noDarkness", "Убрать пульсацию тьмы", s(), s());
        add(REMOVALS, "noVignette", "Убрать затемнение краёв", s(), s());
        add(REMOVALS, "noFire", "Убрать огонь на экране", s(), s());
        add(REMOVALS, "noFreeze", "Убрать обледенение", s(), s());
        add(REMOVALS, "noScoreboard", "Убрать скорборд", s(), s());
        add(REMOVALS, "noBossBar", "Убрать полосы боссов", s(), s());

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
