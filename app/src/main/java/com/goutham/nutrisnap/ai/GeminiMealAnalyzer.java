package com.goutham.nutrisnap.ai;

import android.os.Handler;
import android.os.Looper;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.goutham.nutrisnap.BuildConfig;
import com.goutham.nutrisnap.models.Models;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiMealAnalyzer {
    public interface Callback {
        void onSuccess(Models.Meal meal);
        void onError(String message);
    }

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(50, TimeUnit.SECONDS)
            .build();

    public void analyze(byte[] imageBytes, Callback callback) {
        if (BuildConfig.GEMINI_API_KEY == null || BuildConfig.GEMINI_API_KEY.trim().isEmpty()) {
            callback.onError("Gemini API key is not configured. Add GEMINI_API_KEY to local.properties.");
            return;
        }
        String prompt = "Analyze this meal image. Estimate nutrition for each complete dish or distinct " +
                "food serving visible in the image. IMPORTANT: Do not split a dish into its ingredients " +
                "(for example, report a burger as one item named 'Burger', not bun, patty, cheese, and " +
                "toppings separately; report a salad as one item named 'Salad'). Use concise common dish " +
                "names such as Burger, Salad, Hot dog, or Sandwich. The meal_name must be a meal occasion " +
                "category, chosen only from Breakfast, Lunch, Dinner, Snacks, or Other; never put a food " +
                "or dish name in meal_name. Identify only visible dishes, do not invent hidden ingredients, " +
                "and estimate portion size in grams and calories/macros for each whole dish. Return ONLY " +
                "valid JSON with keys meal_name and items, where each item has name, estimated_quantity_g, " +
                "calories, protein, carbs, fat. Values must be numbers based on the visible portion.";
        JsonObject image = new JsonObject();
        image.addProperty("mime_type", "image/jpeg");
        image.addProperty("data", android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP));
        JsonObject textPart = new JsonObject();
        textPart.addProperty("text", prompt);
        JsonObject inlinePart = new JsonObject();
        inlinePart.add("inline_data", image);
        JsonArray parts = new JsonArray();
        parts.add(textPart);
        parts.add(inlinePart);
        JsonObject content = new JsonObject();
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject root = new JsonObject();
        root.add("contents", contents);

        String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                + BuildConfig.GEMINI_MODEL + ":generateContent";
        Request request = new Request.Builder().url(url)
                .header("X-goog-api-key", BuildConfig.GEMINI_API_KEY)
                .post(RequestBody.create(root.toString(), MediaType.parse("application/json")))
                .build();

        client.newCall(request).enqueue(new okhttp3.Callback() {
            @Override public void onFailure(okhttp3.Call call, java.io.IOException e) {
                postError(callback, "Network or timeout error. Check your connection and retry.");
            }
            @Override public void onResponse(okhttp3.Call call, Response response) throws java.io.IOException {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    postError(callback, "Gemini request failed (" + response.code() + "). Check API key and quota.");
                    return;
                }
                try {
                    JsonObject root = JsonParser.parseString(body).getAsJsonObject();
                    String text = root.getAsJsonArray("candidates").get(0).getAsJsonObject()
                            .getAsJsonObject("content").getAsJsonArray("parts").get(0)
                            .getAsJsonObject().get("text").getAsString();
                    text = text.trim();
                    int start = text.indexOf('{');
                    int end = text.lastIndexOf('}');
                    if (start < 0 || end <= start) throw new Exception("Invalid JSON");
                    JsonObject result = JsonParser.parseString(text.substring(start, end + 1)).getAsJsonObject();
                    Models.Meal meal = new Models.Meal();
                    meal.name = normalizeMealCategory(
                            result.has("meal_name") ? result.get("meal_name").getAsString() : "Other");
                    JsonArray items = result.getAsJsonArray("items");
                    if (items == null) throw new Exception("No food items");
                    for (int i = 0; i < items.size(); i++) {
                        JsonObject itemJson = items.get(i).getAsJsonObject();
                        Models.FoodItem item = new Models.FoodItem();
                        item.name = getText(itemJson, "name", "Food item");
                        item.quantityG = getNumber(itemJson, "estimated_quantity_g");
                        item.calories = getNumber(itemJson, "calories");
                        item.protein = getNumber(itemJson, "protein");
                        item.carbs = getNumber(itemJson, "carbs");
                        item.fat = getNumber(itemJson, "fat");
                        meal.items.add(item);
                    }
                    if (meal.items.isEmpty()) throw new Exception("No visible foods detected");
                    new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(meal));
                } catch (Exception e) {
                    postError(callback, "Gemini returned an invalid or incomplete meal analysis.");
                }
            }
        });
    }

    private static String getText(JsonObject object, String key, String fallback) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : fallback;
    }

    private static String normalizeMealCategory(String category) {
        if (category == null) return "Other";
        String normalized = category.trim().toLowerCase(java.util.Locale.ROOT);
        switch (normalized) {
            case "breakfast": return "Breakfast";
            case "lunch": return "Lunch";
            case "dinner": return "Dinner";
            case "snack":
            case "snacks": return "Snacks";
            default: return "Other";
        }
    }

    private static double getNumber(JsonObject object, String key) {
        try { return object.has(key) ? object.get(key).getAsDouble() : 0; }
        catch (Exception e) { return 0; }
    }

    private static void postError(Callback callback, String message) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message));
    }
}
