package az.tabletennis;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import az.tabletennis.HeadToHeadPairDirectory.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class HeadToHeadPairPicker {
    static AlertDialog show(Activity activity, int side, List<Pair> eligible, boolean hasSelection, Consumer<Pair> select) {
        int padding = Presentation.dp(activity, 16);
        LinearLayout content = new LinearLayout(activity);
        content.setPadding(padding, 0, padding, 0);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFocusableInTouchMode(true);

        EditText filter = new EditText(activity);
        filter.setId(R.id.head_to_head_pair_filter);
        filter.setSingleLine(true);
        filter.setHint(R.string.head_to_head_pair_filter);
        filter.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        filter.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        content.addView(filter, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout options = new FrameLayout(activity);
        content.addView(options, new LinearLayout.LayoutParams(-1, 0, 1));
        ListView list = new ListView(activity);
        list.setId(R.id.head_to_head_pair_list);
        options.addView(list, new FrameLayout.LayoutParams(-1, -1));
        TextView empty = Presentation.label(activity, activity.getString(R.string.head_to_head_no_pairs), 14);
        empty.setGravity(Gravity.CENTER);
        options.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        list.setEmptyView(empty);

        var adapter = new ArrayAdapter<Pair>(activity, android.R.layout.simple_list_item_1, new ArrayList<>(eligible)) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView label = recycled == null ? Presentation.label(activity, "", 16) : (TextView) recycled;
                label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                label.setMinHeight(Presentation.dp(activity, 48));
                label.setPaddingRelative(padding, padding / 2, padding, padding / 2);
                label.setText(getItem(position).names());
                return label;
            }
        };
        list.setAdapter(adapter);
        filter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                var search = new DoublesRankingSearch(text.toString());
                adapter.setNotifyOnChange(false);
                adapter.clear();
                for (Pair pair : eligible) {
                    if (search.matches(pair.first().name(), pair.second().name())) adapter.add(pair);
                }
                adapter.notifyDataSetChanged();
                list.setSelection(0);
            }
            @Override public void afterTextChanged(Editable text) { }
        });

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.head_to_head_pair, side))
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null);
        if (hasSelection) builder.setNeutralButton(R.string.head_to_head_clear_pair, (dialog, which) -> select.accept(null));
        AlertDialog dialog = builder.create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Pair pair = adapter.getItem(position);
            dialog.dismiss();
            select.accept(pair);
        });
        content.requestFocus();
        dialog.show();
        dialog.getWindow().setLayout(-1, -1);
        return dialog;
    }
}
