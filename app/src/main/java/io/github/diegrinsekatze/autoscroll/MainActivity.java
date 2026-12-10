package io.github.diegrinsekatze.autoscroll;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private TextView status;
    private Switch enabled;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> {
        if (Prefs.ENABLED.equals(key)) enabled.setChecked(p.getBoolean(Prefs.ENABLED, false));
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        prefs = Prefs.get(this);

        status = findViewById(R.id.status);
        ((Button) findViewById(R.id.open_accessibility)).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        ((Button) findViewById(R.id.open_app_info)).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
        ((Button) findViewById(R.id.open_tiktok)).setOnClickListener(v -> openTikTok());

        enabled = findViewById(R.id.enabled);
        bindSwitch(enabled, Prefs.ENABLED, false);
        bindSwitch(findViewById(R.id.overlay), Prefs.OVERLAY, true);
        bindSwitch(findViewById(R.id.jitter), Prefs.JITTER, false);
        bindSwitch(findViewById(R.id.reset_on_manual), Prefs.RESET_ON_MANUAL, true);

        TextView intervalLabel = findViewById(R.id.interval_label);
        SeekBar interval = findViewById(R.id.interval);
        interval.setMin(Prefs.MIN_INTERVAL);
        interval.setMax(Prefs.MAX_INTERVAL);
        int current = prefs.getInt(Prefs.INTERVAL, Prefs.DEFAULT_INTERVAL);
        interval.setProgress(current);
        intervalLabel.setText(getString(R.string.interval_label, current));
        interval.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                intervalLabel.setText(getString(R.string.interval_label, value));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                prefs.edit().putInt(Prefs.INTERVAL, s.getProgress()).apply();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        prefs.registerOnSharedPreferenceChangeListener(listener);
        enabled.setChecked(prefs.getBoolean(Prefs.ENABLED, false));
        status.setText(serviceEnabled() ? R.string.status_on : R.string.status_off);
    }

    @Override
    protected void onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        super.onPause();
    }

    private void bindSwitch(Switch s, String key, boolean def) {
        s.setChecked(prefs.getBoolean(key, def));
        s.setOnCheckedChangeListener((CompoundButton b, boolean on) ->
                prefs.edit().putBoolean(key, on).apply());
    }

    private boolean serviceEnabled() {
        String list = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) return false;
        ComponentName cn = new ComponentName(this, ScrollService.class);
        return list.contains(cn.flattenToString()) || list.contains(cn.flattenToShortString());
    }

    private void openTikTok() {
        for (String pkg : ScrollService.TIKTOK) {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) {
                startActivity(i);
                return;
            }
        }
    }
}
