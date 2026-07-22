package com.example.customapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

import com.example.customapp.AirRemoteLibrary.CodeSet;
import com.example.customapp.AirRemoteLibrary.Command;

public class MainActivity extends Activity {
    static final String EXTRA_OPEN_CODE_SET_PICKER = "open_code_set_picker";
    static final String PREFS = "air_remote";
    static final String KEY_CODE_SET = "code_set_index";
    static final String KEY_CODE_SET_NAME = "code_set_name";
    static final String KEY_TEMPERATURE = "temperature";
    static final String KEY_FAN = "fan_level";
    static final String KEY_MODE = "mode_index";
    static final String KEY_POWER = "power_on";
    static final String KEY_VERTICAL_SWING = "vertical_swing";
    private static final int NO_CODE_SET = -1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private CodeSet[] codeSets;

    private ConsumerIrManager irManager;
    private SharedPreferences preferences;
    private TextView modeText;
    private TextView tempText;
    private TextView fanText;
    private TextView swingText;
    private TextView codeSetText;
    private TextView statusText;

    private int temperature = 26;
    private int fanLevel = 1;
    private int modeIndex = 0;
    private int savedCodeSet = NO_CODE_SET;
    private int scanningIndex = 0;
    private int lastTransmittedIndex = NO_CODE_SET;
    private Command scanningCommand;
    private boolean scanning = false;
    private boolean powerOn = true;
    private boolean verticalSwing = true;
    private boolean horizontalSwing = false;

    private final String[] modes = {"制冷", "制热", "除湿", "送风", "自动"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        irManager = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        codeSets = loadCodeLibrary();
        savedCodeSet = findCodeSet(preferences.getString(KEY_CODE_SET_NAME, null));
        loadState();
        if (savedCodeSet >= codeSets.length) {
            savedCodeSet = NO_CODE_SET;
            preferences.edit().remove(KEY_CODE_SET).apply();
        }

        setContentView(createRemoteView());
        updateDisplay();
        updateStatus(initialHardwareStatus());
        if (getIntent().getBooleanExtra(EXTRA_OPEN_CODE_SET_PICKER, false)) {
            codeSetText.post(this::showCodeSetPicker);
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra(EXTRA_OPEN_CODE_SET_PICKER, false)) {
            showCodeSetPicker();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (preferences != null && modeText != null) {
            savedCodeSet = findCodeSet(preferences.getString(KEY_CODE_SET_NAME, null));
            loadState();
            updateDisplay();
        }
    }

    @Override
    protected void onDestroy() {
        stopScan(false);
        super.onDestroy();
    }

    private View createRemoteView() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.rgb(17, 24, 39));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.setGravity(Gravity.CENTER);
        scrollView.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int availableWidth = getResources().getDisplayMetrics().widthPixels - dp(36);
        int contentWidth = Math.min(dp(440), availableWidth);
        root.addView(content, new LinearLayout.LayoutParams(contentWidth, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("空调万能遥控器");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        content.addView(title, matchWrap());

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setPadding(dp(18), dp(12), dp(18), dp(12));
        screen.setBackground(rounded(Color.rgb(202, 214, 197), dp(8), 0, 0));
        LinearLayout.LayoutParams screenParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(176));
        screenParams.setMargins(0, dp(18), 0, dp(14));
        content.addView(screen, screenParams);

        LinearLayout topLine = new LinearLayout(this);
        topLine.setGravity(Gravity.CENTER_VERTICAL);
        topLine.setOrientation(LinearLayout.HORIZONTAL);
        screen.addView(topLine, matchWrap());

        modeText = lcdLabel("制冷", 18, true);
        topLine.addView(modeText, weightWrap(1));

        fanText = lcdLabel("风量 1", 15, false);
        fanText.setGravity(Gravity.END);
        topLine.addView(fanText, weightWrap(1));

        tempText = lcdLabel("26°C", 54, true);
        tempText.setGravity(Gravity.CENTER);
        screen.addView(tempText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        swingText = lcdLabel("上下风  左右停", 15, false);
        swingText.setGravity(Gravity.CENTER);
        screen.addView(swingText, matchWrap());

        codeSetText = lcdLabel("未配对", 13, false);
        codeSetText.setGravity(Gravity.CENTER);
        codeSetText.setOnClickListener(view -> showCodeSetPicker());
        screen.addView(codeSetText, matchWrap());

        statusText = new TextView(this);
        statusText.setTextColor(Color.rgb(229, 231, 235));
        statusText.setTextSize(14);
        statusText.setGravity(Gravity.CENTER);
        statusText.setMinHeight(dp(48));
        statusText.setPadding(0, 0, 0, dp(4));
        statusText.setContentDescription("短按发送，长按任一功能键扫频，松手保存");
        content.addView(statusText, matchWrap());

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        grid.setRowCount(2);
        content.addView(grid, matchWrap());

        addRemoteButton(grid, "制冷", () -> quickPreset(Command.QUICK_COOL), Command.QUICK_COOL, false);
        addRemoteButton(grid, "开/关", this::togglePower, Command.POWER, true);
        addRemoteButton(grid, "制热", () -> quickPreset(Command.QUICK_HEAT), Command.QUICK_HEAT, false);
        addRemoteButton(grid, "模式", this::changeMode, Command.MODE, false);
        addRemoteButton(grid, "风量", this::changeFan, Command.FAN, false);
        addRemoteButton(grid, "上下摆风", this::toggleVerticalSwing, Command.VERTICAL_SWING, false);

        return scrollView;
    }

    private void showCodeSetPicker() {
        if (codeSets.length == 0) {
            updateStatus("没有可用红外码组");
            return;
        }
        String[] names = new String[codeSets.length];
        for (int i = 0; i < codeSets.length; i++) {
            names[i] = codeSets[i].name;
        }
        new AlertDialog.Builder(this)
                .setTitle(String.format(Locale.CHINA, "红外码库（%d 个码组）", codeSets.length))
                .setItems(names, (dialog, which) -> selectCodeSet(which))
                .setNegativeButton("取消", null)
                .show();
    }

    private void selectCodeSet(int index) {
        savedCodeSet = index;
        preferences.edit()
                .putInt(KEY_CODE_SET, index)
                .putString(KEY_CODE_SET_NAME, codeSets[index].name)
                .apply();
        updateDisplay();
        updateStatus("已选择码组：" + codeSets[index].name);
    }

    private void addRemoteButton(GridLayout grid, String text, Runnable action, Command command, boolean powerButton) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(powerButton ? 18 : 16);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, powerButton ? Typeface.BOLD : Typeface.NORMAL);
        button.setBackground(rounded(
                powerButton ? Color.rgb(220, 38, 38) : Color.rgb(55, 65, 81),
                dp(14),
                Color.rgb(75, 85, 99),
                dp(1)
        ));
        button.setOnClickListener(view -> action.run());
        button.setOnLongClickListener(view -> {
            startScan(command);
            return true;
        });
        button.setOnTouchListener((view, event) -> {
            if ((event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) && scanning) {
                stopScan(true);
                return true;
            }
            return false;
        });

        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.height = dp(72);
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        params.setMargins(dp(6), dp(6), dp(6), dp(6));
        grid.addView(button, params);
    }

    private void startScan(Command command) {
        if (!canTransmit()) {
            updateStatus("当前手机没有红外发射器，无法发射扫频信号");
            return;
        }
        if (codeSets.length == 0) {
            updateStatus("没有可用的已验证红外码组");
            return;
        }
        scanning = true;
        scanningCommand = command;
        scanningIndex = 0;
        lastTransmittedIndex = NO_CODE_SET;
        updateStatus("正在扫描“" + command.label + "”：空调响应后松手保存");
        handler.post(scanStep);
    }

    private final Runnable scanStep = new Runnable() {
        @Override
        public void run() {
            if (!scanning) {
                return;
            }
            for (int attempts = 0; attempts < codeSets.length; attempts++) {
                int currentIndex = scanningIndex;
                CodeSet codeSet = codeSets[currentIndex];
                scanningIndex = (scanningIndex + 1) % codeSets.length;
                if (!codeSet.has(scanningCommand) || !transmit(codeSet, scanningCommand)) {
                    continue;
                }
                lastTransmittedIndex = currentIndex;
                codeSetText.setText(String.format(Locale.CHINA, "%03d/%03d  %s", currentIndex + 1, codeSets.length, codeSet.name));
                statusText.setText(String.format(Locale.CHINA, "扫描%s：%s", scanningCommand.label, codeSet.name));
                handler.postDelayed(this, 850);
                return;
            }
            scanning = false;
            updateStatus("码库中没有手机可发送的“" + scanningCommand.label + "”信号");
        }
    };

    private void stopScan(boolean save) {
        handler.removeCallbacks(scanStep);
        if (save && scanning && lastTransmittedIndex != NO_CODE_SET) {
            savedCodeSet = lastTransmittedIndex;
            preferences.edit()
                    .putInt(KEY_CODE_SET, savedCodeSet)
                    .putString(KEY_CODE_SET_NAME, codeSets[savedCodeSet].name)
                    .apply();
            updateStatus("已保存码组：" + codeSets[savedCodeSet].name);
            updateDisplay();
        }
        scanning = false;
        scanningCommand = null;
    }

    private int findCodeSet(String name) {
        if (name == null) {
            return NO_CODE_SET;
        }
        for (int i = 0; i < codeSets.length; i++) {
            if (name.equals(codeSets[i].name)) {
                return i;
            }
        }
        return NO_CODE_SET;
    }

    private void quickPreset(Command command) {
        powerOn = true;
        if (command == Command.QUICK_COOL) {
            modeIndex = 0;
            temperature = 16;
            fanLevel = 4;
        } else {
            modeIndex = 1;
            temperature = 30;
            fanLevel = 4;
        }
        send(command);
        updateDisplay();
    }

    private void changeMode() {
        modeIndex = (modeIndex + 1) % modes.length;
        send(Command.MODE);
        updateDisplay();
    }

    private void togglePower() {
        powerOn = !powerOn;
        send(Command.POWER);
        updateDisplay();
    }

    private void changeFan() {
        fanLevel = fanLevel % 4 + 1;
        send(Command.FAN);
        updateDisplay();
    }

    private void temperatureUp() {
        if (temperature < 30) {
            temperature++;
        }
        send(Command.TEMP_UP);
        updateDisplay();
    }

    private void temperatureDown() {
        if (temperature > 16) {
            temperature--;
        }
        send(Command.TEMP_DOWN);
        updateDisplay();
    }

    private void toggleVerticalSwing() {
        verticalSwing = !verticalSwing;
        send(Command.VERTICAL_SWING);
        updateDisplay();
    }

    private void toggleHorizontalSwing() {
        horizontalSwing = !horizontalSwing;
        send(Command.HORIZONTAL_SWING);
        updateDisplay();
    }

    private void send(Command command) {
        if (savedCodeSet == NO_CODE_SET) {
            updateStatus("请长按开关扫频配对，空调响应后松开保存");
            return;
        }
        if (!canTransmit()) {
            updateStatus("当前手机没有红外发射器，无法发射信号");
            return;
        }
        CodeSet codeSet = codeSets[savedCodeSet];
        if (transmit(codeSet, command)) {
            updateStatus("已发送：" + command.label + "  " + codeSet.name);
        } else {
            updateStatus("当前码组缺少“" + command.label + "”信号");
        }
    }

    private boolean transmit(CodeSet codeSet, Command command) {
        return AirRemoteLibrary.transmit(this, codeSet, command);
    }

    private boolean canTransmit() {
        return irManager != null && irManager.hasIrEmitter();
    }

    private String initialHardwareStatus() {
        if (!canTransmit()) {
            return "当前手机没有红外发射器，可先查看界面，实机需红外手机";
        }
        return savedCodeSet == NO_CODE_SET
                ? String.format(Locale.CHINA, "长按任一功能键扫频，共 %d 个码组", codeSets.length)
                : "已配对：" + codeSets[savedCodeSet].name;
    }

    private void updateDisplay() {
        modeText.setText(powerOn ? modes[modeIndex] : "关机");
        tempText.setText(String.format(Locale.CHINA, "%d°C", temperature));
        fanText.setText(String.format(Locale.CHINA, "风量 %d", fanLevel));
        swingText.setText((verticalSwing ? "上下风" : "上下停") + "  " + (horizontalSwing ? "左右风" : "左右停"));
        codeSetText.setText(savedCodeSet == NO_CODE_SET ? "未配对" : codeSets[savedCodeSet].name);
        persistState();
        AirRemoteWidget.updateAll(this);
    }

    private void loadState() {
        temperature = preferences.getInt(KEY_TEMPERATURE, 26);
        fanLevel = preferences.getInt(KEY_FAN, 1);
        modeIndex = preferences.getInt(KEY_MODE, 0);
        powerOn = preferences.getBoolean(KEY_POWER, true);
        verticalSwing = preferences.getBoolean(KEY_VERTICAL_SWING, true);
    }

    private void persistState() {
        preferences.edit()
                .putInt(KEY_TEMPERATURE, temperature)
                .putInt(KEY_FAN, fanLevel)
                .putInt(KEY_MODE, modeIndex)
                .putBoolean(KEY_POWER, powerOn)
                .putBoolean(KEY_VERTICAL_SWING, verticalSwing)
                .apply();
    }

    private void updateStatus(String text) {
        statusText.setText(text);
    }

    private TextView lcdLabel(String text, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(Color.rgb(26, 46, 31));
        view.setTextSize(size);
        view.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weightWrap(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    private GradientDrawable rounded(int color, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) {
            drawable.setStroke(strokeWidth, strokeColor);
        }
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private CodeSet[] loadCodeLibrary() {
        return AirRemoteLibrary.load(this).toArray(new CodeSet[0]);
    }
}
