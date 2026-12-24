package com.ss.Misty_Screen_Recoder_lite;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

/** One line on the settings screens: a title and summary that open something, or a switch. */
final class SettingRow {
    interface OnToggle {
        void onToggle(boolean on);
    }

    private final View view;
    private final TextView summary;

    private SettingRow(ViewGroup list, CharSequence title) {
        view = LayoutInflater.from(list.getContext()).inflate(R.layout.item_setting, list, false);
        ((TextView) view.findViewById(R.id.setting_title)).setText(title);
        summary = view.findViewById(R.id.setting_summary);
        list.addView(view);
    }

    static void addHeader(ViewGroup list, int title) {
        TextView header = (TextView) LayoutInflater.from(list.getContext())
                .inflate(R.layout.item_setting_header, list, false);
        header.setText(title);
        list.addView(header);
    }

    static SettingRow add(ViewGroup list, int title, Runnable onClick) {
        SettingRow row = new SettingRow(list, list.getContext().getString(title));
        row.view.setOnClickListener(v -> onClick.run());
        return row;
    }

    static SettingRow addSwitch(ViewGroup list, int title, boolean on, OnToggle onToggle) {
        SettingRow row = new SettingRow(list, list.getContext().getString(title));
        SwitchCompat toggle = row.view.findViewById(R.id.setting_switch);
        row.view.findViewById(R.id.setting_chevron).setVisibility(View.GONE);
        toggle.setVisibility(View.VISIBLE);
        toggle.setChecked(on);
        row.view.setOnClickListener(v -> {
            toggle.toggle();
            onToggle.onToggle(toggle.isChecked());
        });
        ViewCompat.setAccessibilityDelegate(row.view, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(toggle.isChecked());
            }
        });
        return row;
    }

    SettingRow summary(CharSequence text) {
        summary.setText(text);
        return this;
    }
}
