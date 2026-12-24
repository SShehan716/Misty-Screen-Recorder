package com.ss.Misty_Screen_Recoder_lite;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** A bottom sheet with a title and a list of choices or actions. */
final class ChoiceSheet {
    private final AppCompatActivity activity;
    private final BottomSheetDialog dialog;
    private final ViewGroup list;

    ChoiceSheet(AppCompatActivity activity, CharSequence title) {
        this.activity = activity;
        dialog = new BottomSheetDialog(activity);
        View content = LayoutInflater.from(dialog.getContext()).inflate(R.layout.sheet_choices, null);
        ((TextView) content.findViewById(R.id.sheet_title)).setText(title);
        list = content.findViewById(R.id.sheet_list);
        dialog.setContentView(content);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    ChoiceSheet choice(CharSequence name, @Nullable CharSequence note, boolean selected, Runnable onPick) {
        View row = add(name, note, onPick);
        row.setSelected(selected);
        row.findViewById(R.id.choice_check).setVisibility(selected ? View.VISIBLE : View.GONE);
        return this;
    }

    ChoiceSheet action(CharSequence name, @Nullable CharSequence note, Runnable onPick) {
        add(name, note, onPick);
        return this;
    }

    ChoiceSheet dangerAction(CharSequence name, @Nullable CharSequence note, Runnable onPick) {
        View row = add(name, note, onPick);
        ((TextView) row.findViewById(R.id.choice_name)).setTextColor(ContextCompat.getColor(activity, R.color.danger));
        return this;
    }

    private View add(CharSequence name, @Nullable CharSequence note, Runnable onPick) {
        View row = LayoutInflater.from(list.getContext()).inflate(R.layout.item_choice, list, false);
        ((TextView) row.findViewById(R.id.choice_name)).setText(name);
        TextView noteView = row.findViewById(R.id.choice_note);
        noteView.setText(note);
        noteView.setVisibility(note == null || note.length() == 0 ? View.GONE : View.VISIBLE);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            onPick.run();
        });
        list.addView(row);
        return row;
    }

    BottomSheetDialog show() {
        DefaultLifecycleObserver closer = new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                dialog.dismiss(); // e.g. rotated while open
            }
        };
        activity.getLifecycle().addObserver(closer);
        dialog.setOnDismissListener(d -> activity.getLifecycle().removeObserver(closer));
        dialog.show();
        return dialog;
    }
}
