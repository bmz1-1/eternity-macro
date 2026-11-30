package app.eternitymacro;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class BeeMacroAccessibilityService extends AccessibilityService {
    private static final String PREFS = "macro_settings";
    private static final String ROBLOX_PACKAGE = "com.roblox.client";
    private static final String DEFAULT_BACKPACK_PATTERNS =
            "bag full\nbackpack full\nhive is full\npack is full";
    private static final long QUEST_ACTION_COOLDOWN_MS = 15000;
    private static BeeMacroAccessibilityService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable questScanRunnable = this::scanAutomation;
    private final Runnable routeStepRunnable = this::executeNext;
    private boolean running;
    private boolean repeatForever;
    private boolean questAutomationEnabled;
    private boolean backpackMonitoringEnabled;
    private boolean questScanInProgress;
    private int routeIndex;
    private int loopsRemaining;
    private long routeReadyAtMillis;
    private long lastQuestActionAt;

    public static BeeMacroAccessibilityService getInstance() {
        return instance;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        questAutomationEnabled = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean("auto_quest_buttons", false);
        backpackMonitoringEnabled = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean("backpack_monitor_enabled", false);
        setStatus(questAutomationEnabled
                ? "Auto quest buttons enabled" : "Ready · route stopped");
        if (isScreenMonitoringEnabled()) handler.post(questScanRunnable);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
        setQuestAutomationEnabled(false);
        setBackpackMonitoringEnabled(false);
        stopRoute("Interrupted by Android");
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        questAutomationEnabled = false;
        backpackMonitoringEnabled = false;
        stopRoute("Service disconnected");
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public void startRoute(int repeatCount) {
        JSONArray route = readRoute();
        if (route.length() == 0) {
            setStatus("Add at least one tap action");
            return;
        }
        for (int i = 0; i < route.length(); i++) {
            JSONObject action = route.optJSONObject(i);
            if (action == null || action.optDouble("x", -1) < 0 || action.optDouble("x", -1) > 100
                    || action.optDouble("y", -1) < 0 || action.optDouble("y", -1) > 100
                    || action.optLong("delay", -1) < 100 || action.optLong("delay", -1) > 60000) {
                setStatus("Invalid route values");
                return;
            }
        }
        if (repeatCount != -1 && (repeatCount < 1 || repeatCount > 1000)) {
            setStatus("Repeat count must be between 1 and 1000");
            return;
        }
        handler.removeCallbacks(routeStepRunnable);
        running = true;
        routeIndex = 0;
        repeatForever = repeatCount == -1;
        loopsRemaining = repeatForever ? 0 : repeatCount;
        routeReadyAtMillis = 0;
        setStatus("Waiting for Roblox");
        executeNext();
    }

    public void stopRoute(String message) {
        running = false;
        handler.removeCallbacks(routeStepRunnable);
        setStatus(message);
    }

    public boolean isRouteRunning() {
        return running;
    }

    public void setQuestAutomationEnabled(boolean enabled) {
        questAutomationEnabled = enabled;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("auto_quest_buttons", enabled).apply();
        handler.removeCallbacks(questScanRunnable);
        if (enabled || backpackMonitoringEnabled) {
            if (enabled) {
                lastQuestActionAt = 0;
                setStatus("Auto quest buttons enabled");
            }
            handler.post(questScanRunnable);
        } else if (!running) {
            setStatus("Ready · route stopped");
        }
    }

    public void setBackpackMonitoringEnabled(boolean enabled) {
        backpackMonitoringEnabled = enabled;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("backpack_monitor_enabled", enabled).apply();
        handler.removeCallbacks(questScanRunnable);
        if (enabled || questAutomationEnabled) {
            if (enabled) {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("backpack_status", "Waiting for Roblox screen").apply();
            }
            handler.post(questScanRunnable);
        } else {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString("backpack_status", "Monitoring off").apply();
        }
    }

    public boolean isBackpackMonitoringEnabled() {
        return backpackMonitoringEnabled;
    }

    public boolean isQuestAutomationEnabled() {
        return questAutomationEnabled;
    }

    private boolean isScreenMonitoringEnabled() {
        return questAutomationEnabled || backpackMonitoringEnabled;
    }

    private long scanIntervalMillis() {
        int seconds = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getInt("screen_scan_interval", 12);
        return Math.max(5, Math.min(60, seconds)) * 1000L;
    }

    private void scanAutomation() {
        if (!isScreenMonitoringEnabled() || questScanInProgress) return;
        if (!isRobloxForeground()) {
            handler.postDelayed(questScanRunnable, scanIntervalMillis());
            return;
        }
        if (questAutomationEnabled
                && System.currentTimeMillis() - lastQuestActionAt < QUEST_ACTION_COOLDOWN_MS) {
            handler.postDelayed(questScanRunnable, scanIntervalMillis());
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (questAutomationEnabled) {
                setStatus("Auto quest buttons need Android 11+");
                setQuestAutomationEnabled(false);
            }
            if (backpackMonitoringEnabled) {
                setBackpackMonitoringEnabled(false);
            }
            return;
        }

        questScanInProgress = true;
        handler.removeCallbacks(routeStepRunnable);
        takeScreenshot(Display.DEFAULT_DISPLAY, command -> handler.post(command),
                new TakeScreenshotCallback() {
                    @Override
                    public void onSuccess(ScreenshotResult result) {
                        Bitmap bitmap = copyScreenshot(result);
                        if (bitmap == null) {
                            finishQuestScan("Screen capture unavailable");
                            return;
                        }
                        recognizeAutomationScreen(bitmap);
                    }

                    @Override
                    public void onFailure(int errorCode) {
                        android.util.Log.w("EternityMacro",
                                "Automation screen capture failed with code " + errorCode);
                        finishQuestScan("Screen scan failed");
                    }
                });
    }

    private void recognizeAutomationScreen(Bitmap bitmap) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(result -> {
                    if (!isRobloxForeground()) {
                        finishQuestScan("Roblox is not active");
                        return;
                    }
                    updateBackpackStatus(result.getText());
                    if (!questAutomationEnabled) {
                        finishQuestScan("Backpack screen check complete");
                        return;
                    }
                    Rect target = null;
                    int bestPriority = Integer.MAX_VALUE;
                    for (com.google.mlkit.vision.text.Text.TextBlock block : result.getTextBlocks()) {
                        String label = block.getText().trim().replaceAll("\\s+", " ")
                                .toLowerCase(java.util.Locale.ROOT);
                        int priority = questButtonPriority(label);
                        if (priority < bestPriority && block.getBoundingBox() != null) {
                            bestPriority = priority;
                            target = block.getBoundingBox();
                        }
                    }
                    if (target == null) {
                        finishQuestScan("Screen check complete");
                        return;
                    }
                    tapQuestButton(bitmap, target);
                })
                .addOnFailureListener(error -> {
                    android.util.Log.e("EternityMacro", "Automation OCR failed", error);
                    finishQuestScan("Screen text scan failed");
                })
                .addOnCompleteListener(task -> {
                    bitmap.recycle();
                    recognizer.close();
                });
    }

    private void updateBackpackStatus(String recognizedText) {
        if (!backpackMonitoringEnabled) return;
        String normalized = recognizedText.toLowerCase(java.util.Locale.ROOT);
        String patterns = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString("backpack_full_patterns", DEFAULT_BACKPACK_PATTERNS);
        for (String pattern : patterns.split("[\\n,;]")) {
            String phrase = pattern.trim().toLowerCase(java.util.Locale.ROOT);
            if (!phrase.isEmpty() && normalized.contains(phrase)) {
                saveBackpackStatus("Likely full · matched \"" + pattern.trim() + "\"");
                return;
            }
        }
        java.util.regex.Matcher percentage = java.util.regex.Pattern
                .compile("(\\d{1,3})\\s*%").matcher(normalized);
        int threshold = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getInt("backpack_full_threshold", 95);
        threshold = Math.max(50, Math.min(100, threshold));
        while (percentage.find()) {
            int amount = Integer.parseInt(percentage.group(1));
            if (amount >= threshold && amount <= 100) {
                saveBackpackStatus("Likely full · OCR saw " + amount + "%");
                return;
            }
        }
        saveBackpackStatus("No fullness signal in latest scan");
    }

    private void saveBackpackStatus(String status) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("backpack_status", status).apply();
    }

    /*
     * Quest detection uses exact visible labels to avoid treating quest
     * descriptions as buttons.
     */
    private int questButtonPriority(String label) {
        switch (label) {
            case "claim reward":
            case "claim":
                return 0;
            case "accept quest":
            case "accept":
                return 1;
            default:
                return Integer.MAX_VALUE;
        }
    }

    public void analyzeCurrentScreen(ScreenAnalysisCallback callback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            callback.onFailure("Screen reading requires Android 11 or newer.");
            return;
        }

        takeScreenshot(Display.DEFAULT_DISPLAY, command -> handler.post(command),
                new TakeScreenshotCallback() {
                    @Override
                    public void onSuccess(ScreenshotResult result) {
                        Bitmap bitmap = copyScreenshot(result);
                        if (bitmap == null) {
                            callback.onFailure("Could not read the captured screen.");
                            return;
                        }
                        recognizeText(bitmap, callback);
                    }

                    @Override
                    public void onFailure(int errorCode) {
                        android.util.Log.w("EternityMacro",
                                "Screen capture failed with code " + errorCode);
                        callback.onFailure("Screen capture failed (code " + errorCode + ").");
                    }
                });
    }

    private Bitmap copyScreenshot(ScreenshotResult result) {
        HardwareBuffer buffer = result.getHardwareBuffer();
        if (buffer == null) return null;
        Bitmap hardwareBitmap = null;
        try {
            hardwareBitmap = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
            return hardwareBitmap == null ? null : hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false);
        } finally {
            buffer.close();
            if (hardwareBitmap != null) hardwareBitmap.recycle();
        }
    }

    private void recognizeText(Bitmap bitmap, ScreenAnalysisCallback callback) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(result -> {
                    StringBuilder text = new StringBuilder();
                    for (com.google.mlkit.vision.text.Text.TextBlock block : result.getTextBlocks()) {
                        if (text.length() > 0) text.append('\n');
                        text.append(block.getText());
                    }
                    callback.onSuccess(text.toString());
                })
                .addOnFailureListener(error -> {
                    android.util.Log.e("EternityMacro", "On-device text recognition failed", error);
                    callback.onFailure("Could not recognize text on this screen.");
                })
                .addOnCompleteListener(task -> {
                    bitmap.recycle();
                    recognizer.close();
                });
    }

    public interface ScreenAnalysisCallback {
        void onSuccess(String recognizedText);
        void onFailure(String message);
    }

    private void tapQuestButton(Bitmap bitmap, Rect bounds) {
        if (!questAutomationEnabled || !isRobloxForeground()) {
            finishQuestScan("Roblox is not active");
            return;
        }
        float scaleX = getResources().getDisplayMetrics().widthPixels / (float) bitmap.getWidth();
        float scaleY = getResources().getDisplayMetrics().heightPixels / (float) bitmap.getHeight();
        float x = Math.max(1, Math.min(getResources().getDisplayMetrics().widthPixels - 1,
                bounds.centerX() * scaleX));
        float y = Math.max(1, Math.min(getResources().getDisplayMetrics().heightPixels - 1,
                bounds.centerY() * scaleY));
        Path path = new Path();
        path.moveTo(x, y);
        boolean accepted = dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 60))
                .build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gesture) {
                lastQuestActionAt = System.currentTimeMillis();
                finishQuestScan("Auto quest tapped a visible Accept/Claim label");
            }

            @Override
            public void onCancelled(GestureDescription gesture) {
                finishQuestScan("Auto quest tap cancelled");
            }
        }, handler);
        if (!accepted) finishQuestScan("Android rejected the auto quest tap");
    }

    private void finishQuestScan(String status) {
        questScanInProgress = false;
        setStatus(status);
        if (running) {
            long remainingDelay = Math.max(0, routeReadyAtMillis - System.currentTimeMillis());
            scheduleRouteStep(remainingDelay);
        }
        if (isScreenMonitoringEnabled()) {
            handler.postDelayed(questScanRunnable, scanIntervalMillis());
        }
    }

    private boolean isRobloxForeground() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        return root != null && root.getPackageName() != null
                && ROBLOX_PACKAGE.equals(root.getPackageName().toString());
    }

    private void executeNext() {
        if (!running) return;
        if (questScanInProgress) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        String activePackage = root != null && root.getPackageName() != null
                ? root.getPackageName().toString() : "";
        if (!ROBLOX_PACKAGE.equals(activePackage)) {
            setStatus("Waiting for Roblox");
            scheduleRouteStep(700);
            return;
        }

        JSONArray route = readRoute();
        if (route.length() == 0) {
            stopRoute("Route is empty");
            return;
        }
        if (routeIndex >= route.length()) {
            routeIndex = 0;
            if (!repeatForever) loopsRemaining--;
            if (!repeatForever && loopsRemaining <= 0) {
                stopRoute("Route complete");
                return;
            }
        }

        root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null
                || !ROBLOX_PACKAGE.equals(root.getPackageName().toString())) {
            setStatus("Waiting for Roblox");
            scheduleRouteStep(700);
            return;
        }
        JSONObject action = route.optJSONObject(routeIndex);
        if (action == null) {
            stopRoute("Invalid route action");
            return;
        }
        routeIndex++;

        double xPercent = action.optDouble("x", -1);
        double yPercent = action.optDouble("y", -1);
        long delay = action.optLong("delay", -1);
        if (xPercent < 0 || xPercent > 100 || yPercent < 0 || yPercent > 100
                || delay < 100 || delay > 60000) {
            stopRoute("Invalid route values");
            return;
        }

        float x = Math.max(1, Math.min(getResources().getDisplayMetrics().widthPixels - 1,
                (float) (getResources().getDisplayMetrics().widthPixels * xPercent / 100.0)));
        float y = Math.max(1, Math.min(getResources().getDisplayMetrics().heightPixels - 1,
                (float) (getResources().getDisplayMetrics().heightPixels * yPercent / 100.0)));
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 60))
                .build();
        boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription completedGesture) {
                if (running) {
                    setStatus("Route running");
                    scheduleRouteStep(delay);
                }
            }

            @Override
            public void onCancelled(GestureDescription cancelledGesture) {
                if (running) stopRoute("Tap cancelled by Android");
            }
        }, handler);
        if (!accepted) stopRoute("Android rejected the tap");
    }

    private JSONArray readRoute() {
        try {
            return new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString("route", "[]"));
        } catch (JSONException e) {
            android.util.Log.e("EternityMacro", "Saved tap route is invalid JSON", e);
            return new JSONArray();
        }
    }

    private void scheduleRouteStep(long delayMillis) {
        routeReadyAtMillis = System.currentTimeMillis() + delayMillis;
        handler.removeCallbacks(routeStepRunnable);
        handler.postDelayed(routeStepRunnable, delayMillis);
    }

    private void setStatus(String status) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("macro_status", status).apply();
    }
}
