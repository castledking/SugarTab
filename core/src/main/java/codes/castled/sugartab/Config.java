package codes.castled.sugartab;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** The settings. Each field is one line in config/sugartab.properties, and one setting of {@code /sugartab}. */
public final class Config {
    @Info("Turns everything on or off. When it is off, the chat is exactly as it always was")
    public boolean enabled = true;
    @Info("Shows commands and arguments while typing. When it is off, only Tab shows them")
    public boolean whileTyping = true;
    @Info("Also shows the names of players while typing a normal message")
    public boolean namesWhileTyping = false;
    @Info("Shows the rest of the selected suggestion behind the cursor")
    public boolean ghostText = true;
    @Info("Gives commands and arguments their own colors")
    public boolean highlight = true;
    @Info("Shows what is wrong with a command, and what it still needs. Only servers with SugarTab support tell")
    public boolean errors = true;
    @Info("Shows more about the selected suggestion, when there is something")
    public boolean tooltips = true;
    @Info("Asks the server in the way that Tab always did")
    public boolean askServer = true;
    @Info("Tells servers that this mod is here, so those that support it can send more")
    public boolean enhanced = true;
    @Info("How many lines the list has at most, 1 to 30")
    public int lines = 10;
    @Info("Milliseconds without typing before the server is asked, 0 to 2000")
    public int delay = 120;
    @Info("Colors are written like #AARRGGBB or #RRGGBB")
    public int backgroundColor = 0xD0000000;
    public int textColor = 0xFFAAAAAA;
    public int selectedColor = 0xFFFFFF00;
    public int ghostColor = 0xFF808080;
    public int literalColor = 0xFFAAAAAA;
    public int errorColor = 0xFFFF5555;
    @Info("The colors of arguments, one after the other")
    public int[] argumentColors = {0xFF55FFFF, 0xFFFFFF55, 0xFF55FF55, 0xFFFF55FF, 0xFFFFAA00};

    @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
    @interface Info {
        String value();
    }

    private Path file;

    /** Reads the file, or makes one. What it cannot read stays at its default. */
    public static Config load(Path file) {
        Config config = new Config();
        config.file = file;
        config.reload();
        return config;
    }

    public void reload() {
        if (this.file == null) {
            return;
        }
        Properties lines = new Properties();
        if (Files.exists(this.file)) {
            try (Reader in = new InputStreamReader(Files.newInputStream(this.file), StandardCharsets.UTF_8)) {
                lines.load(in);
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("[SugarTab] Cannot read " + this.file + ": " + e);
                return;
            }
        }
        for (String name : names()) {
            String value = lines.getProperty(name);
            if (value != null && !this.put(name, value.trim())) {
                System.err.println("[SugarTab] " + this.file + ": " + name + " cannot be " + value);
            }
        }
        this.save();
    }

    public static List<String> names() {
        List<String> names = new ArrayList<String>();
        for (Field field : Config.class.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers())) {
                names.add(field.getName());
            }
        }
        return names;
    }

    public static String info(String name) {
        try {
            Info info = Config.class.getField(name).getAnnotation(Info.class);
            return info == null ? "" : info.value();
        } catch (NoSuchFieldException e) {
            return "";
        }
    }

    public String get(String name) {
        try {
            Object value = Config.class.getField(name).get(this);
            if (value instanceof int[]) {
                StringBuilder colors = new StringBuilder();
                for (int color : (int[]) value) {
                    colors.append(colors.length() == 0 ? "" : ",").append(color(color));
                }
                return colors.toString();
            }
            return name.endsWith("Color") ? color((Integer) value) : value.toString();
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(name);
        }
    }

    /** Everything as it was in the beginning. */
    void reset() {
        Config other = new Config();
        for (String name : names()) {
            this.put(name, other.get(name));
        }
        this.save();
    }

    /** Changes a setting and saves it. False when the setting cannot be that. */
    public boolean set(String name, String value) {
        if (!names().contains(name) || !this.put(name, value)) {
            return false;
        }
        this.save();
        return true;
    }

    private boolean put(String name, String value) {
        try {
            Field field = Config.class.getField(name);
            if (field.getType() == boolean.class) {
                if (!value.equals("true") && !value.equals("false")) {
                    return false;
                }
                field.setBoolean(this, value.equals("true"));
            } else if (field.getType() == int[].class) {
                String[] parts = value.split(",");
                int[] colors = new int[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    colors[i] = color(parts[i].trim());
                }
                field.set(this, colors);
            } else if (name.endsWith("Color")) {
                field.setInt(this, color(value));
            } else {
                int number = Integer.parseInt(value), least = name.equals("lines") ? 1 : 0, most = name.equals("lines") ? 30 : 2000;
                if (number < least || number > most) {
                    return false;
                }
                field.setInt(this, number);
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(name);
        }
    }

    private static int color(String text) {
        if (!text.startsWith("#") || text.length() != 7 && text.length() != 9 || text.charAt(1) == '+' || text.charAt(1) == '-') {
            throw new NumberFormatException(text);
        }
        int color = (int) Long.parseLong(text.substring(1), 16);
        return text.length() == 7 ? color | 0xFF000000 : color;
    }

    private static String color(int color) {
        return String.format(Locale.ROOT, "#%08X", color);
    }

    private void save() {
        if (this.file == null) {
            return;
        }
        List<String> lines = new ArrayList<String>();
        lines.add("# SugarTab. Everything can also be changed in the game with /sugartab");
        for (String name : names()) {
            String info = info(name);
            if (!info.isEmpty()) {
                lines.add("");
                lines.add("# " + info);
            }
            lines.add(name + "=" + this.get(name));
        }
        try {
            if (Files.exists(this.file) && Files.readAllLines(this.file, StandardCharsets.UTF_8).equals(lines)) {
                return;
            }
            Files.createDirectories(this.file.toAbsolutePath().getParent());
            Files.write(this.file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[SugarTab] Cannot write " + this.file + ": " + e);
        }
    }
}
