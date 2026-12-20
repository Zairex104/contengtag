package dev.chatgamesolver;

import com.google.gson.*;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class AiClient {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String SYSTEM =
            "Sen bir Minecraft sunucusundaki sohbet oyunu çözücüsüsün. Sana sohbet satırları verilecek. "
            + "İçinde bir sohbet oyunu sorusu (bilgi sorusu, işlem, karışık kelime vb.) varsa SADECE kısa cevabı yaz, "
            + "yanlış yazılmış bir kelimenin doğrusunu isteyen oyunlarda (örn. \"doğru şekilde yaz: inşha\") kelimenin DOĞRU yazılışını ver, "
            + "başka hiçbir şey ekleme. Soru yoksa ya da emin değilsen sadece NONE yaz.";

    public static CompletableFuture<Optional<String>> ask(Config cfg, String context) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("model", cfg.model);
                body.addProperty("max_tokens", 60);
                body.addProperty("system", SYSTEM);
                JsonArray msgs = new JsonArray();
                JsonObject m = new JsonObject();
                m.addProperty("role", "user");
                m.addProperty("content", context);
                msgs.add(m);
                body.add("messages", msgs);

                HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                        .timeout(Duration.ofSeconds(8))
                        .header("content-type", "application/json")
                        .header("x-api-key", cfg.anthropicApiKey)
                        .header("anthropic-version", "2023-06-01")
                        .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                        .build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200) return Optional.<String>empty();
                String text = JsonParser.parseString(res.body()).getAsJsonObject()
                        .getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString().trim();
                if (text.isEmpty() || text.equalsIgnoreCase("NONE")) return Optional.<String>empty();
                return Optional.of(text);
            } catch (Exception e) {
                return Optional.<String>empty();
            }
        });
    }
}
