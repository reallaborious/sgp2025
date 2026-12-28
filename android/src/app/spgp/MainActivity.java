package app.spgp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int SECRET = InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    private final List<String> history = new ArrayList<>();
    private SharedPreferences preferences;
    private boolean dark;
    private EditText master, secret, domain;
    private CheckBox trim, symbols;
    private SeekBar length;
    private TextView result;
    private Button forget, reveal;
    private LinearLayout output;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        preferences = getSharedPreferences("local", MODE_PRIVATE);
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        dark = preferences.getBoolean("dark", mode == Configuration.UI_MODE_NIGHT_YES);
        try {
            JSONArray saved = new JSONArray(preferences.getString("domains", "[]"));
            for (int i = 0; i < saved.length(); i++) history.add(saved.getString(i));
        } catch (org.json.JSONException invalid) {
            history.clear();
        }
        buildForm();
        Intent intent = getIntent();
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text == null) return;
            Uri uri = Uri.parse(text.trim());
            if ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) {
                String host = uri.getHost();
                if (host != null && !host.matches(".*\\s.*")) {
                    domain.setText(Spgp.prefill(host.toLowerCase(Locale.ROOT)));
                }
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout group(LinearLayout parent, int orientation) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(orientation);
        box.setGravity(Gravity.CENTER_VERTICAL);
        if (parent != null) parent.addView(box, -1, -2);
        return box;
    }

    private TextView label(LinearLayout parent, String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setPadding(dp(4), dp(8), dp(4), dp(4));
        parent.addView(view);
        return view;
    }

    private Button button(LinearLayout parent, String title, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setOnClickListener(action);
        parent.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private CheckBox check(LinearLayout parent, String text, boolean checked) {
        CheckBox box = new CheckBox(this);
        box.setText(text);
        box.setChecked(checked);
        box.setMinimumHeight(dp(48));
        parent.addView(box, -1, -2);
        return box;
    }

    private EditText field(LinearLayout parent, String hint, int type) {
        EditText edit = new EditText(this);
        edit.setSingleLine();
        edit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        edit.setInputType(type);
        edit.setHint(hint);
        edit.setMinimumHeight(dp(52));
        edit.setSaveEnabled(false);
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING |
                EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        parent.addView(edit, -1, -2);
        return edit;
    }

    private void watch(EditText field, Runnable update) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { update.run(); }
        });
    }

    private void buildForm() {
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar :
                android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout screen = group(null, LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        scroll.setFillViewport(true);
        screen.setBackgroundColor(dark ? 0xff111820 : 0xfff6f8fc);
        screen.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        screen.setSaveFromParentEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 30) Privacy.exclude(screen);
        screen.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout form = group(null, LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), dp(20));
        scroll.addView(form, -1, -2);
        LinearLayout header = group(form, LinearLayout.HORIZONTAL);
        label(header, "SuperGenPass", 23).setTypeface(Typeface.DEFAULT_BOLD);
        button(header, dark ? "Light" : "Dark", v -> switchTheme());

        master = field(form, "Master password", SECRET);
        domain = field(form, "Domain", InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        LinearLayout tools = group(form, LinearLayout.HORIZONTAL);
        button(tools, "History", v -> showHistory());
        forget = button(tools, "Remove", v -> {
            history.remove(domain.getText().toString());
            saveHistory();
            toast("Removed from history");
        });
        forget.setEnabled(false);
        trim = check(form, "Trim subdomains (last 2 labels)", true);
        secret = field(form, "Secret (optional)", SECRET);
        TextView caption = label(form, "", 16);
        length = new SeekBar(this);
        length.setMax(20);
        length.setContentDescription("Password length");
        // View.setMinimumHeight works on API 26+. SeekBar.setMinHeight fails on Android 9.
        length.setMinimumHeight(dp(48));
        form.addView(length, -1, -2);
        length.setProgress(Spgp.DEFAULT_LENGTH - 4);
        caption.setText("Length   " + Spgp.DEFAULT_LENGTH);
        length.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int value, boolean user) {
                caption.setText("Length   " + (4 + value));
                refreshResult();
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        symbols = check(form, "Special characters   " + Spgp.SYMBOLS, false);
        LinearLayout actions = group(form, LinearLayout.HORIZONTAL);
        button(actions, "Clear", v -> {
            master.setText("");
            secret.setText("");
            domain.setText("");
            master.requestFocus();
        });

        // Keep the result visible above the keyboard while the form scrolls.
        output = group(screen, LinearLayout.VERTICAL);
        output.setPadding(dp(18), 0, dp(18), dp(6));
        output.setBackgroundColor(dark ? 0xff1c2838 : 0xffe5edfa);
        result = label(output, "", 18);
        result.setContentDescription("Generated password");
        result.setTypeface(Typeface.MONOSPACE);
        result.setSaveEnabled(false);
        LinearLayout controls = group(output, LinearLayout.HORIZONTAL);
        reveal = button(controls, "Reveal", v -> mask(result.getTransformationMethod() == null));
        Button copy = button(controls, "Copy", v -> copy());
        copy.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff195ac4));
        copy.setTextColor(0xffffffff);
        clearResult();
        watch(master, this::refreshResult);
        watch(secret, this::refreshResult);
        watch(domain, () -> {
            refreshResult();
            syncRemoval();
        });
        trim.setOnCheckedChangeListener((v, checked) -> refreshResult());
        symbols.setOnCheckedChangeListener((v, checked) -> refreshResult());
        setContentView(screen);
    }

    private void switchTheme() {
        String site = domain.getText().toString();
        Editable password = master.getText(), suffix = secret.getText();
        boolean shorten = trim.isChecked(), special = symbols.isChecked();
        int progress = length.getProgress();
        dark = !dark;
        preferences.edit().putBoolean("dark", dark).apply();
        buildForm();
        domain.setText(site);
        secret.setText(suffix);
        trim.setChecked(shorten);
        symbols.setChecked(special);
        length.setProgress(progress);
        master.setText(password);
    }

    private void syncRemoval() {
        forget.setEnabled(history.contains(domain.getText().toString()));
    }

    private void saveHistory() {
        preferences.edit().putString("domains", new JSONArray(history).toString()).apply();
        syncRemoval();
    }

    private void showHistory() {
        if (history.isEmpty()) {
            toast("Copy a password to remember its domain");
            return;
        }
        LinearLayout panel = group(null, LinearLayout.VERTICAL);
        panel.setPadding(dp(16), 0, dp(16), 0);
        EditText search = field(panel, "Search domains", InputType.TYPE_CLASS_TEXT);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, new ArrayList<>(history));
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        panel.addView(list, -1, dp(240));
        watch(search, () -> {
            adapter.clear();
            adapter.addAll(Spgp.matches(history, search.getText().toString()));
        });
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Domain history")
                .setView(panel).setNegativeButton("Cancel", null).create();
        list.setOnItemClickListener((parent, view, position, id) -> {
            domain.setText(adapter.getItem(position));
            dialog.dismiss();
        });
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    private void refreshResult() {
        if (master.length() == 0 || domain.length() == 0) {
            clearResult();
            return;
        }
        String site = domain.getText().toString();
        try {
            String password = Spgp.generate(master.getText().toString(), site,
                    4 + length.getProgress(), secret.getText().toString(),
                    trim.isChecked(), symbols.isChecked());
            result.setText(password);
        } catch (IllegalStateException failure) {
            clearResult();
            toast("Unable to generate a valid password");
            return;
        }
        output.setVisibility(View.VISIBLE);
    }

    private void mask(boolean hidden) {
        result.setTransformationMethod(hidden ? PasswordTransformationMethod.getInstance() : null);
        reveal.setText(hidden ? "Reveal" : "Hide");
    }

    private void clearResult() {
        result.setText("");
        mask(true);
        output.setVisibility(View.GONE);
    }

    private void copy() {
        if (result.length() == 0) return;
        ClipData clip = ClipData.newPlainText("SPGP", result.getText().toString());
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
        clip.getDescription().setExtras(extras);
        getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        // Typing must never fill history with partial domain names.
        Spgp.remember(history, domain.getText().toString());
        saveHistory();
        toast("Copied to clipboard");
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onStop() {
        super.onStop();
        master.setText("");
        secret.setText("");
        clearResult();
    }
}
