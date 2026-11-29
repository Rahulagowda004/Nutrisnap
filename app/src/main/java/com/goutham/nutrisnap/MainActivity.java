package com.goutham.nutrisnap;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.goutham.nutrisnap.database.AppRepository;
import com.goutham.nutrisnap.models.Models;
import com.goutham.nutrisnap.utils.NutritionCalculator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final String PREFS = "nutrisnap";
    private static final String USER_ID = "user_id";

    private AppRepository repository;
    private SharedPreferences preferences;
    private LinearLayout root;
    private BottomNavigationView bottomNav;
    private int selectedTab = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);
        repository = new AppRepository(this);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.nutri_background));
        setContentView(root);

        long userId = preferences.getLong(USER_ID, -1);
        if (userId < 0) showLogin();
        else {
            Models.UserProfile profile = repository.getProfile(userId);
            if (profile == null || !profile.isComplete()) showGetStarted(userId);
            else showMainShell(userId);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        long userId = preferences.getLong(USER_ID, -1);
        if (userId >= 0 && root.getChildCount() > 0 && bottomNav != null) {
            if (selectedTab == R.id.nav_progress) showProgress(userId);
            else if (selectedTab == R.id.nav_profile) showProfile(userId);
            else showHome(userId);
        }
    }

    private void showLogin() {
        bottomNav = null;
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = pageContainer();
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(24), dp(36), dp(24), dp(28));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_nutrition);
        logo.setColorFilter(ContextCompat.getColor(this, R.color.nutri_primary));
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        logoParams.gravity = Gravity.CENTER_HORIZONTAL;
        logoParams.bottomMargin = dp(8);
        logo.setLayoutParams(logoParams);
        page.addView(logo);

        TextView title = heading("NutriSnap");
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        TextView subtitle = label("Small steps. Better nourishment.");
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setTextColor(ContextCompat.getColor(this, R.color.nutri_secondary_text));
        subtitle.setPadding(0, 0, 0, dp(20));
        page.addView(subtitle);

        MaterialCardView authCard = card();
        authCard.setCardElevation(dp(4));
        authCard.setStrokeWidth(dp(1));
        authCard.setStrokeColor(ContextCompat.getColor(this, R.color.nutri_outline));
        LinearLayout form = vertical();
        form.setPadding(dp(20), dp(18), dp(20), dp(18));
        TextView formTitle = heading("Welcome back");
        formTitle.setTextSize(23);
        form.addView(formTitle);
        TextView formSubtitle = label("Log in to continue to your nutrition dashboard.");
        formSubtitle.setTextColor(ContextCompat.getColor(this, R.color.nutri_secondary_text));
        form.addView(formSubtitle);

        EditText username = field("Username or email");
        username.setSingleLine(true);
        username.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        EditText email = field("Email address (optional)");
        email.setSingleLine(true);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setVisibility(View.GONE);
        EditText password = field("Password");
        password.setSingleLine(true);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            username.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
            email.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);
            password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        }
        EditText confirmPassword = field("Confirm password");
        confirmPassword.setSingleLine(true);
        confirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        confirmPassword.setVisibility(View.GONE);
        form.addView(username);
        form.addView(email);
        form.addView(password);
        form.addView(confirmPassword);

        MaterialButton submit = primaryButton("Log in");
        TextView switchMode = label("New here? Create an account");
        switchMode.setGravity(Gravity.CENTER);
        switchMode.setTextColor(ContextCompat.getColor(this, R.color.nutri_primary));
        switchMode.setOnClickListener(v -> {
            boolean registering = confirmPassword.getVisibility() != View.VISIBLE;
            email.setVisibility(registering ? View.VISIBLE : View.GONE);
            confirmPassword.setVisibility(registering ? View.VISIBLE : View.GONE);
            formTitle.setText(registering ? "Create your account" : "Welcome back");
            formSubtitle.setText(registering
                    ? "Start tracking your meals and nutrition."
                    : "Log in to continue to your nutrition dashboard.");
            submit.setText(registering ? "Create account" : "Log in");
            setButtonIcon(submit, submit.getText().toString());
            switchMode.setText(registering
                    ? "Already have an account? Log in"
                    : "New here? Create an account");
            username.setError(null);
            email.setError(null);
            password.setError(null);
            confirmPassword.setError(null);
        });
        submit.setOnClickListener(v -> {
            String usernameValue = username.getText().toString().trim();
            String passwordValue = password.getText().toString();
            boolean registering = confirmPassword.getVisibility() == View.VISIBLE;
            if (usernameValue.isEmpty()) {
                username.setError("Enter your username");
                username.requestFocus();
                return;
            }
            if (passwordValue.isEmpty()) {
                password.setError("Enter your password");
                password.requestFocus();
                return;
            }
            if (registering) {
                String emailValue = email.getText().toString().trim();
                if (!emailValue.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
                    email.setError("Enter a valid email address");
                    email.requestFocus();
                    return;
                }
                if (passwordValue.length() < 6) {
                    password.setError("Use at least 6 characters");
                    password.requestFocus();
                    return;
                }
                if (!passwordValue.equals(confirmPassword.getText().toString())) {
                    confirmPassword.setError("Passwords do not match");
                    confirmPassword.requestFocus();
                    return;
                }
                long id = repository.registerUser(usernameValue, emailValue, passwordValue);
                if (id > 0) enterApp(id);
                else if (id == -2) Toast.makeText(this, "Username or email is already in use",
                        Toast.LENGTH_SHORT).show();
                else Toast.makeText(this, "Enter a username and password", Toast.LENGTH_SHORT).show();
            } else {
                long id = repository.loginUser(usernameValue, passwordValue);
                if (id > 0) enterApp(id);
                else if (id == -1) username.setError("No account found for this username");
                else password.setError("That password is incorrect");
            }
        });
        form.addView(submit);
        form.addView(switchMode);
        authCard.addView(form);
        page.addView(authCard);

        TextView privacy = label("Demo account · Your data stays on this device");
        privacy.setGravity(Gravity.CENTER);
        privacy.setTextSize(13);
        privacy.setTextColor(ContextCompat.getColor(this, R.color.nutri_secondary_text));
        privacy.setPadding(0, dp(16), 0, 0);
        page.addView(privacy);
        scroll.addView(page);
        root.addView(scroll);
    }

    private void enterApp(long userId) {
        preferences.edit().putLong(USER_ID, userId).apply();
        Models.UserProfile profile = repository.getProfile(userId);
        if (profile == null || !profile.isComplete()) showGetStarted(userId);
        else showMainShell(userId);
    }

    private void showGetStarted(long userId) {
        bottomNav = null;
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = pageContainer();
        page.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView title = heading("Set up your goals");
        EditText age = field("Age");
        age.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText height = field("Height (cm)");
        height.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText weight = field("Weight (kg)");
        weight.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner activity = spinner(new String[]{"Light activity", "Moderate activity", "Very active", "Highly active"});
        Spinner goal = spinner(new String[]{"Lose weight", "Maintain weight", "Gain weight"});
        MaterialButton save = primaryButton("Save and continue");

        save.setOnClickListener(v -> {
            try {
                int ageValue = Integer.parseInt(age.getText().toString());
                double heightValue = Double.parseDouble(height.getText().toString());
                double weightValue = Double.parseDouble(weight.getText().toString());
                if (ageValue < 13 || ageValue > 100 || heightValue < 100 || heightValue > 250 ||
                        weightValue < 25 || weightValue > 300) {
                    Toast.makeText(this, "Enter a valid age, height, and weight", Toast.LENGTH_SHORT).show();
                    return;
                }
                String[] activityKeys = {"light", "moderate", "very", "high"};
                String[] goalKeys = {"lose", "maintain", "gain"};
                Models.UserProfile p = NutritionCalculator.calculate(ageValue, heightValue, weightValue,
                        activityKeys[activity.getSelectedItemPosition()],
                        goalKeys[goal.getSelectedItemPosition()]);
                p.userId = userId;
                if (repository.saveProfile(p)) showMainShell(userId);
                else Toast.makeText(this, "Could not save profile", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Complete all required fields", Toast.LENGTH_SHORT).show();
            }
        });
        page.addView(title);
        page.addView(age); page.addView(height); page.addView(weight);
        page.addView(label("Activity level")); page.addView(activity);
        page.addView(label("Nutrition goal")); page.addView(goal);
        page.addView(save);
        scroll.addView(page);
        root.addView(scroll);
    }

    private void showMainShell(long userId) {
        root.removeAllViews();
        ScrollView content = new ScrollView(this);
        content.setId(View.generateViewId());
        content.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(content);

        bottomNav = new BottomNavigationView(this);
        bottomNav.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bottomNav.inflateMenu(R.menu.bottom_nav);
        bottomNav.setSelectedItemId(selectedTab);
        bottomNav.setOnItemSelectedListener(item -> {
            selectedTab = item.getItemId();
            if (selectedTab == R.id.nav_home) showHome(userId);
            else if (selectedTab == R.id.nav_progress) showProgress(userId);
            else showProfile(userId);
            return true;
        });
        root.addView(bottomNav);
        if (selectedTab == R.id.nav_progress) showProgress(userId);
        else if (selectedTab == R.id.nav_profile) showProfile(userId);
        else showHome(userId);
    }

    private void replaceMainContent(View view) {
        if (root.getChildCount() == 0) return;
        View content = root.getChildAt(0);
        if (content instanceof ScrollView) {
            ((ScrollView) content).removeAllViews();
            ((ScrollView) content).addView(view);
        }
    }

    private void showHome(long userId) {
        Models.Dashboard dashboard = repository.getDashboard(userId,
                new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
        LinearLayout page = pageContainer();
        page.setPadding(dp(16), dp(20), dp(16), dp(24));
        page.addView(heading("Good " + (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 12
                ? "morning" : "day")));
        page.addView(label(new SimpleDateFormat("EEEE, MMM d", Locale.US).format(new Date())));

        Models.UserProfile p = dashboard.profile;
        if (p == null) p = new Models.UserProfile();
        MaterialCardView summary = card();
        LinearLayout summaryInner = vertical();
        summaryInner.setPadding(dp(18), dp(18), dp(18), dp(18));
        TextView calories = heading(String.format(Locale.US, "%.0f / %.0f kcal",
                dashboard.calories, p.targetCalories));
        calories.setTextSize(22);
        summaryInner.addView(label("Calories consumed"));
        summaryInner.addView(calories);
        summaryInner.addView(label(String.format(Locale.US, "%.0f kcal remaining",
                Math.max(0, p.targetCalories - dashboard.calories))));
        ProgressBar calorieBar = progress(dashboard.calories, p.targetCalories);
        summaryInner.addView(calorieBar);
        summary.addView(summaryInner);
        page.addView(summary);

        page.addView(label("Macronutrients"));
        page.addView(macroRow("Protein", dashboard.protein, p.targetProtein));
        page.addView(macroRow("Carbs", dashboard.carbs, p.targetCarbs));
        page.addView(macroRow("Fat", dashboard.fat, p.targetFat));

        MaterialButton add = primaryButton("+ Add meal");
        add.setOnClickListener(v -> startActivity(new Intent(this, MealAnalysisActivity.class)
                .putExtra("user_id", userId)));
        page.addView(add);

        page.addView(heading("Today's meals"));
        if (dashboard.meals.isEmpty()) {
            MaterialCardView empty = card();
            LinearLayout emptyInner = vertical();
            emptyInner.setPadding(dp(18), dp(18), dp(18), dp(18));
            emptyInner.addView(heading("No meals logged yet"));
            emptyInner.addView(label("Add a photo or enter a meal manually."));
            empty.addView(emptyInner);
            page.addView(empty);
        } else {
            for (Models.Meal meal : dashboard.meals) {
                page.addView(mealCard(meal, userId));
            }
        }
        replaceMainContent(page);
    }

    private View mealCard(Models.Meal meal, long userId) {
        MaterialCardView card = card();
        LinearLayout inner = vertical();
        inner.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView name = heading(meal.name);
        name.setTextSize(17);
        String time = meal.consumedAt.length() >= 16 ? meal.consumedAt.substring(11, 16) : "";
        inner.addView(name);
        inner.addView(label(String.format(Locale.US, "%s · P %.0fg  C %.0fg  F %.0fg",
                time, meal.protein, meal.carbs, meal.fat)));
        inner.addView(label(String.format(Locale.US, "%.0f kcal", meal.calories)));
        card.addView(inner);
        card.setOnClickListener(v -> startActivity(new Intent(this, MealAnalysisActivity.class)
                .putExtra("user_id", userId).putExtra("meal_id", meal.id)));
        return card;
    }

    private View macroRow(String name, double consumed, double target) {
        LinearLayout row = vertical();
        row.setPadding(0, dp(5), 0, dp(5));
        row.addView(label(String.format(Locale.US, "%s  %.0f / %.0fg", name, consumed, target)));
        row.addView(progress(consumed, target));
        return row;
    }

    private void showProgress(long userId) {
        LinearLayout page = pageContainer();
        page.setPadding(dp(16), dp(20), dp(16), dp(24));
        page.addView(heading("Progress"));

        Spinner period = spinner(new String[]{"7 days", "30 days"});
        page.addView(period);
        Models.Progress progress = repository.getProgress(userId,
                period.getSelectedItemPosition() == 0 ? 7 : 30);
        page.addView(progressView(progress));
        period.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                                 int position, long id) {
                Models.Progress p = repository.getProgress(userId, position == 0 ? 7 : 30);
                int after = page.indexOfChild(period) + 1;
                if (page.getChildCount() > after) page.removeViews(after, page.getChildCount() - after);
                page.addView(progressView(p));
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        replaceMainContent(page);
    }

    private View progressView(Models.Progress progress) {
        LinearLayout box = vertical();
        double max = 1;
        for (Models.DayTotal day : progress.days) max = Math.max(max, day.calories);
        for (Models.DayTotal day : progress.days) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView date = label(day.date.substring(5));
            date.setLayoutParams(new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
            ProgressBar bar = progress(day.calories, max);
            bar.setLayoutParams(new LinearLayout.LayoutParams(0, dp(14), 1));
            TextView kcal = label(String.format(Locale.US, " %.0f", day.calories));
            kcal.setLayoutParams(new LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(date); row.addView(bar); row.addView(kcal);
            box.addView(row);
        }
        MaterialCardView averages = card();
        LinearLayout inner = vertical();
        inner.setPadding(dp(18), dp(18), dp(18), dp(18));
        inner.addView(heading("Average daily intake"));
        inner.addView(label(String.format(Locale.US, "Calories  %.0f kcal", progress.averageCalories)));
        inner.addView(label(String.format(Locale.US, "Protein  %.0f g · Carbs  %.0f g · Fat  %.0f g",
                progress.averageProtein, progress.averageCarbs, progress.averageFat)));
        averages.addView(inner);
        box.addView(averages);
        boolean noData = true;
        for (Models.DayTotal day : progress.days) {
            if (day.calories > 0) {
                noData = false;
                break;
            }
        }
        if (noData) box.addView(label("No meal data yet. Logged meals will appear here."));
        return box;
    }

    private void showProfile(long userId) {
        Models.UserProfile fetchedProfile = repository.getProfile(userId);
        final Models.UserProfile p = (fetchedProfile != null) ? fetchedProfile : new Models.UserProfile();
        LinearLayout page = pageContainer();
        page.setPadding(dp(16), dp(20), dp(16), dp(24));
        page.addView(heading("Profile"));
        EditText age = field("Age");
        EditText height = field("Height (cm)");
        EditText weight = field("Weight (kg)");
        age.setInputType(InputType.TYPE_CLASS_NUMBER);
        height.setInputType(InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_CLASS_NUMBER);
        weight.setInputType(InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_CLASS_NUMBER);
        age.setText(String.valueOf(p.age));
        height.setText(String.valueOf(p.heightCm));
        weight.setText(String.valueOf(p.weightKg));
        Spinner activity = spinner(new String[]{"Light activity", "Moderate activity", "Very active", "Highly active"});
        Spinner goal = spinner(new String[]{"Lose weight", "Maintain weight", "Gain weight"});
        setSpinnerSelection(activity, p.activityLevel);
        setSpinnerSelection(goal, p.goal);
        EditText calories = field("Calorie target");
        EditText protein = field("Protein target (g)");
        EditText carbs = field("Carbs target (g)");
        EditText fat = field("Fat target (g)");
        calories.setText(String.format(Locale.US, "%.0f", p.targetCalories));
        protein.setText(String.format(Locale.US, "%.0f", p.targetProtein));
        carbs.setText(String.format(Locale.US, "%.0f", p.targetCarbs));
        fat.setText(String.format(Locale.US, "%.0f", p.targetFat));
        calories.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        protein.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        carbs.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        fat.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        MaterialButton save = primaryButton("Save profile");
        save.setOnClickListener(v -> {
            try {
                p.age = Integer.parseInt(age.getText().toString());
                p.heightCm = Double.parseDouble(height.getText().toString());
                p.weightKg = Double.parseDouble(weight.getText().toString());
                p.activityLevel = new String[]{"light", "moderate", "very", "high"}[activity.getSelectedItemPosition()];
                p.goal = new String[]{"lose", "maintain", "gain"}[goal.getSelectedItemPosition()];
                p.targetCalories = Double.parseDouble(calories.getText().toString());
                p.targetProtein = Double.parseDouble(protein.getText().toString());
                p.targetCarbs = Double.parseDouble(carbs.getText().toString());
                p.targetFat = Double.parseDouble(fat.getText().toString());
                p.userId = userId;
                Toast.makeText(this, repository.saveProfile(p) ? "Profile saved" : "Could not save profile",
                        Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Enter valid profile values", Toast.LENGTH_SHORT).show();
            }
        });
        MaterialButton logout = secondaryButton("Log out");
        logout.setOnClickListener(v -> {
            preferences.edit().remove(USER_ID).apply();
            selectedTab = R.id.nav_home;
            showLogin();
        });
        page.addView(age); page.addView(height); page.addView(weight);
        page.addView(label("Activity level")); page.addView(activity);
        page.addView(label("Nutrition goal")); page.addView(goal);
        page.addView(calories); page.addView(protein); page.addView(carbs); page.addView(fat);
        page.addView(save); page.addView(logout);
        replaceMainContent(page);
    }

    private void setSpinnerSelection(Spinner spinner, String key) {
        if ("light".equals(key)) spinner.setSelection(0);
        else if ("very".equals(key)) spinner.setSelection(2);
        else if ("high".equals(key)) spinner.setSelection(3);
        else if ("lose".equals(key)) spinner.setSelection(0);
        else if ("gain".equals(key)) spinner.setSelection(2);
        else spinner.setSelection(1);
    }

    private LinearLayout pageContainer() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }
    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }
    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, dp(8));
        card.setLayoutParams(params);
        card.setRadius(dp(16));
        card.setCardElevation(dp(2));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.nutri_surface));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.nutri_outline));
        return card;
    }
    private TextView heading(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(21);
        view.setTypeface(view.getTypeface(), Typeface.BOLD);
        view.setPadding(0, dp(8), 0, dp(8));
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
        EditText edit = new EditText(this);
        edit.setHint(hint);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(6), 0, dp(6));
        edit.setLayoutParams(params);
        return edit;
    }
    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, values));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(6), 0, dp(12));
        spinner.setLayoutParams(params);
        return spinner;
    }
    private MaterialButton primaryButton(String text) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        setButtonIcon(button, text);
        button.setLayoutParams(buttonParams());
        return button;
    }
    private MaterialButton secondaryButton(String text) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        setButtonIcon(button, text);
        button.setLayoutParams(buttonParams());
        button.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.nutri_secondary_button));
        button.setTextColor(ContextCompat.getColor(this, R.color.nutri_primary_dark));
        return button;
    }
    private void setButtonIcon(MaterialButton button, String text) {
        int icon = 0;
        if ("Log in".equals(text)) icon = R.drawable.ic_login;
        else if ("Create account".equals(text) || "Create demo account".equals(text))
            icon = R.drawable.ic_person_add;
        else if ("Add meal".equals(text) || "+ Add meal".equals(text))
            icon = R.drawable.ic_add;
        else if ("Save and continue".equals(text) || "Save profile".equals(text))
            icon = R.drawable.ic_save;
        else if ("Log out".equals(text)) icon = R.drawable.ic_logout;
        if (icon != 0) {
            button.setIconResource(icon);
            button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            button.setIconPadding(dp(8));
        }
    }
    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(0, dp(8), 0, dp(8));
        return params;
    }
    private ProgressBar progress(double value, double max) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress((int) Math.min(100, max > 0 ? value / max * 100 : 0));
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));
        return bar;
    }
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
