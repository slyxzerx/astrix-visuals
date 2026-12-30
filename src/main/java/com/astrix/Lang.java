package com.astrix;

import java.util.HashMap;
import java.util.Map;

/** The interface is written in Russian; this turns it into English when chosen. */
public final class Lang {
    private static final Map<String, String> EN = new HashMap<>();
    private static final String[][] STARTS = {{"Конфиг: ", "Config: "}, {"Клавиша: ", "Key: "}, {"Добавлен: ", "Added: "},
            {"Включено: ", "Enabled: "}, {"Ник: ", "Name: "}};

    public static boolean english() {
        return "en".equals(Config.text("lang", "ru"));
    }

    public static void toggle() {
        Config.setText("lang", english() ? "ru" : "en");
        Config.save();
    }

    public static String t(String s) {
        if (!english()) return s;
        String found = EN.get(s);
        if (found != null) return found;
        if (s.startsWith("‹  ") && s.endsWith("  ›")) return "‹  " + t(s.substring(3, s.length() - 3)) + "  ›";
        for (String[] start : STARTS) if (s.startsWith(start[0])) return start[1] + t(s.substring(start[0].length()));
        if (s.endsWith(" мин")) return s.substring(0, s.length() - 4) + " min";
        int space = s.lastIndexOf(' ');
        if (space > 0 && s.substring(space + 1).matches("\\d+") && EN.containsKey(s.substring(0, space))) {
            return EN.get(s.substring(0, space)) + s.substring(space);
        }
        return s;
    }

    private static void put(String ru, String en) {
        EN.put(ru, en);
    }

    static {
        put("Анимация", "Animation");
        put("Анимация F5", "F5 animation");
        put("Анимация Tab", "Tab animation");
        put("Анимация инвентаря", "Inventory animation");
        put("Анимация меню ESC", "ESC menu animation");
        put("Анимация открытия", "Opening animation");
        put("Анимация чата", "Chat animation");
        put("Антиматерия", "Antimatter");
        put("Атом", "Atom");
        put("Бабочки", "Butterflies");
        put("Без анимации", "No animation");
        put("Блеск", "Shine");
        put("В буфере нет кода конфига", "No config code in the clipboard");
        put("В игре", "Playing");
        put("Введите имя и нажмите «Создать»", "Type a name and press Create");
        put("Вертикально", "Vertical");
        put("Вертикальные", "Vertical");
        put("Горизонтальные", "Horizontal");
        put("Включите музыку", "Play some music");
        put("Влево / вправо", "Left / right");
        put("Вниз / вверх", "Down / up");
        put("Водный мечник", "Water swordsman");
        put("Волна", "Wave");
        put("Волны", "Waves");
        put("Вращение", "Spin");
        put("Время", "Time");
        put("Время суток", "Time of day");
        put("Все смерти рядом", "All deaths nearby");
        put("Вспышка", "Flash");
        put("Выбрать аватарку", "Choose avatar");
        put("Высота", "Height");
        put("Галактика", "Galaxy");
        put("Глитч", "Glitch");
        put("Горизонтально", "Horizontal");
        put("Гроб", "Coffin");
        put("Самурай в плаще", "Cloaked samurai");
        put("Дальность", "Distance");
        put("Двойная", "Double");
        put("Двойное", "Double");
        put("Двойной", "Double");
        put("Демон: перепонки", "Demon: membrane");
        put("Демон: чёрные перья", "Demon: black feathers");
        put("Длина", "Length");
        put("Длительность", "Duration");
        put("Добавить", "Add");
        put("Дождь", "Rain");
        put("Друзья", "Friends");
        put("Загрузить", "Load");
        put("Зазор", "Gap");
        put("Закат", "Sunset");
        put("Заливка", "Fill");
        put("Захват", "Lock");
        put("Звездопад", "Starfall");
        put("Звёздный", "Starry");
        put("Звёздный дождь", "Star rain");
        put("Звёзды", "Stars");
        put("Зум", "Zoom");
        put("Импорт из буфера", "Import from clipboard");
        put("Имя конфига...", "Config name...");
        put("Искры", "Sparks");
        put("Каркас", "Wireframe");
        put("Кастом хотбар", "Custom hotbar");
        put("Квадрат", "Square");
        put("Код скопирован, отправьте другу", "Code copied, send it to a friend");
        put("Количество", "Amount");
        put("Колокол", "Bell");
        put("Кольца", "Rings");
        put("Кольцо", "Ring");
        put("Кометы", "Comets");
        put("Кометы: вокруг тебя", "Comets: around you");
        put("Кометы: все виды", "Comets: all kinds");
        put("Кометы: летающие точки", "Comets: drifting");
        put("Кометы: падающие", "Comets: falling");
        put("Кометы: пролетающие", "Comets: passing");
        put("Конус", "Cone");
        put("Координаты", "Coordinates");
        put("Корона", "Crown");
        put("Космос", "Space");
        put("Края", "Edges");
        put("Крест", "Cross");
        put("Кристаллы", "Crystals");
        put("Круг", "Circle");
        put("Крылья", "Wings");
        put("Ксилофон", "Xylophone");
        put("ЛКМ: вкл/выкл   ПКМ или значок: настройки", "LMB: on/off   RMB or icon: settings");
        put("Лента", "Ribbon");
        put("Логотип", "Logo");
        put("Лужи", "Puddles");
        put("Мандала", "Mandala");
        put("Мечи", "Swords");
        put("Мои убийства", "My kills");
        put("Молнии", "Lightning");
        put("Написать", "Message");
        put("Настройки", "Settings");
        put("Не получилось", "Failed");
        put("Небо", "Sky");
        put("Неон", "Neon");
        put("Ник друга...", "Friend's name...");
        put("Общее скругление", "Global rounding");
        put("Оптимизация", "Optimization");
        put("Опыт", "Experience");
        put("Паутина", "Web");
        put("Печать", "Sigil");
        put("Пламя", "Flame");
        put("Поделиться", "Share");
        put("Поиск", "Search");
        put("Поиск...", "Search...");
        put("Полоски", "Stripes");
        put("Порог", "Threshold");
        put("Портал", "Portal");
        put("Приближение", "Zoom level");
        put("Призраки", "Ghosts");
        put("Прозрачность", "Transparency");
        put("Профиль", "Profile");
        put("Пузыри", "Bubbles");
        put("Пульс", "Pulse");
        put("Пульсар", "Pulsar");
        put("Радиус", "Radius");
        put("Радуга", "Rainbow");
        put("Разлёт", "Spread");
        put("Размер", "Size");
        put("Размер дыры", "Hole size");
        put("Размытие", "Blur");
        put("Разрез", "Slice");
        put("Рамка", "Frame");
        put("Расстояние", "Distance");
        put("Растяжение", "Stretch");
        put("Руны", "Runes");
        put("Сборка из частей", "Assemble");
        put("Светлячки", "Fireflies");
        put("Сетка", "Grid");
        put("Сила", "Strength");
        put("Сияние", "Glow");
        put("Сияние интерфейса", "Text glow");
        put("Скан", "Scan");
        put("Скорость", "Speed");
        put("Скругление", "Rounding");
        put("Слева", "From left");
        put("Слева сверху", "Top left");
        put("Слева снизу", "Bottom left");
        put("Следы на снегу", "Snow footprints");
        put("Случайно", "Random");
        put("Снег", "Snow");
        put("Снег на земле", "Snow on ground");
        put("Снизу", "From bottom");
        put("Солнечная система", "Solar system");
        put("Соты", "Honeycomb");
        put("Создать", "Create");
        put("Спираль", "Spiral");
        put("Справа сверху", "Top right");
        put("Справа снизу", "Bottom right");
        put("Стекло", "Glass");
        put("Стрела", "Arrow");
        put("Стрелка", "Arrow");
        put("Т", "T");
        put("Тень: размытие", "Shadow blur");
        put("Тень: сила", "Shadow strength");
        put("Толчок", "Push");
        put("Толщина", "Thickness");
        put("Тон", "Pitch");
        put("Точка", "Dot");
        put("Точки", "Dots");
        put("Туман в цвет", "Colored fog");
        put("Туманность", "Nebula");
        put("Тёмная печать", "Dark seal");
        put("Убрать затемнение краёв", "No vignette");
        put("Убрать обледенение", "No freezing overlay");
        put("Убрать огонь на экране", "No screen fire");
        put("Убрать полосы боссов", "No boss bars");
        put("Убрать пульсацию тьмы", "No darkness pulse");
        put("Убрать скорборд", "No scoreboard");
        put("Убрать тошноту", "No nausea");
        put("Убрать тряску", "No shake");
        put("Убрать эффект скорости", "No speed FOV");
        put("Углы", "Corners");
        put("Угол кнопки сетки", "Grid button corner");
        put("Удар молнии", "Lightning strike");
        put("Удары", "Hits");
        put("Цвет", "Color");
        put("Цвет фона", "Background");
        put("Цвет меню", "Menu color");
        put("Фон меню", "Menu background");
        put("Можно ударить", "In reach");
        put("Чёрная дыра", "Black hole");
        put("Шестигранник", "Hexagon");
        put("Ширина", "Width");
        put("Яркость", "Brightness");
        put("нажмите клавишу (Del)", "press a key (Del)");
        put("нажмите клавишу...", "press a key...");
        put("не выбран", "none");
        put("Тонкое кольцо", "Thin ring");
        put("Пунктир", "Dashed");
        put("Заполненный", "Filled");
    }
}
