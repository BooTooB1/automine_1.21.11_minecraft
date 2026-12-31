package automine;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public String blocks = "";
    public int[] pos1, pos2;
    public boolean useRight = false; // false = зажимать ЛКМ, true = ПКМ
    public int turnSpeed = 8;        // 1..20, меньше = плавнее
    public boolean autoSell = false;
    public boolean clickInventory = true; // false = кликать по значкам в меню скупщика
    public String sellCommand = "buyer";
    public String sellItems = "";
    public int sellMinutes = 5;
    public boolean autoPay = false;
    public String payCommand = "pay {nick} {amount}";
    public String nick = "";
    public long amount = 0;
    public int payMinutes = 30;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("automine.json");

    public static Config load() {
        try {
            Config c = new GsonBuilder().create().fromJson(Files.readString(FILE), Config.class);
            return c != null ? c : new Config();
        } catch (Exception e) {
            return new Config();
        }
    }

    public void save() {
        try {
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** "stone, iron_ore" содержит "minecraft:stone" */
    public static boolean contains(String list, String id) {
        for (String s : list.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            if ((s.contains(":") ? s : "minecraft:" + s).equals(id)) return true;
        }
        return false;
    }
}
