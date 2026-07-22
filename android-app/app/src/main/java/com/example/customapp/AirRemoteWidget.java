package com.example.customapp;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.util.List;

public class AirRemoteWidget extends AppWidgetProvider {
    private static final String ACTION_PREFIX = "com.example.customapp.widget.";
    private static final String ACTION_OPEN = ACTION_PREFIX + "OPEN";
    private static final String ACTION_POWER = ACTION_PREFIX + "POWER";
    private static final String ACTION_COOL = ACTION_PREFIX + "COOL";
    private static final String ACTION_HEAT = ACTION_PREFIX + "HEAT";
    private static final String ACTION_MODE = ACTION_PREFIX + "MODE";
    private static final String ACTION_FAN = ACTION_PREFIX + "FAN";
    private static final String ACTION_SWING = ACTION_PREFIX + "SWING";
    private static final String ACTION_SCAN = ACTION_PREFIX + "SCAN";
    private static final String ACTION_SAVE = ACTION_PREFIX + "SAVE";
    private static final String KEY_SCAN_MODE = "widget_scan_mode";
    private static final String KEY_SCAN_INDEX = "widget_scan_index";
    private static final String KEY_SCAN_CANDIDATE = "widget_scan_candidate";
    private static final String KEY_WIDGET_STATUS = "widget_status";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            manager.updateAppWidget(appWidgetId, createViews(context));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (action == null || !action.startsWith(ACTION_PREFIX) || ACTION_OPEN.equals(action)) {
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        if (ACTION_SCAN.equals(action)) {
            boolean scanMode = !prefs.getBoolean(KEY_SCAN_MODE, false);
            prefs.edit().putBoolean(KEY_SCAN_MODE, scanMode)
                    .putInt(KEY_SCAN_INDEX, 0)
                    .putInt(KEY_SCAN_CANDIDATE, -1)
                    .putString(KEY_WIDGET_STATUS, scanMode ? "扫频模式：点击一个功能逐个测试" : "遥控模式")
                    .apply();
            updateAll(context);
            return;
        }
        if (ACTION_SAVE.equals(action)) {
            saveCandidate(context, prefs);
            updateAll(context);
            return;
        }

        AirRemoteLibrary.Command command = commandFor(action);
        if (command == null) {
            return;
        }
        if (prefs.getBoolean(KEY_SCAN_MODE, false)) {
            scanNext(context, prefs, command);
        } else {
            updateState(prefs, command);
            sendSaved(context, prefs, command);
        }
        updateAll(context);
    }

    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName provider = new ComponentName(context, AirRemoteWidget.class);
        manager.updateAppWidget(provider, createViews(context));
    }

    private static RemoteViews createViews(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.air_remote_widget);
        boolean powerOn = prefs.getBoolean(MainActivity.KEY_POWER, true);
        int mode = prefs.getInt(MainActivity.KEY_MODE, 0);
        int temperature = prefs.getInt(MainActivity.KEY_TEMPERATURE, 26);
        int fan = prefs.getInt(MainActivity.KEY_FAN, 1);
        boolean swing = prefs.getBoolean(MainActivity.KEY_VERTICAL_SWING, true);
        boolean scanMode = prefs.getBoolean(KEY_SCAN_MODE, false);
        String[] modes = context.getResources().getStringArray(R.array.ac_modes);
        String codeSet = prefs.getString(MainActivity.KEY_CODE_SET_NAME, "未配对");
        String status = prefs.getString(KEY_WIDGET_STATUS, scanMode ? "扫频模式" : "点击功能键发送");

        views.setTextViewText(R.id.widget_mode, powerOn ? modes[Math.floorMod(mode, modes.length)] : "关机");
        views.setTextViewText(R.id.widget_temp, temperature + "°C");
        views.setTextViewText(R.id.widget_fan, "风量 " + fan);
        views.setTextViewText(R.id.widget_swing, swing ? "上下风" : "上下停");
        views.setTextViewText(R.id.widget_code_set, codeSet == null ? "未配对" : codeSet);
        views.setTextViewText(R.id.widget_status, status);
        views.setTextViewText(R.id.widget_scan, scanMode ? "退出扫频" : "扫频");
        views.setViewVisibility(R.id.widget_save, scanMode ? View.VISIBLE : View.GONE);

        bindBroadcast(context, views, R.id.widget_cool, ACTION_COOL);
        bindBroadcast(context, views, R.id.widget_power, ACTION_POWER);
        bindBroadcast(context, views, R.id.widget_heat, ACTION_HEAT);
        bindBroadcast(context, views, R.id.widget_mode_button, ACTION_MODE);
        bindBroadcast(context, views, R.id.widget_fan_button, ACTION_FAN);
        bindBroadcast(context, views, R.id.widget_swing_button, ACTION_SWING);
        bindBroadcast(context, views, R.id.widget_scan, ACTION_SCAN);
        bindBroadcast(context, views, R.id.widget_save, ACTION_SAVE);

        Intent openIntent = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_CODE_SET_PICKER, true);
        PendingIntent open = PendingIntent.getActivity(context, 100, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_header, open);
        views.setOnClickPendingIntent(R.id.widget_code_set, open);
        return views;
    }

    private static void bindBroadcast(Context context, RemoteViews views, int viewId, String action) {
        Intent intent = new Intent(context, AirRemoteWidget.class).setAction(action);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, action.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(viewId, pendingIntent);
    }

    private static AirRemoteLibrary.Command commandFor(String action) {
        if (ACTION_POWER.equals(action)) return AirRemoteLibrary.Command.POWER;
        if (ACTION_COOL.equals(action)) return AirRemoteLibrary.Command.QUICK_COOL;
        if (ACTION_HEAT.equals(action)) return AirRemoteLibrary.Command.QUICK_HEAT;
        if (ACTION_MODE.equals(action)) return AirRemoteLibrary.Command.MODE;
        if (ACTION_FAN.equals(action)) return AirRemoteLibrary.Command.FAN;
        if (ACTION_SWING.equals(action)) return AirRemoteLibrary.Command.VERTICAL_SWING;
        return null;
    }

    private static void updateState(SharedPreferences prefs, AirRemoteLibrary.Command command) {
        SharedPreferences.Editor editor = prefs.edit();
        if (command == AirRemoteLibrary.Command.POWER) {
            editor.putBoolean(MainActivity.KEY_POWER, !prefs.getBoolean(MainActivity.KEY_POWER, true));
        } else if (command == AirRemoteLibrary.Command.QUICK_COOL) {
            editor.putBoolean(MainActivity.KEY_POWER, true).putInt(MainActivity.KEY_MODE, 0)
                    .putInt(MainActivity.KEY_TEMPERATURE, 16).putInt(MainActivity.KEY_FAN, 4);
        } else if (command == AirRemoteLibrary.Command.QUICK_HEAT) {
            editor.putBoolean(MainActivity.KEY_POWER, true).putInt(MainActivity.KEY_MODE, 1)
                    .putInt(MainActivity.KEY_TEMPERATURE, 30).putInt(MainActivity.KEY_FAN, 4);
        } else if (command == AirRemoteLibrary.Command.MODE) {
            editor.putInt(MainActivity.KEY_MODE, (prefs.getInt(MainActivity.KEY_MODE, 0) + 1) % 5);
        } else if (command == AirRemoteLibrary.Command.FAN) {
            editor.putInt(MainActivity.KEY_FAN, prefs.getInt(MainActivity.KEY_FAN, 1) % 4 + 1);
        } else if (command == AirRemoteLibrary.Command.VERTICAL_SWING) {
            editor.putBoolean(MainActivity.KEY_VERTICAL_SWING,
                    !prefs.getBoolean(MainActivity.KEY_VERTICAL_SWING, true));
        }
        editor.apply();
    }

    private static void sendSaved(Context context, SharedPreferences prefs, AirRemoteLibrary.Command command) {
        List<AirRemoteLibrary.CodeSet> codeSets = AirRemoteLibrary.load(context);
        int index = AirRemoteLibrary.findByName(codeSets, prefs.getString(MainActivity.KEY_CODE_SET_NAME, null));
        if (index < 0) {
            setStatus(context, prefs, "请先进入扫频模式配对");
            return;
        }
        boolean sent = AirRemoteLibrary.transmit(context, codeSets.get(index), command);
        setStatus(context, prefs, sent ? "已发送 " + command.label : "当前码组缺少 " + command.label);
    }

    private static void scanNext(Context context, SharedPreferences prefs, AirRemoteLibrary.Command command) {
        List<AirRemoteLibrary.CodeSet> codeSets = AirRemoteLibrary.load(context);
        int start = prefs.getInt(KEY_SCAN_INDEX, 0);
        for (int checked = 0; checked < codeSets.size(); checked++) {
            int index = (start + checked) % codeSets.size();
            AirRemoteLibrary.CodeSet codeSet = codeSets.get(index);
            if (codeSet.has(command) && AirRemoteLibrary.transmit(context, codeSet, command)) {
                prefs.edit().putInt(KEY_SCAN_INDEX, (index + 1) % codeSets.size())
                        .putInt(KEY_SCAN_CANDIDATE, index)
                        .putString(KEY_WIDGET_STATUS, "测试 " + codeSet.name + "，响应后点保存")
                        .apply();
                return;
            }
        }
        setStatus(context, prefs, "没有可发送的 " + command.label + " 信号");
    }

    private static void saveCandidate(Context context, SharedPreferences prefs) {
        List<AirRemoteLibrary.CodeSet> codeSets = AirRemoteLibrary.load(context);
        int candidate = prefs.getInt(KEY_SCAN_CANDIDATE, -1);
        if (candidate < 0 || candidate >= codeSets.size()) {
            setStatus(context, prefs, "请先点击功能键测试码组");
            return;
        }
        String name = codeSets.get(candidate).name;
        prefs.edit().putString(MainActivity.KEY_CODE_SET_NAME, name)
                .putInt(MainActivity.KEY_CODE_SET, candidate)
                .putBoolean(KEY_SCAN_MODE, false)
                .putString(KEY_WIDGET_STATUS, "已保存 " + name)
                .apply();
        Toast.makeText(context, "已保存码组：" + name, Toast.LENGTH_SHORT).show();
    }

    private static void setStatus(Context context, SharedPreferences prefs, String status) {
        prefs.edit().putString(KEY_WIDGET_STATUS, status).apply();
        Toast.makeText(context, status, Toast.LENGTH_SHORT).show();
    }
}
