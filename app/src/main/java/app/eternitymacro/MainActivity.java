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
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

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
    private static final int PAGE_GRIND = 0;
    private static final int PAGE_QUESTS = 1;
    private static final int PAGE_SETTINGS = 2;

    private final int background = Color.rgb(12, 19, 23);
    private final int surface = Color.rgb(22, 32, 38);
    private final int surfaceRaised = Color.rgb(30, 43, 48);
    private final int muted = Color.rgb(156, 177, 178);
    private final int accent = Color.rgb(101, 225, 169);
    private final int honey = Color.rgb(255, 195, 91);
    private LinearLayout pageContent;
    private TextView statusText;
    private TextView bagStatusText;
    private TextView questText;
    private TextView honeyDelta;
    private TextView screenText;
    private LinearLayout routeList;
    private EditText loopInput;
    private EditText honeyStartInput;
    private EditText honeyNowInput;
    private EditText questInput;
    private EditText bagPatternsInput;
    private Switch repeatForeverSwitch;
    private Switch autoQuestSwitch;
    private Switch bagMonitorSwitch;
    private TextView intervalValue;
    private TextView thresholdValue;
    private int selectedPage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildShell();
        showPage(PAGE_GRIND);
    }

    private void buildShell() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(background);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(22), dp(14), dp(22), dp(12));
        TextView mark = text("✿", 23, accent, true);
        topBar.addView(mark, params(dp(34), dp(34)));
        LinearLayout brandStack = new LinearLayout(this);
        brandStack.setOrientation(LinearLayout.VERTICAL);
        TextView brand = text("ETERNITY", 14, Color.WHITE, true);
        brand.setLetterSpacing(0.13f);
        brandStack.addView(brand);
        TextView subBrand = text("BEE SWARM COMPANION", 9, muted, true);
        subBrand.setLetterSpacing(0.08f);
        brandStack.addView(subBrand);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(0, -2, 1);
        brandParams.leftMargin = dp(8);
        topBar.addView(brandStack, brandParams);
        TextView settingsShortcut = text("•••", 22, muted, true);
        settingsShortcut.setGravity(Gravity.CENTER);
        settingsShortcut.setOnClickListener(v -> showPage(PAGE_SETTINGS));
        topBar.addView(settingsShortcut, params(dp(40), dp(40)));
        shell.addView(topBar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        pageContent = new LinearLayout(this);
        pageContent.setOrientation(LinearLayout.VERTICAL);
        pageContent.setPadding(dp(20), dp(4), dp(20), dp(22));
        scroll.addView(pageContent);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout navigation = new LinearLayout(this);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(dp(12), dp(8), dp(12), dp(12));
        navigation.setBackground(roundRect(surface, dp(18)));
        LinearLayout.LayoutParams navigationParams = params(-1, dp(66));
        navigationParams.setMargins(dp(14), dp(6), dp(14), dp(10));
        shell.addView(navigation, navigationParams);
        String[] labels = {"Grind", "Quests", "Settings"};
        String[] icons = {"⌂", "✧", "⚙"};
        for (int page = 0; page < labels.length; page++) {
            final int destination = page;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            TextView icon = text(icons[page], 18, muted, true);
            icon.setGravity(Gravity.CENTER);
            TextView label = text(labels[page], 10, muted, true);
            label.setGravity(Gravity.CENTER);
            item.addView(icon);
            item.addView(label);
            item.setOnClickListener(v -> showPage(destination));
            navigation.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
            item.setTag(page);
        }
        setContentView(shell);
    }

    private void showPage(int page) {
        selectedPage = page;
        if (pageContent == null) return;
        pageContent.removeAllViews();
        if (page == PAGE_GRIND) buildGrindPage();
        else if (page == PAGE_QUESTS) buildQuestPage();
        else buildSettingsPage();
        updateNavigationSelection();
    }

    private void updateNavigationSelection() {
        if (!(pageContent.getParent() instanceof ScrollView)) return;
        ScrollView scroll = (ScrollView) pageContent.getParent();
        if (!(scroll.getParent() instanceof LinearLayout)) return;
        LinearLayout shell = (LinearLayout) scroll.getParent();
        LinearLayout navigation = (LinearLayout) shell.getChildAt(shell.getChildCount() - 1);
        for (int i = 0; i < navigation.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) navigation.getChildAt(i);
            int color = i == selectedPage ? accent : muted;
            ((TextView) item.getChildAt(0)).setTextColor(color);
            ((TextView) item.getChildAt(1)).setTextColor(color);
            item.setBackground(i == selectedPage ? roundRect(Color.rgb(38, 58, 56), dp(13)) : null);
        }
    }

    private void buildGrindPage() {
        addPageHeading("YOUR HIVE", "A calmer way to grind", "Set up a route, keep an eye on your session, and stay in control.");

        LinearLayout hero = card(Color.rgb(24, 49, 45), 22);
        hero.setBackground(gradient(Color.rgb(24, 58, 49), Color.rgb(27, 40, 49), dp(22)));
        LinearLayout.LayoutParams heroParams = params(-1, -2);
        heroParams.topMargin = dp(18);
        pageContent.addView(hero, heroParams);
        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(heroTop);
        TextView dot = text("●", 10, accent, true);
        heroTop.addView(dot);
        TextView live = text(isAccessibilityEnabled() ? "  ACCESSIBILITY READY" : "  SETUP NEEDED", 10, accent, true);
        live.setLetterSpacing(0.06f);
        heroTop.addView(live);
        statusText = text("Ready when you are.", 22, Color.WHITE, true);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(15);
        hero.addView(statusText, statusParams);
        TextView statusHint = text("Your route only sends taps while Roblox is the active app.", 12, muted, false);
        LinearLayout.LayoutParams hintParams = params(-1, -2);
        hintParams.topMargin = dp(6);
        hero.addView(statusHint, hintParams);

        LinearLayout primaryActions = new LinearLayout(this);
        primaryActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = params(-1, dp(48));
        actionsParams.topMargin = dp(17);
        hero.addView(primaryActions, actionsParams);
        Button startButton = button("Start grinding", accent);
        Button stopButton = button("Stop", Color.rgb(62, 78, 78));
        primaryActions.addView(startButton, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(0, -1, 0.65f);
        stopParams.leftMargin = dp(8);
        primaryActions.addView(stopButton, stopParams);
        startButton.setOnClickListener(v -> startRoute());
        stopButton.setOnClickListener(v -> stopRoute());

        LinearLayout quickStats = new LinearLayout(this);
        quickStats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statsParams = params(-1, -2);
        statsParams.topMargin = dp(12);
        pageContent.addView(quickStats, statsParams);
        LinearLayout honeyCard = miniStat("HONEY EARNED",
                getHoneyEarnedLabel(), honey);
        LinearLayout.LayoutParams statHalf = new LinearLayout.LayoutParams(0, -2, 1);
        quickStats.addView(honeyCard, statHalf);
        LinearLayout bagCard = miniStat("BACKPACK",
                prefs().getString("backpack_status", "Monitoring off"), accent);
        LinearLayout.LayoutParams bagHalf = new LinearLayout.LayoutParams(0, -2, 1);
        bagHalf.leftMargin = dp(10);
        quickStats.addView(bagCard, bagHalf);
        bagStatusText = (TextView) bagCard.getChildAt(1);
        bagStatusText.setTextSize(13);

        LinearLayout routeCard = card(surface, 18);
        LinearLayout.LayoutParams routeParams = params(-1, -2);
        routeParams.topMargin = dp(14);
        pageContent.addView(routeCard, routeParams);
        addSectionTitle(routeCard, "Your tap route", "Screen positions are saved as percentages.");
        routeList = new LinearLayout(this);
        routeList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams routeListParams = params(-1, -2);
        routeListParams.topMargin = dp(10);
        routeCard.addView(routeList, routeListParams);
        Button addAction = button("+ Add tap action", surfaceRaised);
        LinearLayout.LayoutParams addParams = params(-1, dp(44));
        addParams.topMargin = dp(10);
        routeCard.addView(addAction, addParams);
        addAction.setOnClickListener(v -> showAddActionDialog());

        LinearLayout repeatRow = new LinearLayout(this);
        repeatRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams repeatParams = params(-1, dp(52));
        repeatParams.topMargin = dp(8);
        routeCard.addView(repeatRow, repeatParams);
        LinearLayout repeatLabels = new LinearLayout(this);
        repeatLabels.setOrientation(LinearLayout.VERTICAL);
        repeatLabels.addView(text("Repeat until stopped", 13, Color.WHITE, true));
        repeatLabels.addView(text("Unlimited route loops", 11, muted, false));
        repeatRow.addView(repeatLabels, new LinearLayout.LayoutParams(0, -2, 1));
        repeatForeverSwitch = switchControl(
                prefs().getBoolean("repeat_forever", false), accent);
        repeatRow.addView(repeatForeverSwitch);
        loopInput = input("Number of route loops", InputType.TYPE_CLASS_NUMBER, true);
        loopInput.setText(prefs().getString("repeat_count", "1"));
        loopInput.setEnabled(!repeatForeverSwitch.isChecked());
        addInput(routeCard, loopInput);
        repeatForeverSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            loopInput.setEnabled(!checked);
            prefs().edit().putBoolean("repeat_forever", checked).apply();
        });

        TextView setup = text(isAccessibilityEnabled()
                ? "Accessibility is on · automation stays under your control"
                : "First time? Set up Android Accessibility in Settings.", 11, muted, false);
        LinearLayout.LayoutParams setupParams = params(-1, -2);
        setupParams.topMargin = dp(12);
        routeCard.addView(setup, setupParams);
        refreshRoute();
        refreshStatus();
    }

    private void buildQuestPage() {
        addPageHeading("QUESTS & SESSION", "Keep your progress close", "Your notes stay on this device. Nothing is read from your account.");

        LinearLayout questCard = card(surface, 18);
        LinearLayout.LayoutParams questCardParams = params(-1, -2);
        questCardParams.topMargin = dp(18);
        pageContent.addView(questCard, questCardParams);
        addSectionTitle(questCard, "Quest note", "A reminder for what you want to work on.");
        questInput = input("Quest or personal goal", InputType.TYPE_CLASS_TEXT, false);
        questInput.setText(prefs().getString(QUEST_KEY, ""));
        addInput(questCard, questInput);
        Button saveQuest = button("Save quest note", accent);
        LinearLayout.LayoutParams saveQuestParams = params(-1, dp(44));
        saveQuestParams.topMargin = dp(10);
        questCard.addView(saveQuest, saveQuestParams);
        saveQuest.setOnClickListener(v -> saveQuest());
        questText = text(prefs().getString(QUEST_KEY, "No quest note saved yet."), 12, muted, false);
        LinearLayout.LayoutParams questNoteParams = params(-1, -2);
        questNoteParams.topMargin = dp(10);
        questCard.addView(questText, questNoteParams);

        LinearLayout honeyCard = card(surface, 18);
        LinearLayout.LayoutParams honeyCardParams = params(-1, -2);
        honeyCardParams.topMargin = dp(12);
        pageContent.addView(honeyCard, honeyCardParams);
        addSectionTitle(honeyCard, "Honey session", "Enter values when you want to compare a grind.");
        honeyStartInput = input("Starting honey", InputType.TYPE_CLASS_NUMBER, true);
        honeyNowInput = input("Current honey", InputType.TYPE_CLASS_NUMBER, true);
        honeyStartInput.setText(prefs().contains(HONEY_START_KEY)
                ? Long.toString(prefs().getLong(HONEY_START_KEY, 0)) : "");
        honeyNowInput.setText(prefs().contains(HONEY_NOW_KEY)
                ? Long.toString(prefs().getLong(HONEY_NOW_KEY, 0)) : "");
        addInput(honeyCard, honeyStartInput);
        addInput(honeyCard, honeyNowInput);
        honeyDelta = text("Earned this session: " + getHoneyEarnedLabel(), 14, honey, true);
        LinearLayout.LayoutParams earnedParams = params(-1, -2);
        earnedParams.topMargin = dp(10);
        honeyCard.addView(honeyDelta, earnedParams);
        Button saveHoney = button("Update honey total", surfaceRaised);
        LinearLayout.LayoutParams saveHoneyParams = params(-1, dp(44));
        saveHoneyParams.topMargin = dp(10);
        honeyCard.addView(saveHoney, saveHoneyParams);
        saveHoney.setOnClickListener(v -> saveHoney());

        LinearLayout ocrCard = card(surface, 18);
        LinearLayout.LayoutParams ocrParams = params(-1, -2);
        ocrParams.topMargin = dp(12);
        pageContent.addView(ocrCard, ocrParams);
        addSectionTitle(ocrCard, "Screen text", "Optional on-device OCR. The scan stays on your phone.");
        screenText = text(prefs().getString("screen_text", "No scan yet."), 12, muted, false);
        screenText.setMaxLines(8);
        LinearLayout.LayoutParams screenTextParams = params(-1, -2);
        screenTextParams.topMargin = dp(10);
        ocrCard.addView(screenText, screenTextParams);
        Button scanButton = button("Scan screen now", surfaceRaised);
        LinearLayout.LayoutParams scanParams = params(-1, dp(42));
        scanParams.topMargin = dp(10);
        ocrCard.addView(scanButton, scanParams);
        scanButton.setOnClickListener(v -> scanCurrentScreen());

        LinearLayout autoQuestCard = card(surface, 18);
        LinearLayout.LayoutParams autoQuestParams = params(-1, -2);
        autoQuestParams.topMargin = dp(12);
        pageContent.addView(autoQuestCard, autoQuestParams);
        addSectionTitle(autoQuestCard, "Quest buttons", "Only looks for exact Accept or Claim labels.");
        addSwitchRow(autoQuestCard, "Auto-tap quest buttons",
                "Can miss or misread buttons when the game UI changes.",
                prefs().getBoolean("auto_quest_buttons", false), (button, enabled) -> setAutoQuest(enabled));
        autoQuestSwitch = (Switch) ((LinearLayout) autoQuestCard.getChildAt(2)).getChildAt(1);

        pageContent.addView(text("This helper does not read quest objectives or complete them automatically.", 11, muted, false),
                params(-1, -2));
    }

    private void buildSettingsPage() {
        addPageHeading("PREFERENCES", "Tune your setup", "Local controls for route behavior, screen reading, and alerts.");

        LinearLayout accessCard = card(surface, 18);
        LinearLayout.LayoutParams accessParams = params(-1, -2);
        accessParams.topMargin = dp(18);
        pageContent.addView(accessCard, accessParams);
        addSectionTitle(accessCard, "Android access", "Required to send configured taps in Roblox.");
        TextView accessStatus = text(isAccessibilityEnabled()
                ? "Enabled on this device" : "Not enabled yet", 13,
                isAccessibilityEnabled() ? accent : honey, true);
        LinearLayout.LayoutParams accessStatusParams = params(-1, -2);
        accessStatusParams.topMargin = dp(10);
        accessCard.addView(accessStatus, accessStatusParams);
        Button accessibilityButton = button("Open Accessibility settings", surfaceRaised);
        LinearLayout.LayoutParams accessButtonParams = params(-1, dp(44));
        accessButtonParams.topMargin = dp(10);
        accessCard.addView(accessibilityButton, accessButtonParams);
        accessibilityButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        LinearLayout backpackCard = card(surface, 18);
        LinearLayout.LayoutParams backpackParams = params(-1, -2);
        backpackParams.topMargin = dp(12);
        pageContent.addView(backpackCard, backpackParams);
        addSectionTitle(backpackCard, "Backpack fullness", "On-device text scan. Detection is an estimate, not game telemetry.");
        bagStatusText = text(prefs().getString("backpack_status", "Monitoring off"), 13, accent, true);
        LinearLayout.LayoutParams bagStatusParams = params(-1, -2);
        bagStatusParams.topMargin = dp(10);
        backpackCard.addView(bagStatusText, bagStatusParams);
        addSwitchRow(backpackCard, "Monitor while Roblox is open",
                "Checks the visible screen at your chosen interval.",
                prefs().getBoolean("backpack_monitor_enabled", false), (button, enabled) ->
                        setBackpackMonitoring(enabled));
        bagMonitorSwitch = (Switch) ((LinearLayout) backpackCard.getChildAt(3)).getChildAt(1);

        TextView thresholdLabel = text("Fullness threshold", 13, Color.WHITE, true);
        LinearLayout.LayoutParams thresholdLabelParams = params(-1, -2);
        thresholdLabelParams.topMargin = dp(16);
        backpackCard.addView(thresholdLabel, thresholdLabelParams);
        thresholdValue = text(getThreshold() + "%", 12, honey, true);
        LinearLayout.LayoutParams thresholdValueParams = params(-1, -2);
        thresholdValueParams.topMargin = dp(4);
        backpackCard.addView(thresholdValue, thresholdValueParams);
        SeekBar thresholdSeek = new SeekBar(this);
        thresholdSeek.setMax(50);
        thresholdSeek.setProgress(getThreshold() - 50);
        thresholdSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        thresholdSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        backpackCard.addView(thresholdSeek, params(-1, dp(38)));
        thresholdSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int threshold = 50 + progress;
                thresholdValue.setText(threshold + "%");
                if (fromUser) prefs().edit().putInt("backpack_full_threshold", threshold).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        TextView patternsLabel = text("Text patterns that mean “full”", 13, Color.WHITE, true);
        LinearLayout.LayoutParams patternsLabelParams = params(-1, -2);
        patternsLabelParams.topMargin = dp(12);
        backpackCard.addView(patternsLabel, patternsLabelParams);
        TextView patternsHelp = text("One phrase per line. Matching ignores letter case.", 11, muted, false);
        LinearLayout.LayoutParams patternsHelpParams = params(-1, -2);
        patternsHelpParams.topMargin = dp(4);
        backpackCard.addView(patternsHelp, patternsHelpParams);
        bagPatternsInput = input("Bag full\nBackpack full\nHive is full",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, false);
        bagPatternsInput.setSingleLine(false);
        bagPatternsInput.setMinLines(3);
        bagPatternsInput.setGravity(Gravity.TOP | Gravity.START);
        bagPatternsInput.setText(prefs().getString("backpack_full_patterns",
                "bag full\nbackpack full\nhive is full\npack is full"));
        addInput(backpackCard, bagPatternsInput);
        Button savePatterns = button("Save detection settings", accent);
        LinearLayout.LayoutParams savePatternsParams = params(-1, dp(44));
        savePatternsParams.topMargin = dp(10);
        backpackCard.addView(savePatterns, savePatternsParams);
        savePatterns.setOnClickListener(v -> saveBackpackSettings());
        TextView detectorNote = text("The detector looks for your phrases or a readable percentage at/above the threshold. It does not stop or change the route.", 11, muted, false);
        LinearLayout.LayoutParams detectorNoteParams = params(-1, -2);
        detectorNoteParams.topMargin = dp(9);
        backpackCard.addView(detectorNote, detectorNoteParams);

        LinearLayout scanCard = card(surface, 18);
        LinearLayout.LayoutParams scanParams = params(-1, -2);
        scanParams.topMargin = dp(12);
        pageContent.addView(scanCard, scanParams);
        addSectionTitle(scanCard, "Scan frequency", "Choose how often automatic screen checks run.");
        intervalValue = text(getScanInterval() + " seconds", 13, accent, true);
        LinearLayout.LayoutParams intervalValueParams = params(-1, -2);
        intervalValueParams.topMargin = dp(10);
        scanCard.addView(intervalValue, intervalValueParams);
        SeekBar intervalSeek = new SeekBar(this);
        intervalSeek.setMax(55);
        intervalSeek.setProgress(getScanInterval() - 5);
        intervalSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        intervalSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        scanCard.addView(intervalSeek, params(-1, dp(38)));
        intervalSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int seconds = 5 + progress;
                intervalValue.setText(seconds + " seconds");
                if (fromUser) prefs().edit().putInt("screen_scan_interval", seconds).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        addSwitchRow(scanCard, "Auto-tap quest buttons",
                "Only taps a visible, exact Accept or Claim label.",
                prefs().getBoolean("auto_quest_buttons", false), (button, enabled) -> setAutoQuest(enabled));

        TextView privacy = text("Screen text is processed on-device. Screenshot content is not uploaded by this app.", 11, muted, false);
        LinearLayout.LayoutParams privacyParams = params(-1, -2);
        privacyParams.topMargin = dp(16);
        pageContent.addView(privacy, privacyParams);
    }

    private void addPageHeading(String eyebrow, String title, String subtitle) {
        TextView small = text(eyebrow, 10, accent, true);
        small.setLetterSpacing(0.12f);
        pageContent.addView(small);
        TextView heading = text(title, 26, Color.WHITE, true);
        LinearLayout.LayoutParams headingParams = params(-1, -2);
        headingParams.topMargin = dp(6);
        pageContent.addView(heading, headingParams);
        TextView detail = text(subtitle, 13, muted, false);
        LinearLayout.LayoutParams detailParams = params(-1, -2);
        detailParams.topMargin = dp(6);
        pageContent.addView(detail, detailParams);
    }

    private LinearLayout miniStat(String label, String value, int valueColor) {
        LinearLayout stat = card(surface, 16);
        stat.addView(text(label, 9, muted, true));
        TextView valueText = text(value, 16, valueColor, true);
        LinearLayout.LayoutParams valueParams = params(-1, -2);
        valueParams.topMargin = dp(8);
        stat.addView(valueText, valueParams);
        return stat;
    }

    private void addSwitchRow(LinearLayout parent, String title, String subtitle, boolean checked,
                              android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = params(-1, -2);
        rowParams.topMargin = dp(12);
        parent.addView(row, rowParams);
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(title, 13, Color.WHITE, true));
        TextView detail = text(subtitle, 11, muted, false);
        LinearLayout.LayoutParams detailParams = params(-1, -2);
        detailParams.topMargin = dp(3);
        labels.addView(detail, detailParams);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        Switch control = switchControl(checked, accent);
        row.addView(control);
        control.setOnCheckedChangeListener(listener);
    }

    private void showAddActionDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(12), dp(20), 0);
        EditText xInput = input("X position % (0–100)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, true);
        EditText yInput = input("Y position % (0–100)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, true);
        EditText delayInput = input("Wait after tap (ms)", InputType.TYPE_CLASS_NUMBER, true);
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
            routeList.addView(text("No actions yet. Add the taps for your route.", 12, muted, false));
            return;
        }
        for (int i = 0; i < actions.length(); i++) {
            JSONObject action = actions.optJSONObject(i);
            if (action == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(7), dp(6), dp(7));
            row.setBackground(roundRect(surfaceRaised, dp(11)));
            LinearLayout.LayoutParams rowParams = params(-1, -2);
            rowParams.topMargin = dp(5);
            routeList.addView(row, rowParams);
            TextView detail = text(String.format(Locale.US, "%02d   Tap %.0f%%, %.0f%%  ·  %d ms",
                    i + 1, action.optDouble("x"), action.optDouble("y"), action.optLong("delay")),
                    12, Color.WHITE, false);
            row.addView(detail, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = button("×", surfaceRaised);
            row.addView(remove, params(dp(40), dp(38)));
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
        boolean repeatForever = repeatForeverSwitch != null && repeatForeverSwitch.isChecked();
        int repeats = -1;
        if (!repeatForever) {
            try {
                repeats = Integer.parseInt(loopInput == null
                        ? prefs().getString("repeat_count", "1") : loopInput.getText().toString());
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
        if (!repeatForever) prefs().edit().putString("repeat_count", Integer.toString(repeats)).apply();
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

    private void setAutoQuest(boolean enabled) {
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        prefs().edit().putBoolean("auto_quest_buttons", enabled).apply();
        if (service == null) {
            if (enabled) {
                toast("Enable Accessibility to start quest button checks.");
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
            return;
        }
        service.setQuestAutomationEnabled(enabled);
    }

    private void setBackpackMonitoring(boolean enabled) {
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        prefs().edit().putBoolean("backpack_monitor_enabled", enabled).apply();
        if (service == null) {
            if (enabled) {
                toast("Enable Accessibility to start backpack monitoring.");
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
            return;
        }
        service.setBackpackMonitoringEnabled(enabled);
    }

    private void saveBackpackSettings() {
        String patterns = bagPatternsInput.getText().toString().trim();
        if (patterns.isEmpty()) {
            toast("Add at least one phrase pattern.");
            return;
        }
        prefs().edit().putString("backpack_full_patterns", patterns).apply();
        toast("Backpack detection settings saved.");
    }

    private void scanCurrentScreen() {
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (service == null) {
            toast("Enable the Accessibility service before scanning.");
            return;
        }
        screenText.setText("Scanning this screen…");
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
        try {
            long start = Long.parseLong(honeyStartInput.getText().toString().trim());
            long now = Long.parseLong(honeyNowInput.getText().toString().trim());
            if (start < 0 || now < 0) throw new NumberFormatException();
            prefs().edit().putLong(HONEY_START_KEY, start).putLong(HONEY_NOW_KEY, now).apply();
            honeyDelta.setText("Earned this session: " + getHoneyEarnedLabel());
            toast("Honey session updated.");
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
        questText.setText(quest);
        toast("Quest note saved.");
    }

    private void refreshStatus() {
        if (statusText == null) return;
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        String saved = prefs().getString("macro_status", "");
        if (!isAccessibilityEnabled()) {
            statusText.setText("Android access needs setup");
        } else if (service == null) {
            statusText.setText("Ready · service reconnecting");
        } else if (!saved.isEmpty()) {
            statusText.setText(saved);
        } else {
            statusText.setText(service.isRouteRunning() ? "Route running" : "Ready when you are.");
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

    private String getHoneyEarnedLabel() {
        if (!prefs().contains(HONEY_START_KEY) || !prefs().contains(HONEY_NOW_KEY)) return "Not tracked";
        long earned = prefs().getLong(HONEY_NOW_KEY, 0) - prefs().getLong(HONEY_START_KEY, 0);
        return String.format(Locale.US, "%,d", earned);
    }

    private int getThreshold() {
        return Math.max(50, Math.min(100, prefs().getInt("backpack_full_threshold", 95)));
    }

    private int getScanInterval() {
        return Math.max(5, Math.min(60, prefs().getInt("screen_scan_interval", 12)));
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private LinearLayout card(int color, int radius) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        view.setBackground(roundRect(color, dp(radius)));
        return view;
    }

    private void addSectionTitle(LinearLayout parent, String title, String subtitle) {
        parent.addView(text(title, 16, Color.WHITE, true));
        TextView detail = text(subtitle, 12, muted, false);
        LinearLayout.LayoutParams detailParams = params(-1, -2);
        detailParams.topMargin = dp(4);
        parent.addView(detail, detailParams);
    }

    private void addInput(LinearLayout parent, EditText editText) {
        int height = editText.getMinLines() > 1 ? dp(104) : dp(46);
        LinearLayout.LayoutParams inputParams = params(-1, height);
        inputParams.topMargin = dp(7);
        parent.addView(editText, inputParams);
    }

    private EditText input(String hint, int inputType, boolean singleLine) {
        EditText editText = new EditText(this);
        editText.setSingleLine(singleLine);
        editText.setTextSize(13);
        editText.setTextColor(Color.WHITE);
        editText.setHintTextColor(muted);
        editText.setHint(hint);
        editText.setInputType(inputType);
        editText.setPadding(dp(12), dp(8), dp(12), dp(8));
        editText.setBackground(roundRect(surfaceRaised, dp(11)));
        return editText;
    }

    private Switch switchControl(boolean checked, int tint) {
        Switch control = new Switch(this);
        control.setChecked(checked);
        control.setShowText(false);
        control.setThumbTintList(android.content.res.ColorStateList.valueOf(tint));
        control.setTrackTintList(android.content.res.ColorStateList.valueOf(Color.rgb(69, 87, 87)));
        return control;
    }

    private Button button(String label, int color) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(13);
        button.setTextColor(color == accent ? Color.rgb(11, 33, 25) : Color.WHITE);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackground(roundRect(color, dp(12)));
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

    private GradientDrawable gradient(int startColor, int endColor, int radius) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{startColor, endColor});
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
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (selectedPage == PAGE_GRIND && bagStatusText != null) {
            bagStatusText.setText(prefs().getString("backpack_status", "Monitoring off"));
        }
        BeeMacroAccessibilityService service = BeeMacroAccessibilityService.getInstance();
        if (autoQuestSwitch != null && service != null) {
            autoQuestSwitch.setChecked(service.isQuestAutomationEnabled());
        }
        if (bagMonitorSwitch != null && service != null) {
            bagMonitorSwitch.setChecked(service.isBackpackMonitoringEnabled());
        }
    }
}
