package org.telegram.ui.music;

import android.app.*;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MusicQueueOrder;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.ActionBar.Theme;
import java.util.*;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

public final class MusicLibraryDialog extends Dialog {
    private final Activity activity;
    private final MusicLibraryController lib;
    private final ArrayList<MessageObject> songs = new ArrayList<>(), visible = new ArrayList<>();
    private final int ink;
    private ArrayAdapter<String> adapter;
    private EditText search;
    private TextView empty, heading;
    private int category, request;
    private String list, group;
    private final ArrayList<String> groups = new ArrayList<>();

    public MusicLibraryDialog(Activity a, int account) {
        super(a, Theme.isCurrentThemeDark() ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        activity = a;
        lib = new MusicLibraryController(account);
        ink = Theme.isCurrentThemeDark() ? 0xfffafafa : 0xff171721;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Context c = getContext();
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(36), dp(16), dp(24));
        setContentView(body);
        LinearLayout header = row(c);
        body.addView(header, -1, dp(58));
        TextView title = heading = label(c, "‹   Yumi Music", 26, ink);
        title.setSingleLine();
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        action(title, this::onBackPressed);
        weight(header, title);
        TextView lists = label(c, tr("Плейлисты","Playlists"), 16, ink);
        action(lists, this::playlists);
        header.addView(lists);
        search = new EditText(c);
        search.setSingleLine();
        search.setHint(tr("Трек или исполнитель","Song or artist"));
        body.addView(search);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { filter(); }
            public void afterTextChanged(Editable e) {}
        });
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        LinearLayout tabs = row(c);
        scroll.addView(tabs);
        body.addView(scroll, -1, dp(52));
        String[] names = {tr("Все","All"),tr("Недавние","Recent"),tr("Любимые","Favorites"),tr("Скачано","Downloads"),tr("Исполнители","Artists"),tr("Альбомы","Albums")};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView tab = label(c, names[i], 15, ink);
            tab.setPadding(dp(10), 0, dp(10), 0);
            action(tab, () -> {
                for (int j=0; j<tabs.getChildCount(); j++) tabs.getChildAt(j).setAlpha(j == index ? 1 : .54f);
                category = index;
                load(index == 1 ? "recent" : index == 2 ? "favorites" : null);
            });
            tabs.addView(tab, -2, dp(48));
        }
        ListView rows = new ListView(c);
        rows.setDivider(null);
        body.addView(rows, new LinearLayout.LayoutParams(-1, 0, 1));
        body.addView(empty = label(c, "", 17, ink), -1, -2);
        rows.setEmptyView(empty);
        rows.setAdapter(adapter = new ArrayAdapter<String>(c, android.R.layout.simple_list_item_1) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView line = (TextView)super.getView(position, recycled, parent);
                line.setSingleLine(false);
                line.setMaxLines(2);
                line.setEllipsize(TextUtils.TruncateAt.END);
                line.setPadding(dp(10), dp(11), dp(10), dp(11));
                line.setTextSize(16);
                String value = getItem(position);
                SpannableString styled = new SpannableString(value);
                int split = value.indexOf('\n');
                if (split > 0) {
                    styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, split, 0);
                    styled.setSpan(new android.text.style.RelativeSizeSpan(.85f), split + 1, value.length(), 0);
                }
                line.setText(styled);
                return line;
            }
        });
        rows.setOnItemClickListener((parent, v, i, id) -> {
            if (!groups.isEmpty()) {
                group = groups.get(i);
                heading.setText("‹   " + group);
                filter();
                return;
            }
            MediaController.getInstance().playMusicQueue(new ArrayList<>(visible), visible.get(i), false);
            dismiss();
            if (!fromPlayer) YumiMusicPlayer.open(activity, null).show();
        });
        rows.setOnItemLongClickListener((parent,v,i,id) -> {
            if (!groups.isEmpty()) return false;
            MessageObject m = visible.get(i);
            boolean saved = lib.ids("saved").contains(MusicLibraryController.key(m));
            String option = list != null ? tr("Убрать из списка","Remove from list")
                    : saved ? tr("Убрать из сохранённых","Unsave") : tr("Сохранить в медиатеку","Save to library");
            new AlertDialog.Builder(c).setTitle(m.getMusicTitle()).setItems(new String[]{
                    tr("Добавить в плейлист","Add to playlist"),tr("Воспроизвести следующим","Play next"),
                    option}, (dialog, n) -> {
                if (n == 0) playlist(activity, lib, Collections.singletonList(m));
                if (n == 1) next(activity, m);
                if (n == 2) {
                    if (list == null && !saved) lib.add("saved", m);
                    else lib.remove(list == null ? "saved" : list, m);
                    load(list);
                }
            }).show();
            return true;
        });
        tabs.getChildAt(0).performClick();
    }

    boolean fromPlayer;

    @Override public void onBackPressed() {
        if (group == null) super.onBackPressed();
        else {
            group = null;
            heading.setText("‹   Yumi Music");
            filter();
        }
    }

    private void load(String name) {
        group = null;
        list = name;
        heading.setText("‹   " + (name != null && name.startsWith("list/") ? name.substring(5) : "Yumi Music"));
        int sequence = ++request;
        empty.setText(tr("Загрузка…","Loading…"));
        songs.clear();
        filter();
        lib.load(name, result -> {
            if (!isShowing() || sequence != request) return;
            empty.setText(tr("Нет треков. Включите песню в чате или добавьте её через меню сообщения.",
                    "No songs. Play a song in chat or add one from the message menu."));
            songs.addAll(result);
            if (category == 4) Collections.sort(songs, Comparator.comparing(MessageObject::getMusicAuthor, String.CASE_INSENSITIVE_ORDER));
            if (category == 5) Collections.sort(songs, Comparator.comparing(this::album, String.CASE_INSENSITIVE_ORDER));
            filter();
        });
    }

    private String album(MessageObject m) {
        return lib.prefs.getString("album/" + MusicLibraryController.key(m), tr("Без альбома","Unknown album"));
    }

    private void filter() {
        if (adapter == null) return;
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        groups.clear();
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        adapter.setNotifyOnChange(false);
        adapter.clear();
        for (MessageObject m : songs) {
            if (category == 3 && !m.mediaExists) continue;
            String text = m.getMusicTitle() + "\n" + m.getMusicAuthor();
            if (category == 5) text = album(m) + " · " + text;
            if (!text.toLowerCase(Locale.ROOT).contains(query)) continue;
            if (category == 4 || category == 5) {
                String key = category == 4 ? m.getMusicAuthor() : album(m);
                if (group == null) {
                    counts.put(key, counts.getOrDefault(key, 0) + 1);
                    continue;
                }
                if (!group.equals(key)) continue;
            }
            visible.add(m);
            adapter.add(text);
        }
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            groups.add(entry.getKey());
            adapter.add(entry.getKey() + "   ·   " + entry.getValue());
        }
        adapter.notifyDataSetChanged();
    }

    private static ArrayList<String> names(MusicLibraryController lib) {
        ArrayList<String> names = new ArrayList<>();
        for (String key : lib.prefs.getAll().keySet()) if (key.startsWith("list/")) names.add(key.substring(5));
        Collections.sort(names);
        return names;
    }

    private void playlists() {
        ArrayList<String> names = names(lib);
        names.add(0, tr("+ Создать","+ Create"));
        new AlertDialog.Builder(getContext()).setItems(names.toArray(new String[0]), (d,i) -> {
            if (i == 0) create(activity, lib, Collections.emptyList());
            else {
                category = 0;
                load("list/" + names.get(i));
            }
        }).show();
    }

    private static void append(Context c, MusicLibraryController lib, String name, List<MessageObject> tracks) {
        LinkedHashSet<String> ids = new LinkedHashSet<>(lib.ids("list/" + name));
        for (MessageObject m : tracks) if (MusicLibraryController.allowed(m) && m.currentAccount == lib.account)
            ids.add(MusicLibraryController.key(m));
        lib.save("list/" + name, new ArrayList<>(ids));
        Toast.makeText(c, name + " · " + ids.size(), Toast.LENGTH_SHORT).show();
    }

    private static void create(Context c, MusicLibraryController lib, List<MessageObject> tracks) {
        EditText field = new EditText(c);
        field.setSingleLine();
        new AlertDialog.Builder(c).setTitle(tr("Название плейлиста","Playlist name")).setView(field)
                .setPositiveButton(android.R.string.ok, (d,i) -> {
                    String name = field.getText().toString().trim();
                    if (!name.isEmpty()) append(c, lib, name, tracks);
                }).show();
    }

    static void playlist(Context c, MusicLibraryController lib, List<MessageObject> tracks) {
        boolean eligible = false;
        for (MessageObject track : tracks) if (MusicLibraryController.allowed(track)) eligible = true;
        if (!eligible) {
            Toast.makeText(c, tr("Нет доступных для сохранения треков","No tracks available to save"), Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<String> names = names(lib);
        if (names.isEmpty()) { create(c, lib, tracks); return; }
        names.add(0, tr("+ Создать","+ Create"));
        new AlertDialog.Builder(c).setItems(names.toArray(new String[0]), (d,i) -> {
            if (i == 0) create(c, lib, tracks); else append(c, lib, names.get(i), tracks);
        }).show();
    }

    private static void next(Context c, MessageObject m) {
        MediaController media = MediaController.getInstance();
        MessageObject playing = media.getPlayingMessageObject();
        ArrayList<MessageObject> queue = media.musicQueue();
        if (!MusicLibraryController.allowed(playing) || playing.currentAccount != m.currentAccount || !queue.contains(playing)) {
            Toast.makeText(c, tr("Сначала включите музыку","Start playback first"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!MusicQueueOrder.insertNext(queue, playing, m, MusicLibraryController::key)) return;
        media.playMusicQueue(queue, playing, true);
        Toast.makeText(c, tr("Далее · ","Next · ") + m.getMusicTitle(), Toast.LENGTH_SHORT).show();
    }

    public static void add(Activity activity, MessageObject m) {
        MusicLibraryController lib = new MusicLibraryController(m.currentAccount);
        new AlertDialog.Builder(activity).setTitle("Yumi Music").setItems(new String[]{
                tr("В медиатеку","Add to library"),tr("Воспроизвести следующим","Play next"),tr("В плейлист","Add to playlist")},
                (d,i) -> {
                    if (i == 0 && lib.add("saved", m)) Toast.makeText(activity, tr("Добавлено","Added"), Toast.LENGTH_SHORT).show();
                    if (i == 1) next(activity, m);
                    if (i == 2) playlist(activity, lib, Collections.singletonList(m));
                }).show();
    }
}
