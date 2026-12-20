package dev.chatgamesolver;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("chatgamesolver.json");
    public static final Path WORDS_FILE = FabricLoader.getInstance().getConfigDir().resolve("chatgamesolver_words.txt");

    public boolean enabled = true;
    public int delayMs = 250;
    public int linesBefore = 5;
    public int linesAfter = 5;
    public int sessionTimeoutMs = 15000;
    /** Bir satırda bu kelimelerden biri geçerse "sohbet oyunu başladı" sayılır. */
    public List<String> triggers = new ArrayList<>(List.of(
            "sohbet oyunu", "soru", "ilk yazan", "ilk doğru", "hesapla", "işlem", "çöz", "karışık", "kelimeyi", "yaz:"));
    /** İsteğe bağlı: Claude API anahtarı. Boşsa yapay zeka kapalı. */
    public String anthropicApiKey = "";
    public String model = "claude-haiku-5-5";
    /** Yanlış yazılmış kelime -> doğrusu ("Bu kelimeyi doğru şekilde yaz: inşha" oyunları için) */
    public Map<String, String> corrections = new LinkedHashMap<>(Map.of(
            "inşha", "inşa",
            "herkez", "herkes",
            "yanlız", "yalnız",
            "şöför", "şoför",
            "orjinal", "orijinal",
            "tamam", "tamam"));
    /** Anahtar kelimeler (hepsi geçmeli) -> cevap */
    public Map<String, String> qa = new LinkedHashMap<>(Map.of(
            "türkiye başkent", "Ankara",
            "en büyük gezegen", "Jüpiter",
            "en büyük okyanus", "Pasifik",
            "su formül", "H2O",
            "haftada kaç gün", "7",
            "yılda kaç ay", "12"));

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) { e.printStackTrace(); }
        Config c = new Config();
        c.save();
        return c;
    }

    public void save() {
        try { Files.writeString(FILE, GSON.toJson(this)); } catch (Exception e) { e.printStackTrace(); }
    }
}
