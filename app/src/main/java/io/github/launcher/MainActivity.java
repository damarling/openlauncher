package io.github.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class App {
        String name, id; char letter; Drawable icon; ComponentName component;
    }

    private final List<App> all = new ArrayList<>(), shown = new ArrayList<>();
    private final List<String> favorites = new ArrayList<>();
    private final List<Character> letters = new ArrayList<>();
    private ListView list;
    private LinearLayout bar, clock;
    private TextView hint;
    private boolean home = true;

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View old, ViewGroup parent) {
            TextView row = old != null ? (TextView) old : text(18);
            App app = shown.get(i);
            app.icon.setBounds(0, 0, dp(48), dp(48));
            row.setCompoundDrawables(app.icon, null, null, null);
            row.setCompoundDrawablePadding(dp(22));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(32), dp(8), dp(8), dp(8));
            row.setSingleLine(true);
            row.setText(app.name);
            return row;
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String saved = getPreferences(MODE_PRIVATE).getString("favorites", "");
        if (!saved.isEmpty()) favorites.addAll(Arrays.asList(saved.split("\n")));

        LinearLayout root = new LinearLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(0x44000000);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new LinearLayout.LayoutParams(0, -1, 1));

        clock = new LinearLayout(this);
        clock.setOrientation(LinearLayout.VERTICAL);
        clock.setPadding(dp(32), dp(72), 0, dp(16));
        clock.addView(time("h:mm", "H:mm", 56));
        clock.addView(time("EEE, MMM d", "EEE, MMM d", 17));
        column.addView(clock);

        hint = text(16);
        hint.setText("Slide on the letters, then long-press an app to add it to favorites.");
        hint.setPadding(dp(32), dp(16), dp(16), 0);
        column.addView(hint);

        list = new ListView(this);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> launch(shown.get(i)));
        list.setOnItemLongClickListener((p, v, i, id) -> { menu(shown.get(i)); return true; });
        column.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(0, dp(48), 0, dp(24));
        bar.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < bar.getChildCount(); i++) {
                    View c = bar.getChildAt(i);
                    if (e.getY() >= c.getTop() && e.getY() < c.getBottom()) jump(letters.get(i));
                }
            }
            return true;
        });
        root.addView(bar, new LinearLayout.LayoutParams(dp(40), -1));
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); load(); }

    // Pressing Home or Back returns to favorites.
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); showHome(); }
    @Override public void onBackPressed() { showHome(); }

    private void load() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        all.clear();
        for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App();
            a.component = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            a.id = a.component.flattenToString();
            a.name = r.loadLabel(pm).toString();
            a.icon = r.loadIcon(pm);
            char c = a.name.isEmpty() ? '#' : Character.toUpperCase(a.name.charAt(0));
            a.letter = c >= 'A' && c <= 'Z' ? c : '#';
            all.add(a);
        }
        all.sort((x, y) -> x.letter != y.letter ? Character.compare(x.letter, y.letter)
                : x.name.compareToIgnoreCase(y.name));

        letters.clear();
        letters.add('☆');
        for (App a : all) if (!letters.contains(a.letter)) letters.add(a.letter);
        bar.removeAllViews();
        for (char c : letters) {
            TextView t = text(14);
            t.setText(String.valueOf(c));
            t.setGravity(Gravity.CENTER);
            bar.addView(t, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        showHome();
    }

    private void showHome() {
        home = true;
        shown.clear();
        for (String id : favorites)
            for (App a : all) if (a.id.equals(id)) shown.add(a);
        clock.setVisibility(View.VISIBLE);
        hint.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
        list.setSelection(0);
    }

    private void jump(char letter) {
        if (letter == '☆') { if (!home) showHome(); return; }
        if (home) {
            home = false;
            shown.clear();
            shown.addAll(all);
            clock.setVisibility(View.GONE);
            hint.setVisibility(View.GONE);
            adapter.notifyDataSetChanged();
        }
        for (int i = 0; i < shown.size(); i++)
            if (shown.get(i).letter == letter) { list.setSelection(i); break; }
    }

    private void launch(App app) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open " + app.name, Toast.LENGTH_SHORT).show();
        }
    }

    private void menu(App app) {
        int at = favorites.indexOf(app.id);
        List<String> items = new ArrayList<>();
        items.add(at < 0 ? "Add to favorites" : "Remove from favorites");
        items.add("App info");
        if (at > 0) items.add("Move up");
        new AlertDialog.Builder(this).setTitle(app.name)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == 1) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", app.component.getPackageName(), null)));
                        return;
                    }
                    if (which == 2) Collections.swap(favorites, at, at - 1);
                    else if (at < 0) favorites.add(app.id);
                    else favorites.remove(at);
                    getPreferences(MODE_PRIVATE).edit()
                            .putString("favorites", String.join("\n", favorites)).apply();
                    if (home) showHome();
                }).show();
    }

    private TextClock time(String h12, String h24, int size) {
        TextClock t = new TextClock(this);
        t.setFormat12Hour(h12);
        t.setFormat24Hour(h24);
        style(t, size);
        return t;
    }

    private TextView text(int size) {
        TextView t = new TextView(this);
        style(t, size);
        return t;
    }

    private void style(TextView t, int size) {
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setShadowLayer(6, 0, 2, 0xAA000000);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
