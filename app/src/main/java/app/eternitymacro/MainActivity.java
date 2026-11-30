package app.eternitymacro;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "macro_settings";
    private static final String ROUTE_KEY = "route";
    private static final String QUEST_KEY = "quest_notes";
    private static final String HONEY_START_KEY = "honey_start";
    private static final String HONEY_NOW_KEY = "honey_now";

    private final int background = Color.rgb(16, 26, 27);
    private final int surface = Color.rgb(27, 41, 42);
    private final int muted = Color.rgb(162, 183, 177);
    private final int accent = Color.rgb(66, 201, 149);
    private LinearLayout routeList;
    private TextView statusText;
    private TextView honeyDelta;
    private EditText honeyStartInput;
    private EditText honeyNowInput;
    private EditText loopInput;
    private EditText questInput;
    private TextView questText;
    private TextView screenText;
    private Switch repeatForeverSwitch;
    private Switch autoQuestSwitch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        buildScreen();
        refreshRoute();
        refreshTracker();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(28));
        scroll.addView(page);

        TextView brand = text("ETERNITY  /  BEE SWARM", 12, accent, true);
        brand.setLetterSpacing(0.08f);
        page.addView(brand);
        TextView title = text("Grind, your way.", 28, Color.WHITE, true);
        LinearLayout.LayoutParams titleParams = params(-1, -2);
        titleParams.topMargin = dp(7);
        page.addView(title, titleParams);
        TextView intro = text("A configurable Android macro and session tracker.", 14, muted, false);
        LinearLayout.LayoutParams introParams = params(-1, -2);
        introParams.topMargin = dp(5);
        page.addView(intro, introParams);

        LinearLayout statusCard = card();
        LinearLayout.LayoutParams cardParams = params(-1, -2);
        cardParams.topMargin = dp(22);
        page.addView(statusCard, cardParams);
        TextView statusHeading = text("MACRO STATUS", 11, muted, true);
        statusHeading.setLetterSpacing(0.07f);
        statusCard.addView(statusHeading);
        statusText = text("Checking accessibility…", 16, Color.WHITE, true);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(7);
        statusCard.addView(statusText, statusParams);
        Button accessibilityButton = button("Set up Accessibility");
        LinearLayout.LayoutParams accessButtonParams = params(-1, 48);
        accessButtonParams.topMargin = dp(13);
        statusCard.addView(accessibilityButton, accessButtonParams);
        accessibilityButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        LinearLayout routeCard = card();
        LinearLayout.LayoutParams routeCardParams = params(-1, -2);
        routeCardParams.topMargin = dp(14);
        page.addView(routeCard, routeCardParams);
        addSectionTitle(routeCard, "Tap route", "Set screen positions as percentages (0–100). The route only runs in Roblox.");
        routeList = new LinearLayout(this);
        routeList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams routeListParams = params(-1, -2);
        routeListParams.topMargin = dp(12);
        routeCard.addView(routeList, routeListParams);
        Button addAction = button("+ Add tap action");
        LinearLayout.LayoutParams addParams = params(-1, 46);
        addParams.topMargin = dp(12);
        routeCard.addView(addAction, addParams);
        addAction.setOnClickListener(v -> showAddActionDialog());

        TextView loopsLabel = text("Route repeats", 13, muted, true);
        LinearLayout.LayoutParams loopsLabelParams = params(-1, -2);
        loopsLabelParams.topMargin = dp(14);
        routeCard.addView(loopsLabel, loopsLabelParams);
        loopInput = input("1", InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams loopParams = params(-1, 48);
        loopParams.topMargin = dp(6);
        routeCard.addView(loopInput, loopParams);
        loopInput.setText(prefs().getString("repeat_count", "1"));
        repeatForeverSwitch = new Switch(this);
        repeatForeverSwitch.setText("Repeat until stopped");
        repeatForeverSwitch.setTextColor(Color.WHITE);
        repeatForeverSwitch.setTextSize(13);
        repeatForeverSwitch.setChecked(prefs().getBoolean("repeat_forever", false));
        LinearLayout.LayoutParams repeatForeverParams = params(-1, 48);
        repeatForeverParams.topMargin = dp(5);
        routeCard.addView(repeatForeverSwitch, repeatForeverParams);
        loopInput.setEnabled(!repeatForeverSwitch.isChecked());
        repeatForeverSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            loopInput.setEnabled(!checked);
            prefs().edit().putBoolean("repeat_forever", checked).apply();
        });

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionRowParams = params(-1, 48);
        actionRowParams.topMargin = dp(12);
        routeCard.addView(actionRow, actionRowParams);
        Button startButton = button("Start route");
        Button stopButton = button("Stop");
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -1, 1);
        actionRow.addView(startButton, half);
        LinearLayout.LayoutParams secondHalf = new LinearLayout.LayoutParams(0, -1, 1);
        secondHalf.leftMargin = dp(8);
        actionRow.addView(stopButton, secondHalf);
        startButton.setOnClickListener(v -> startRoute());
        stopButton.setOnClickListener(v -> stopRoute());

        LinearLayout trackers = new LinearLayout(this);
        trackers.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trackerRowParams = params(-1, -2);
        trackerRowParams.topMargin = dp(14);
        page.addView(trackers, trackerRowParams);
        LinearLayout honeyCard = card();
        LinearLayout.LayoutParams trackerCardParams = new LinearLayout.LayoutParams(0, -2, 1);
        trackers.addView(honeyCard, trackerCardParams);
        LinearLayout questCard = card();
        LinearLayout.LayoutParams questCardParams = new LinearLayout.LayoutParams(0, -2, 1);
        questCardParams.leftMargin = dp(10);
        trackers.addView(questCard, questCardParams);

        addSectionTitle(honeyCard, "Honey log", "Manual session totals");
        honeyStartInput = input("Start honey", InputType.TYPE_CLASS_NUMBER);
        honeyNowInput = input("Current honey", InputType.TYPE_CLASS_NUMBER);
        addInput(honeyCard, honeyStartInput);
        addInput(honeyCard, honeyNowInput);
        honeyDelta = text("Earned: —", 13, accent, true);
        LinearLayout.LayoutParams deltaParams = params(-1, -2);
        deltaParams.topMargin = dp(9);
        honeyCard.addView(honeyDelta, deltaParams);
        Button saveHoney = button("Save");
        LinearLayout.LayoutParams honeyButtonParams = params(-1, 42);
        honeyButtonParams.topMargin = dp(10);
        honeyCard.addView(saveHoney, honeyButtonParams);
        saveHoney.setOnClickListener(v -> saveHoney());

        addSectionTitle(questCard, "Quest notes", "Track a goal manually");
        questInput = input("Quest or goal", InputType.TYPE_CLASS_TEXT);
        addInput(questCard, questInput);
        questText = text("No quest saved", 13, muted, false);
        LinearLayout.LayoutParams questTextParams = params(-1, -2);
        questTextParams.topMargin = dp(9);
        questCard.addView(questText, questTextParams);
        Button saveQuest = button("Save goal");
        LinearLayout.LayoutParams questButtonParams = params(-1, 42);
        questButtonParams.topMargin = dp(10);
        questCard.addView(saveQuest, questButtonParams);
        saveQuest.setOnClickListener(v -> saveQuest());

        LinearLayout screenCard = card();
        LinearLayout.LayoutParams screenCardParams = params(-1, -2);
        screenCardParams.topMargin = dp(14);
        page.addView(screenCard, screenCardParams);
        addSectionTitle(screenCard, "On-device screen reader",
                "Reads visible text locally to help inspect your own game's quest UI.");
        Button scanButton = button("Scan current screen");
        LinearLayout.LayoutParams scanParams = params(-1, 44);
        scanParams.topMargin = dp(10);
        screenCard.addView(scanButton, scanParams);
        screenText = text("No screen scan yet", 13, muted, false);
        LinearLayout.LayoutParams screenTextParams = params(-1, -2);
        screenTextParams.topMargin = dp(9);
        screenCard.addView(screenText, screenTextParams);
        scanButton.setOnClickListener(v -> scanCurrentScreen());

        autoQuestSwitch = new Switch(this);
        autoQuestSwitch.setText("Auto-tap visible Accept / Claim buttons");
        autoQuestSwitch.setTextColor(Color.WHITE);
        autoQuestSwitch.setTextSize(13);
        autoQuestSwitch.setChecked(prefs().getBoolean("auto_quest_buttons", false));
        LinearLayout.LayoutParams autoQuestParams = params(-1, -2);
        autoQuestParams.topMargin = dp(14);
        screenCard.addView(autoQuestSwitch, autoQuestParams);
        TextView autoQuestHelp = text(
                "Optional on-device OCR checks every 12 seconds and taps only a visible label exactly matching Accept, Accept Quest, Claim, or Claim Reward. It does not complete objectives or pick up tokens.",
                12, muted, false);
        LinearLayout.LayoutParams autoQuestHelpParams = params(-1, -2);
        autoQuestHelpParams.topMargin = dp(6);
        screenCard.addView(autoQuestHelp, autoQuestHelpParams);
        autoQuestSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
            if (service == null) {
                prefs().edit().putBoolean("auto_quest_buttons", checked).apply();
                if (checked) {
                    toast("Enable Accessibility to start auto quest buttons.");
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }
                return;
            }
            service.setQuestAutomationEnabled(checked);
            refreshStatus();
        });

        TextView note = text("Automatic taps can still be wrong if Roblox changes its UI. Review what the OCR reads before enabling. The macro only acts while Roblox is active.", 12, muted, false);
        LinearLayout.LayoutParams noteParams = params(-1, -2);
        noteParams.topMargin = dp(18);
        page.addView(note, noteParams);
        setContentView(scroll);
    }

    private void showAddActionDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(12), dp(20), 0);
        EditText xInput = input("X position % (0–100)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText yInput = input("Y position % (0–100)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText delayInput = input("Wait after tap (ms)", InputType.TYPE_CLASS_NUMBER);
        xInput.setText("50");
        yInput.setText("50");
        delayInput.setText("1000");
        addInput(form, xInput);
        addInput(form, yInput);
        addInput(form, delayInput);
        new AlertDialog.Builder(this)
                .setTitle("Add tap action")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (dialog, which) -> {
                    try {
                        double x = Double.parseDouble(xInput.getText().toString());
                        double y = Double.parseDouble(yInput.getText().toString());
                        long delay = Long.parseLong(delayInput.getText().toString());
                        if (x < 0 || x > 100 || y < 0 || y > 100 || delay < 100 || delay > 60000) {
                            toast("Positions must be 0–100%; wait must be 100–60000 ms.");
                            return;
                        }
                        JSONObject action = new JSONObject();
                        action.put("x", x);
                        action.put("y", y);
                        action.put("delay", delay);
                        JSONArray actions = getRoute();
                        actions.put(action);
                        prefs().edit().putString(ROUTE_KEY, actions.toString()).apply();
                        refreshRoute();
                    } catch (NumberFormatException | JSONException e) {
                        toast("Enter valid numbers for all fields.");
                    }
                })
                .show();
    }

    private void refreshRoute() {
        if (routeList == null) return;
        routeList.removeAllViews();
        JSONArray actions = getRoute();
        if (actions.length() == 0) {
            routeList.addView(text("No actions yet. Add the taps for your route.", 13, muted, false));
            return;
        }
        for (int i = 0; i < actions.length(); i++) {
            JSONObject action = actions.optJSONObject(i);
            if (action == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(7), dp(6), dp(7));
            row.setBackground(roundRect(Color.rgb(36, 53, 53), dp(10)));
            LinearLayout.LayoutParams rowParams = params(-1, -2);
            rowParams.topMargin = dp(5);
            routeList.addView(row, rowParams);
            TextView detail = text(String.format(Locale.US, "%d. Tap %.0f%%, %.0f%%  ·  %d ms", i + 1,
                    action.optDouble("x"), action.optDouble("y"), action.optLong("delay")), 12, Color.WHITE, false);
            row.addView(detail, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = button("×");
            row.addView(remove, params(44, 38));
            remove.setOnClickListener(v -> {
                JSONArray updated = getRoute();
                JSONArray kept = new JSONArray();
                for (int j = 0; j < updated.length(); j++) {
                    if (j != index) kept.put(updated.optJSONObject(j));
                }
                prefs().edit().putString(ROUTE_KEY, kept.toString()).apply();
                refreshRoute();
            });
        }
    }

    private void startRoute() {
        boolean repeatForever = repeatForeverSwitch.isChecked();
        int repeats = -1;
        if (!repeatForever) {
            try {
                repeats = Integer.parseInt(loopInput.getText().toString());
            } catch (NumberFormatException e) {
                toast("Enter a repeat count from 1 to 1000.");
                return;
            }
            if (repeats < 1 || repeats > 1000) {
                toast("Repeat count must be between 1 and 1000.");
                return;
            }
        }
        if (getRoute().length() == 0) {
            toast("Add at least one tap action first.");
            return;
        }
        if (!repeatForever) {
            prefs().edit().putString("repeat_count", Integer.toString(repeats)).apply();
        }
        if (!isAccessibilityEnabled()) {
            toast("Enable the Accessibility service first.");
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (service == null) {
            toast("Accessibility is enabled, but the service is not ready. Try again.");
            return;
        }
        service.startRoute(repeats);
        refreshStatus();
    }

    private void stopRoute() {
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (service != null) service.stopRoute("Stopped by you");
        refreshStatus();
    }

    private void scanCurrentScreen() {
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (service == null) {
            toast("Enable the Accessibility service before scanning.");
            return;
        }
        screenText.setText("Scanning current screen…");
        service.analyzeCurrentScreen(new BeeMacroAccessibilityService.ScreenAnalysisCallback() {
            @Override
            public void onSuccess(String recognizedText) {
                String result = recognizedText.trim().isEmpty()
                        ? "No readable text found." : recognizedText;
                prefs().edit().putString("screen_text", result).apply();
                screenText.setText(result);
            }

            @Override
            public void onFailure(String message) {
                screenText.setText(message);
                toast(message);
            }
        });
    }

    private void saveHoney() {
        String start = honeyStartInput.getText().toString().trim();
        String now = honeyNowInput.getText().toString().trim();
        try {
            long startValue = Long.parseLong(start);
            long nowValue = Long.parseLong(now);
            if (startValue < 0 || nowValue < 0) throw new NumberFormatException();
            prefs().edit().putLong(HONEY_START_KEY, startValue).putLong(HONEY_NOW_KEY, nowValue).apply();
            refreshTracker();
        } catch (NumberFormatException e) {
            toast("Enter non-negative whole-number honey values.");
        }
    }

    private void saveQuest() {
        String quest = questInput.getText().toString().trim();
        if (quest.isEmpty()) {
            toast("Enter a quest or goal to save.");
            return;
        }
        prefs().edit().putString(QUEST_KEY, quest).apply();
        refreshTracker();
    }

    private void refreshTracker() {
        if (honeyStartInput != null) {
            honeyStartInput.setText(prefs().contains(HONEY_START_KEY)
                    ? Long.toString(prefs().getLong(HONEY_START_KEY, 0)) : "");
            honeyNowInput.setText(prefs().contains(HONEY_NOW_KEY)
                    ? Long.toString(prefs().getLong(HONEY_NOW_KEY, 0)) : "");
            if (prefs().contains(HONEY_START_KEY) && prefs().contains(HONEY_NOW_KEY)) {
                long earned = prefs().getLong(HONEY_NOW_KEY, 0) - prefs().getLong(HONEY_START_KEY, 0);
                honeyDelta.setText(String.format(Locale.US, "Earned: %,d", earned));
            }
        }
        if (questText != null) {
            String savedQuest = prefs().getString(QUEST_KEY, "");
            questText.setText(savedQuest.isEmpty() ? "No quest saved" : savedQuest);
        }
    }

    private void refreshStatus() {
        if (statusText == null) return;
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        String saved = prefs().getString("macro_status", "");
        if (!isAccessibilityEnabled()) {
            statusText.setText("Accessibility is off");
        } else if (service == null) {
            statusText.setText("Ready · service reconnecting");
        } else if (!saved.isEmpty()) {
            statusText.setText(saved);
        } else {
            statusText.setText(service.isRouteRunning() ? "Route running" : "Ready · route stopped");
        }
    }

    private boolean isAccessibilityEnabled() {
        AccessibilityManager manager = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null) return false;
        String expected = getPackageName() + "/" + BeeMacroAccessibilityService.class.getName();
        for (AccessibilityServiceInfo info : manager.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (info.getResolveInfo() != null && info.getResolveInfo().serviceInfo != null) {
                String component = info.getResolveInfo().serviceInfo.packageName + "/"
                        + info.getResolveInfo().serviceInfo.name;
                if (expected.equals(component)) return true;
            }
        }
        return false;
    }

    private JSONArray getRoute() {
        try {
            return new JSONArray(prefs().getString(ROUTE_KEY, "[]"));
        } catch (JSONException e) {
            android.util.Log.e("EternityMacro", "Saved tap route is invalid JSON", e);
            prefs().edit().putString("macro_status", "Saved route is unreadable").apply();
            return new JSONArray();
        }
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(15), dp(15), dp(15), dp(15));
        view.setBackground(roundRect(surface, dp(16)));
        return view;
    }

    private void addSectionTitle(LinearLayout parent, String title, String subtitle) {
        parent.addView(text(title, 17, Color.WHITE, true));
        TextView detail = text(subtitle, 12, muted, false);
        LinearLayout.LayoutParams detailParams = params(-1, -2);
        detailParams.topMargin = dp(4);
        parent.addView(detail, detailParams);
    }

    private void addInput(LinearLayout parent, EditText editText) {
        LinearLayout.LayoutParams inputParams = params(-1, 46);
        inputParams.topMargin = dp(7);
        parent.addView(editText, inputParams);
    }

    private EditText input(String hint, int inputType) {
        EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setTextSize(14);
        editText.setTextColor(Color.WHITE);
        editText.setHintTextColor(muted);
        editText.setHint(hint);
        editText.setInputType(inputType);
        editText.setPadding(dp(12), 0, dp(12), 0);
        editText.setBackground(roundRect(Color.rgb(36, 53, 53), dp(10)));
        return editText;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(13);
        button.setTextColor(Color.rgb(10, 26, 21));
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackground(roundRect(accent, dp(10)));
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (screenText != null) {
            screenText.setText(prefs().getString("screen_text", "No screen scan yet"));
        }
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (autoQuestSwitch != null && service != null) {
            autoQuestSwitch.setChecked(service.isQuestAutomationEnabled());
        }
    }
}
