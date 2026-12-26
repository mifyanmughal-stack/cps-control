package com.cpscontrol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
    public boolean left, right, fastPlace, showHud = true;
    public int leftMin = 9, leftMax = 13, rightMin = 9, rightMax = 13;
    public int placeDelay = 0;
    public boolean swordOnly = false, blocksOnly = true;
    public int hudCorner = 0;
    public boolean singleplayer = true, multiplayer = true;
    public List<String> allowedServers = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cpscontrol.json");

    static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) {
                    if (c.allowedServers == null) c.allowedServers = new ArrayList<>();
                    return c;
                }
            }
        } catch (Exception e) {
            System.err.println("[CPS] config load failed: " + e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (Exception e) {
            System.err.println("[CPS] config save failed: " + e);
        }
    }
}
