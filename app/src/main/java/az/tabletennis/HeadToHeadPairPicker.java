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
import az.tabletennis.HeadToHeadPairDirectory.Snapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class HeadToHeadPairPicker {
    static AlertDialog show(Activity activity, int side, Snapshot directory, Pair other, boolean hasSelection,
                            boolean online, Consumer<Pair> select) {
        List<Pair> eligible = new ArrayList<>();
        for (Pair pair : directory.pairs()) {
            if (other == null || !pair.sharesPlayer(other)) eligible.add(pair);
        }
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
        int rowHeight = Presentation.dp(activity, 48);
        int availableHeight = activity.getResources().getDisplayMetrics().heightPixels;
        int visibleRows = Math.max(2, Math.min(7, Math.min(eligible.size(), availableHeight * 2 / (5 * rowHeight))));
        content.addView(options, new LinearLayout.LayoutParams(-1, visibleRows * rowHeight));
        ListView list = new ListView(activity);
        list.setId(R.id.head_to_head_pair_list);
        options.addView(list, new FrameLayout.LayoutParams(-1, -1));
        TextView empty = Presentation.label(activity, activity.getString(R.string.head_to_head_no_pairs), 14);
        empty.setGravity(Gravity.CENTER);
        options.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        list.setEmptyView(empty);

        var adapter = new ArrayAdapter<Pair>(activity, android.R.layout.simple_list_item_1, new ArrayList<>(eligible)) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                PairRow row = recycled == null ? new PairRow(activity, padding, rowHeight) : (PairRow) recycled;
                Pair pair = getItem(position);
                row.label.setText(directory.label(activity, pair));
                row.portrait.show(pair.players(), null, online);
                return row;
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
                .setNegativeButton(R.string.head_to_head_close_picker, null);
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
        return dialog;
    }

    private static final class PairRow extends LinearLayout {
        final TextView label;
        final HeadToHeadPortraitView portrait;

        PairRow(Activity activity, int padding, int rowHeight) {
            super(activity);
            setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            setMinimumHeight(rowHeight);
            setPaddingRelative(padding, padding / 4, padding, padding / 4);
            portrait = new HeadToHeadPortraitView(activity);
            int portraitSize = Presentation.dp(activity, 40);
            LayoutParams photo = new LayoutParams(portraitSize, portraitSize);
            photo.setMarginEnd(Presentation.dp(activity, 10));
            addView(portrait, photo);
            label = Presentation.label(activity, "", 16);
            label.setId(android.R.id.text1);
            addView(label, new LayoutParams(0, -2, 1));
        }
    }
}
