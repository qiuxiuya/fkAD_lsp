package com.zoo.adtools;

import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/**
 * 与 LSPosed 框架建立服务连接，并通过 Remote Preferences 在模块 App 与 Hook 端同步配置。
 * 即使在 LSPosed 服务尚未连接时也可预览/修改本地配置，连接后会自动迁移到 Remote Preferences。
 */
public class AdToolsApp extends Application implements XposedServiceHelper.OnServiceListener {

    private static final String TAG = "ADTools";
    private static final String LOCAL_PREFS = "adtools_local";

    private static AdToolsApp sInstance;
    private static volatile SharedPreferences sRemotePrefs;
    private static final CopyOnWriteArraySet<Runnable> sServiceListeners = new CopyOnWriteArraySet<>();

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        try {
            XposedServiceHelper.registerListener(this);
            Log.i(TAG, "XposedServiceHelper listener registered");
        } catch (Throwable t) {
            Log.e(TAG, "register XposedServiceHelper failed", t);
        }
    }

    public static boolean isServiceConnected() {
        return sRemotePrefs != null;
    }

    public static SharedPreferences getPrefs() {
        SharedPreferences remote = sRemotePrefs;
        if (remote != null) {
            return remote;
        }
        if (sInstance == null) {
            throw new IllegalStateException("AdToolsApp not initialized");
        }
        return sInstance.getSharedPreferences(LOCAL_PREFS, MODE_PRIVATE);
    }

    public static void addServiceListener(Runnable listener) {
        if (listener != null) {
            sServiceListeners.add(listener);
        }
    }

    public static void removeServiceListener(Runnable listener) {
        if (listener != null) {
            sServiceListeners.remove(listener);
        }
    }

    private static void notifyServiceListeners() {
        for (Runnable listener : sServiceListeners) {
            try {
                listener.run();
            } catch (Throwable t) {
                Log.e(TAG, "service listener failed", t);
            }
        }
    }

    @Override
    public void onServiceBind(XposedService service) {
        try {
            SharedPreferences remote = service.getRemotePreferences(SettingsStore.PREFS_GROUP);
            migrateLocalIfNeeded(remote);
            sRemotePrefs = remote;
            Log.i(TAG, "Xposed service bound: " + service.getFrameworkName()
                    + " api=" + service.getApiVersion()
                    + " remote=" + service.getFrameworkProperties());
        } catch (Throwable t) {
            Log.e(TAG, "bind Xposed service failed", t);
            sRemotePrefs = null;
        }
        notifyServiceListeners();
    }

    @Override
    public void onServiceDied(XposedService service) {
        Log.w(TAG, "Xposed service died");
        sRemotePrefs = null;
        notifyServiceListeners();
    }

    private void migrateLocalIfNeeded(SharedPreferences remote) {
        try {
            if (remote.contains(SettingsStore.KEY_MASTER)) {
                return;
            }
            SharedPreferences local = getSharedPreferences(LOCAL_PREFS, MODE_PRIVATE);
            Map<String, ?> all = local.getAll();
            if (all.isEmpty()) {
                return;
            }
            SharedPreferences.Editor editor = remote.edit();
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (value instanceof Boolean) {
                    editor.putBoolean(key, (Boolean) value);
                } else if (value instanceof String) {
                    editor.putString(key, (String) value);
                } else if (value instanceof Integer) {
                    editor.putInt(key, (Integer) value);
                } else if (value instanceof Long) {
                    editor.putLong(key, (Long) value);
                } else if (value instanceof Float) {
                    editor.putFloat(key, (Float) value);
                } else if (value instanceof Set) {
                    //noinspection unchecked
                    editor.putStringSet(key, (Set<String>) value);
                }
            }
            editor.commit();
            Log.i(TAG, "migrated " + all.size() + " local settings to remote preferences");
        } catch (Throwable t) {
            Log.e(TAG, "migrate local prefs failed", t);
        }
    }
}
