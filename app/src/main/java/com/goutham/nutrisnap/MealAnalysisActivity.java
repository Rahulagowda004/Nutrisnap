package com.goutham.nutrisnap;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import android.widget.ArrayAdapter;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.goutham.nutrisnap.ai.GeminiMealAnalyzer;
import com.goutham.nutrisnap.database.AppRepository;
import com.goutham.nutrisnap.models.Models;
import com.goutham.nutrisnap.utils.ImageStorageHelper;

import java.io.File;
import java.util.Locale;

public class MealAnalysisActivity extends AppCompatActivity {
    private AppRepository repository;
    private long userId;
    private long mealId;
    private Models.Meal meal;
    private String imagePath;
    private Uri cameraUri;
    private LinearLayout page, itemContainer;
    private ImageView imagePreview;
    private TextView totals;
    private Spinner mealCategory;
    private MaterialButton analyzeButton;
    private GeminiMealAnalyzer analyzer = new GeminiMealAnalyzer();

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) copySelectedImage(uri);
            });
    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraUri != null) copySelectedImage(cameraUri);
                else Toast.makeText(this, "No photo captured", Toast.LENGTH_SHORT).show();
            });
    private final ActivityResultLauncher<String> cameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCamera();
                else Toast.makeText(this, "Camera permission is required", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = new AppRepository(this);
        userId = getIntent().getLongExtra("user_id", -1);
        mealId = getIntent().getLongExtra("meal_id", -1);
        meal = mealId > 0 ? repository.getMeal(mealId, userId) : new Models.Meal();
        if (meal == null) {
            Toast.makeText(this, "Meal not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (meal.consumedAt == null) meal.consumedAt = AppRepository.nowIso();
        if (meal.userId == 0) meal.userId = userId;
        imagePath = meal.imagePath;

        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        page.setPadding(pad, dp(20), pad, dp(24));
        page.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = heading(mealId > 0 ? "Meal details" : "Analyze a meal");
        title.setTextSize(24);
        page.addView(title);
        TextView privacy = label("AI estimates are approximate. The selected image is sent to Gemini for analysis.");
        privacy.setTextSize(13);
        page.addView(privacy);

        imagePreview = new ImageView(this);
        imagePreview.setAdjustViewBounds(true);
        imagePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imagePreview.setContentDescription("Selected meal photo preview");
        imagePreview.setBackgroundColor(0xFFEFEFEF);
        imagePreview.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        page.addView(imagePreview);
        updateImagePreview();

        page.addView(label("Meal category"));
        mealCategory = new Spinner(this);
        String[] categories = {"Breakfast", "Lunch", "Dinner", "Snacks", "Other"};
        mealCategory.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, categories));
        mealCategory.setSelection(categoryIndex(meal.name, meal.consumedAt));
        page.addView(mealCategory);

        if (mealId < 0) {
            LinearLayout imageButtons = new LinearLayout(this);
            imageButtons.setOrientation(LinearLayout.HORIZONTAL);
            MaterialButton camera = primaryButton("Camera");
            MaterialButton gallery = secondaryButton("Gallery");
            camera.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
            gallery.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
            camera.setOnClickListener(v -> cameraPermission.launch(Manifest.permission.CAMERA));
            gallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
            imageButtons.addView(camera);
            imageButtons.addView(gallery);
            page.addView(imageButtons);

            analyzeButton = primaryButton("Analyze with Gemini");
            analyzeButton.setEnabled(false);
            analyzeButton.setOnClickListener(v -> analyzeImage());
            page.addView(analyzeButton);
        }

        page.addView(label("Food items"));
        itemContainer = new LinearLayout(this);
        itemContainer.setOrientation(LinearLayout.VERTICAL);
        page.addView(itemContainer);
        for (Models.FoodItem item : meal.items) addItemCard(item);
        totals = label("Approximate totals: Calories 0 kcal · Protein 0 g · Carbohydrates 0 g · Fat 0 g");
        page.addView(totals);
        MaterialButton addItem = secondaryButton("+ Add food item");
        addItem.setOnClickListener(v -> {
            Models.FoodItem item = new Models.FoodItem();
            item.name = "Food item";
            meal.items.add(item);
            addItemCard(item);
            updateTotals();
        });
        page.addView(addItem);

        MaterialButton save = primaryButton("Save meal");
        save.setOnClickListener(v -> saveMeal());
        page.addView(save);
        if (mealId > 0) {
            MaterialButton delete = secondaryButton("Delete meal");
            delete.setOnClickListener(v -> confirmDelete());
            page.addView(delete);
        }

        scroll.addView(page);
        setContentView(scroll);
        updateTotals();
    }

    private void launchCamera() {
        try {
            File file = ImageStorageHelper.createEmptyImageFile(this);
            cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            cameraLauncher.launch(cameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "Could not create image file", Toast.LENGTH_SHORT).show();
        }
    }

    private void copySelectedImage(Uri uri) {
        try {
            imagePath = ImageStorageHelper.copyAndCompress(this, uri);
            meal.imagePath = imagePath;
            updateImagePreview();
            if (analyzeButton != null) analyzeButton.setEnabled(true);
            Toast.makeText(this, "Image ready", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Unsupported or unreadable image", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateImagePreview() {
        if (imagePreview == null) return;
        if (imagePath == null || !new File(imagePath).isFile()) {
            imagePreview.setImageDrawable(null);
            imagePreview.setVisibility(View.GONE);
            return;
        }
        imagePreview.setImageURI(Uri.fromFile(new File(imagePath)));
        imagePreview.setVisibility(View.VISIBLE);
    }

    private void analyzeImage() {
        if (imagePath == null) {
            Toast.makeText(this, "Select or capture an image first", Toast.LENGTH_SHORT).show();
            return;
        }
        analyzeButton.setEnabled(false);
        analyzeButton.setText("Analyzing...");
        new Thread(() -> {
            try {
                byte[] bytes = ImageStorageHelper.readCompressedBytes(imagePath);
                analyzer.analyze(bytes, new GeminiMealAnalyzer.Callback() {
                    @Override public void onSuccess(Models.Meal analyzed) {
                        analyzed.userId = userId;
                        analyzed.imagePath = imagePath;
                        analyzed.consumedAt = AppRepository.nowIso();
                        meal = analyzed;
                        mealCategory.setSelection(categoryIndex(meal.name, meal.consumedAt));
                        itemContainer.removeAllViews();
                        for (Models.FoodItem item : meal.items) addItemCard(item);
                        updateTotals();
                        analyzeButton.setText("Analyze again");
                        analyzeButton.setEnabled(true);
                    }
                    @Override public void onError(String message) {
                        Toast.makeText(MealAnalysisActivity.this, message, Toast.LENGTH_LONG).show();
                        analyzeButton.setText("Retry Gemini analysis");
                        analyzeButton.setEnabled(true);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    analyzeButton.setText("Retry Gemini analysis");
                    analyzeButton.setEnabled(true);
                    Toast.makeText(this, "Could not read image", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void addItemCard(Models.FoodItem item) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(12), dp(12), dp(12), dp(12));
        EditText name = field("Food name");
        name.setText(item.name);
        EditText quantity = numberField("Quantity (g)");
        EditText calories = numberField("Calories (kcal)");
        EditText protein = numberField("Protein (g)");
        EditText carbs = numberField("Carbohydrates (g)");
        EditText fat = numberField("Fat (g)");
        EditText[] nutritionFields = {calories, protein, carbs, fat};
        double[] nutritionValues = {item.calories, item.protein, item.carbs, item.fat};
        double[] previousQuantity = {item.quantityG};
        boolean[] updatingNutrition = {false};
        quantity.setText(String.format(Locale.US, "%.1f", item.quantityG));
        calories.setText(String.format(Locale.US, "%.1f", item.calories));
        protein.setText(String.format(Locale.US, "%.1f", item.protein));
        carbs.setText(String.format(Locale.US, "%.1f", item.carbs));
        fat.setText(String.format(Locale.US, "%.1f", item.fat));
        inner.addView(name);
        addLabeledValue(inner, "Quantity (g)", quantity);
        addLabeledValue(inner, "Calories (kcal)", calories);
        addLabeledValue(inner, "Protein (g)", protein);
        addLabeledValue(inner, "Carbohydrates (g)", carbs);
        addLabeledValue(inner, "Fat (g)", fat);
        MaterialButton remove = secondaryButton("Remove item");
        remove.setOnClickListener(v -> {
            meal.items.remove(item);
            itemContainer.removeView(card);
            updateTotals();
        });
        inner.addView(remove);
        card.addView(inner);
        card.setRadius(dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(6), 0, dp(6));
        card.setLayoutParams(params);
        itemContainer.addView(card);

        name.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                item.name = s.toString().trim();
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        quantity.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                double newQuantity = parse(quantity);
                item.quantityG = newQuantity;
                if (newQuantity > 0 && previousQuantity[0] > 0 &&
                        Double.compare(newQuantity, previousQuantity[0]) != 0) {
                    double scale = newQuantity / previousQuantity[0];
                    for (int i = 0; i < nutritionValues.length; i++) {
                        nutritionValues[i] *= scale;
                    }
                    updatingNutrition[0] = true;
                    for (int i = 0; i < nutritionFields.length; i++) {
                        nutritionFields[i].setText(String.format(Locale.US, "%.1f", nutritionValues[i]));
                    }
                    updatingNutrition[0] = false;
                    previousQuantity[0] = newQuantity;
                    item.calories = nutritionValues[0];
                    item.protein = nutritionValues[1];
                    item.carbs = nutritionValues[2];
                    item.fat = nutritionValues[3];
                    updateTotals();
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        for (int i = 0; i < nutritionFields.length; i++) {
            final int index = i;
            nutritionFields[i].addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (updatingNutrition[0]) return;
                    double value = parse(nutritionFields[index]);
                    nutritionValues[index] = value;
                    if (index == 0) item.calories = value;
                    else if (index == 1) item.protein = value;
                    else if (index == 2) item.carbs = value;
                    else item.fat = value;
                    updateTotals();
                }
                @Override public void afterTextChanged(android.text.Editable s) {}
            });
        }
    }

    private void updateTotals() {
        if (totals == null) return;
        double calories = 0, protein = 0, carbs = 0, fat = 0;
        for (Models.FoodItem item : meal.items) {
            calories += item.calories;
            protein += item.protein;
            carbs += item.carbs;
            fat += item.fat;
        }
        totals.setText(String.format(Locale.US,
                "Approximate totals: Calories %.0f kcal · Protein %.0f g · Carbohydrates %.0f g · Fat %.0f g",
                calories, protein, carbs, fat));
    }

    private void saveMeal() {
        if (meal.items.isEmpty()) {
            Toast.makeText(this, "Add at least one food item", Toast.LENGTH_SHORT).show();
            return;
        }
        if (mealId > 0) {
            Toast.makeText(this, "Saved meal details are read-only in this POC",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        meal.name = mealCategory.getSelectedItem().toString();
        meal.userId = userId;
        meal.consumedAt = meal.consumedAt == null ? AppRepository.nowIso() : meal.consumedAt;
        meal.imagePath = imagePath;
        long saved = repository.saveMeal(meal);
        if (saved > 0) {
            Toast.makeText(this, "Meal saved", Toast.LENGTH_SHORT).show();
            finish();
        } else Toast.makeText(this, "Could not save meal", Toast.LENGTH_SHORT).show();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete meal?")
                .setMessage("This removes the meal and its food items.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (repository.deleteMeal(mealId, userId)) {
                        if (meal.imagePath != null) {
                            File image = new File(meal.imagePath);
                            if (image.exists()) image.delete();
                        }
                        Toast.makeText(this, "Meal deleted", Toast.LENGTH_SHORT).show();
                        finish();
                    } else Toast.makeText(this, "Could not delete meal", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private double parse(EditText field) {
        try { return Double.parseDouble(field.getText().toString()); }
        catch (Exception e) { return 0; }
    }

    private int categoryIndex(String category, String consumedAt) {
        if (category != null) {
            switch (category.trim().toLowerCase(Locale.ROOT)) {
                case "breakfast": return 0;
                case "lunch": return 1;
                case "dinner": return 2;
                case "snack":
                case "snacks": return 3;
                case "other": return 4;
            }
        }
        if (consumedAt != null && consumedAt.length() >= 13) {
            try {
                int hour = Integer.parseInt(consumedAt.substring(11, 13));
                if (hour < 11) return 0;
                if (hour < 15) return 1;
                if (hour < 17) return 3;
                return 2;
            } catch (NumberFormatException ignored) {
                return 4;
            }
        }
        return 4;
    }

    private void addLabeledValue(LinearLayout container, String labelText, EditText value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView fieldLabel = label(labelText);
        fieldLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        value.setHint("0");
        value.setSingleLine(true);
        value.setGravity(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);
        value.setPadding(dp(8), dp(4), dp(8), dp(4));
        value.setLayoutParams(new LinearLayout.LayoutParams(dp(112),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(fieldLabel);
        row.addView(value);
        container.addView(row);
    }

    private TextView heading(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(21);
        view.setPadding(0, dp(8), 0, dp(8));
        view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }
    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(15);
        view.setPadding(0, dp(5), 0, dp(5));
        return view;
    }
    private EditText field(String hint) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }
    private EditText numberField(String hint) {
        EditText view = field(hint);
        view.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return view;
    }
    private MaterialButton primaryButton(String text) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        setButtonIcon(button, text);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        return button;
    }
    private MaterialButton secondaryButton(String text) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        setButtonIcon(button, text);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        button.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.nutri_secondary_button));
        button.setTextColor(ContextCompat.getColor(this, R.color.nutri_primary_dark));
        return button;
    }
    private void setButtonIcon(MaterialButton button, String text) {
        int icon = 0;
        if ("Camera".equals(text)) icon = R.drawable.ic_camera;
        else if ("Gallery".equals(text)) icon = R.drawable.ic_photo;
        else if (text.startsWith("Analyze")) icon = R.drawable.ic_auto_awesome;
        else if (text.contains("Add food")) icon = R.drawable.ic_add;
        else if (text.startsWith("Save")) icon = R.drawable.ic_save;
        else if (text.contains("Delete") || text.contains("Remove")) icon = R.drawable.ic_delete;
        if (icon != 0) {
            button.setIconResource(icon);
            button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            button.setIconPadding(dp(8));
        }
    }
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
