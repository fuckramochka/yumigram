package org.telegram.ui;

import android.content.Context;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import java.util.Calendar;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.YumiGhostController;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/**
 * Dedicated settings screen for Yumigram Ghost Mode & Privacy.
 * Features dynamic expanding/collapsing: sub-options are smoothly hidden when master features are disabled.
 */
public class YumiGhostSettingsActivity extends YumiSettingsPage {

    private static final int ID_GHOST_MODE = 1;
    private static final int ID_HIDE_READ = 2;
    private static final int ID_HIDE_TYPING = 3;
    private static final int ID_HIDE_STORIES_SEEN = 4;
    private static final int ID_HIDE_VOICE_LISTEN = 5;
    private static final int ID_STAY_OFFLINE = 6;

    private static final int ID_ANTI_DELETE = 10;
    private static final int ID_SAVE_DELETED_MEDIA = 11;
    private static final int ID_DELETED_ARCHIVE = 12;
    private static final int ID_DELETED_RETENTION = 13;

    private static final int ID_SAVE_SECRET_MEDIA = 15;
    private static final int ID_SEND_SECRET_MEDIA_READ = 16;
    private static final int ID_ALLOW_SECRET_SCREENSHOTS = 17;
    private static final int ID_GALLERY_STORAGE = 18;
    private static final int PHOTO = 41, VIDEO = 42, AUTO_ADD = 43, AUTO_REMOVE = 44;
    private static final int PROFILE = 30, TIMER = 31, WEEK = 32, ADD = 33, REMOVE = 34, ADVANCED = 35;
    private final Runnable refreshTime = this::updateList;
    private final String searchQuery;
    private int searchTargetPosition = -1;
    private boolean textSearchMatched;
    private Boolean advancedExpanded;
    private org.telegram.ui.Cells.TextInfoPrivacyCell advancedSummaryCell;
    private org.telegram.messenger.yumigram.YumiGallery.StorageStats galleryStats;
    private boolean galleryStatsLoading;
    private long galleryStatsOwner;
    private long settingsOwner;
    private int galleryStatsAccount = -1;
    private int galleryStatsRequest;

    public YumiGhostSettingsActivity() {
        this(null);
    }

    public YumiGhostSettingsActivity(String searchQuery) {
        this.searchQuery = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
    }

    static int searchItemIdForSetting(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "ghost_mode" -> ID_GHOST_MODE;
            case "hide_read" -> ID_HIDE_READ;
            case "hide_typing" -> ID_HIDE_TYPING;
            case "hide_story_views" -> ID_HIDE_STORIES_SEEN;
            case "hide_voice_listen" -> ID_HIDE_VOICE_LISTEN;
            case "stay_offline" -> ID_STAY_OFFLINE;
            case "anti_delete" -> ID_ANTI_DELETE;
            case "save_deleted_media" -> ID_SAVE_DELETED_MEDIA;
            case "save_secret_media" -> ID_SAVE_SECRET_MEDIA;
            case "send_secret_media_read" -> ID_SEND_SECRET_MEDIA_READ;
            case "allow_secret_screenshots" -> ID_ALLOW_SECRET_SCREENSHOTS;
            case "gallery_photos" -> PHOTO;
            case "gallery_videos" -> VIDEO;
            default -> 0;
        };
    }

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiMenuGhost);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        advancedSummaryCell = null;
        settingsOwner = org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId();
        if (searchItemId == 0) searchItemId = advancedSearchIdForTitle(searchTitle);
        fragmentView = super.createView(context);
        refreshGalleryStats();
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        if (!searchQuery.isEmpty()) {
            listView.post(() -> {
                if (searchTargetPosition >= 0 && listView.layoutManager != null) {
                    listView.layoutManager.scrollToPositionWithOffset(searchTargetPosition, org.telegram.messenger.AndroidUtilities.dp(72));
                    final int row = searchTargetPosition;
                    listView.highlightRow(() -> row, 1400);
                }
            });
        }
        revealSearchTarget();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    private static int advancedSearchIdForTitle(int title) {
        if (title == R.string.YumiPrivacyProfile) return PROFILE;
        if (title == R.string.YumiTemporary) return TIMER;
        if (title == R.string.Schedule || title == R.string.YumiGhostScheduleLabel) return WEEK;
        if (title == R.string.AddException || title == R.string.YumiGhostAddExceptionLabel
                || title == R.string.YumiGhostExceptions) return ADD;
        return 0;
    }

    private static boolean isAdvancedItem(int id) {
        return id == PROFILE || id == TIMER || id == WEEK || id == ADD || id == REMOVE;
    }

    private void presentAdvancedRows(ArrayList<UItem> items, int profilePosition, int timerPosition,
                                     int schedulePosition, String preset, String deadline,
                                     String schedule, ArrayList<String> days) {
        // Track the matched row by identity: the other options keep the original search precedence.
        final UItem textualMatch = searchTargetPosition >= 0 && searchTargetPosition < items.size()
                ? items.get(searchTargetPosition) : null;
        if (advancedExpanded == null) {
            advancedExpanded = isAdvancedItem(searchItemId) || textualMatch != null && isAdvancedItem(textualMatch.id);
        }

        final UItem profileRow = items.get(profilePosition);
        final UItem timerRow = items.get(timerPosition);
        final ArrayList<UItem> otherDetails = new ArrayList<>(items.subList(schedulePosition, items.size()));
        items.subList(schedulePosition, items.size()).clear();
        items.remove(timerPosition);
        items.remove(profilePosition);
        final boolean expanded = Boolean.TRUE.equals(advancedExpanded);
        items.add(UItem.asButton(ADVANCED, LocaleController.getString(expanded
                ? R.string.YumiGhostAdvancedHide : R.string.YumiGhostAdvancedShow)));
        if (expanded) {
            items.add(profileRow);
            items.add(UItem.asHeader(LocaleController.getString(R.string.YumiGhostTimingLabel)));
            items.add(timerRow);
            items.addAll(otherDetails);
        } else {
            final ArrayList<String> summary = new ArrayList<>(4);
            summary.add(YumiLocale.getString(R.string.YumiPrivacyProfile) + " · " + preset);
            if (!deadline.isEmpty()) {
                summary.add(YumiLocale.getString(R.string.YumiTemporary) + " · " + deadline);
            }
            if (!days.isEmpty()) {
                summary.add(LocaleController.getString(R.string.YumiGhostScheduleLabel) + " · " + schedule
                        + " · " + android.text.TextUtils.join(" · ", days));
            }
            int visibleExceptions = 0;
            for (UItem row : otherDetails) {
                if (row.id == REMOVE) visibleExceptions++;
            }
            if (visibleExceptions != 0) {
                summary.add(YumiLocale.getString(R.string.YumiGhostExceptions) + " · " + visibleExceptions);
            }
            final CharSequence summaryText = android.text.TextUtils.join("\n", summary);
            final Context context = getContext();
            if (context == null) {
                items.add(UItem.asShadow(summaryText));
            } else {
                if (advancedSummaryCell == null) {
                    advancedSummaryCell = new org.telegram.ui.Cells.TextInfoPrivacyCell(context, getResourceProvider());
                    advancedSummaryCell.setTextGravity(android.view.Gravity.START);
                }
                advancedSummaryCell.getTextView().setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
                advancedSummaryCell.setText(summaryText);
                items.add(UItem.asCustomShadow(advancedSummaryCell, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
        if (textualMatch != null) {
            searchTargetPosition = -1;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i) == textualMatch) {
                    searchTargetPosition = i;
                    break;
                }
            }
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        // Assemble searchable rows in their existing order, then arrange the visible presentation.
        textSearchMatched = false;
        searchTargetPosition = -1;
        // --- 1. Master Ghost Mode ---
        YumiGhostController profile = YumiGhostController.forAccount(currentAccount);
        boolean ghostEnabled = profile.active();
        int mask = profile.mask();
        String name = YumiLocale.getString(mask == YumiGhostController.FULL ? R.string.YumiFull :
                mask == YumiGhostController.READING ? R.string.YumiReading : R.string.YumiCustom);
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionGhost) + " · " +
                (ghostEnabled ? Integer.bitCount(mask) : 0) + " / 5"));
        final int profilePosition = items.size();
        addSearchable(items, UItem.asButton(PROFILE, YumiLocale.getString(R.string.YumiPrivacyProfile), name),
                "profile privacy profile preset presets профиль приватности профіль приватності профіль пресет шаблон режим");
        String deadline = profile.until() > System.currentTimeMillis()
                ? android.text.format.DateFormat.getTimeFormat(getContext()).format(new java.util.Date(profile.until())) : "";
        final int timerPosition = items.size();
        addSearchable(items, UItem.asButton(TIMER, R.drawable.msg_contacts_time, YumiLocale.getString(R.string.YumiTemporary), deadline),
                "temporary until timer timed duration временно временный таймер на время до тимчасово тимчасовий таймер час");
        addSearchable(items, UItem.asCheck(ID_GHOST_MODE, LocaleController.getString(R.string.YumiSectionGhost))
                        .setChecked(ghostEnabled),
                "ghost mode режим призрака режим привида невидимка приховати прихованість " +
                        YumiLocale.getString(R.string.YumiGhostMode));

        addSearchable(items, UItem.asCheck(ID_HIDE_READ, YumiLocale.getString(R.string.YumiHideRead)).setChecked(profile.has(YumiGhostController.READ)), "read receipts read status галочки прочтение прочитано galochki prochtenie не позначати прочитаним");
        addSearchable(items, UItem.asCheck(ID_HIDE_TYPING, YumiLocale.getString(R.string.YumiHideTyping)).setChecked(profile.has(YumiGhostController.TYPING)), "typing typing status печатает набор текста запись голоса pechataet набір тексту друкує");
        addSearchable(items, UItem.asCheck(ID_HIDE_STORIES_SEEN, YumiLocale.getString(R.string.YumiHideStoriesSeen)).setChecked(profile.has(YumiGhostController.STORY)), "stories story seen истории просмотр историй istorii перегляд історій");
        addSearchable(items, UItem.asCheck(ID_HIDE_VOICE_LISTEN, LocaleController.getString(R.string.YumiGhostVoiceStatusLabel))
                        .setChecked(profile.has(YumiGhostController.VOICE)),
                "voice listen audio video голосовые прослушивание аудио видео golosovye голосові прослуховування "
                        + LocaleController.getString(R.string.YumiHideVoiceListen));
        addSearchable(items, UItem.asCheck(ID_STAY_OFFLINE, YumiLocale.getString(R.string.YumiStayOffline)).setChecked(profile.has(YumiGhostController.ONLINE)), "online offline status онлайн офлайн в сети не в сети vseti не в мережі");
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiGhostModeInfo)));

        String[] labels = weekdays();
        ArrayList<String> selectedDays = new ArrayList<>();
        for (int i = 0; i < 7; i++) if ((profile.days() & (1 << i)) != 0) selectedDays.add(labels[i]);
        final int schedulePosition = items.size();
        final String scheduleValue = selectedDays.isEmpty() ? YumiLocale.getString(R.string.YumiSleepTimerOff)
                : clock(profile.start()) + " – " + clock(profile.end());
        addSearchable(items, UItem.asButton(WEEK, LocaleController.getString(R.string.YumiGhostScheduleLabel), scheduleValue),
                "schedule weekly weekdays days time расписание график по дням дни время розклад графік за днями дні час "
                        + YumiLocale.getString(R.string.Schedule));
        if (!selectedDays.isEmpty()) items.add(UItem.asShadow(android.text.TextUtils.join(" · ", selectedDays)));
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiGhostExceptions)));
        items.add(UItem.asButton(ADD, R.drawable.msg_add, LocaleController.getString(R.string.YumiGhostAddExceptionLabel)));
        for (String value : profile.exceptions()) {
            long id;
            try { id = Long.parseLong(value); } catch (NumberFormatException ignored) { continue; }
            String title = DialogObject.getName(currentAccount, id);
            UItem row = UItem.asButton(REMOVE, R.drawable.msg_delete,
                    android.text.TextUtils.isEmpty(title) ? value : title);
            row.object = id;
            items.add(row);
        }
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiExceptionInfo)));
        presentAdvancedRows(items, profilePosition, timerPosition, schedulePosition, name, deadline,
                scheduleValue, selectedDays);

        // --- 2. Anti-Delete ---
        boolean antiDeleteEnabled = YumiConfig.isAntiDeleteEnabled();
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionAntiDelete)));
        addSearchable(items, UItem.asCheck(ID_ANTI_DELETE, LocaleController.getString(R.string.YumiAntiDelete)).setChecked(antiDeleteEnabled), "anti delete deleted messages антиудаление удаленные сообщения видалені повідомлення udalennye");
        UItem saveDeletedMedia = UItem.asCheck(ID_SAVE_DELETED_MEDIA,
                YumiLocale.getString(R.string.YumiSaveDeletedMedia))
                .setChecked(YumiConfig.isSaveDeletedMediaEnabled())
                .setEnabled(antiDeleteEnabled);
        addSearchable(items, saveDeletedMedia,
                "deleted media save удаленные медиа файлы видалені медіа зберігання");
        if (!antiDeleteEnabled) items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiEnableAntiDeleteFirst)));
        addSearchable(items, UItem.asButton(ID_DELETED_RETENTION, LocaleController.getString(R.string.YumiDeletedRetention), YumiConfig.getDeletedRetentionDays() + " " + LocaleController.getString(R.string.YumiDays)), "retention storage срок хранения архив хранить сколько дней строк зберігання зберігати скільки днів термін");
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiDeletedRetentionInfo)));
        addSearchable(items, UItem.asButton(ID_DELETED_ARCHIVE, R.drawable.msg_delete, YumiLocale.getString(R.string.YumiDeletedArchive)), "deleted archive удаленные сообщения архив поиск");
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSaveDeletedMediaInfo)));

        // --- 3. View-Once (Disappearing) Media ---
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionSecretMedia)));
        addSearchable(items, UItem.asCheck(ID_SAVE_SECRET_MEDIA, YumiLocale.getString(R.string.YumiSaveSecretMedia)).setChecked(YumiConfig.isSaveSecretMediaEnabled()), "secret view once disappearing media save gallery одноразовые медиа одноразові медіа фото видео відео галерея odnorazovye");
        var gallery = new org.telegram.messenger.yumigram.YumiGallery(currentAccount);
        addSearchable(items, UItem.asCheck(PHOTO, YumiLocale.getString(R.string.YumiArchivePhotos)).setChecked(gallery.type(false)), "photo photos image picture одноразовые фото фотографии галерея фото зображення збереження");
        addSearchable(items, UItem.asCheck(VIDEO, YumiLocale.getString(R.string.YumiArchiveVideo)).setChecked(gallery.type(true)), "video videos movie одноразовые видео ролик галерея відео збереження");
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            String autoSaveChatCount = YumiLocale.formatString("YumiAutoChatsCount", R.string.YumiAutoChatsCount,
                    gallery.chats().size());
            addSearchable(items, UItem.asButton(AUTO_ADD, R.drawable.msg_add,
                            YumiLocale.getString(R.string.YumiAutoChats), autoSaveChatCount),
                    "auto autosave automatic save selected chats automatically автосохранение автоматически автосохранить выбранные чаты автозбереження автоматичне збереження вибрані чати");
            for (String key : gallery.chats()) {
                long id;
                try { id = Long.parseLong(key); } catch (NumberFormatException ignored) { continue; }
                String title = DialogObject.getName(currentAccount, id);
                UItem row = UItem.asButton(AUTO_REMOVE, R.drawable.msg_delete, android.text.TextUtils.isEmpty(title) ? key : title);
                row.object = id;
                items.add(row);
            }
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiExportInfo)));
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            String storageValue = galleryStats == null
                    ? YumiLocale.getString(R.string.Loading)
                    : galleryStats.count == 0 ? YumiLocale.getString(R.string.YumiGalleryStorageEmpty)
                    : YumiLocale.formatString("YumiGalleryStorageValue", R.string.YumiGalleryStorageValue,
                            galleryStats.count, android.text.format.Formatter.formatFileSize(getContext(), galleryStats.bytes));
            addSearchable(items, UItem.asButton(ID_GALLERY_STORAGE, R.drawable.msg_gallery,
                    YumiLocale.getString(R.string.YumiGalleryStorage), storageValue),
                    "gallery storage occupied space used size место галерея занято розмір використано сховище");
        }
        addSearchable(items, UItem.asCheck(ID_SEND_SECRET_MEDIA_READ, YumiLocale.getString(R.string.YumiSendSecretMediaRead)).setChecked(YumiConfig.shouldSendSecretMediaRead()), "secret media read receipt одноразовые прочтение одноразові прочитання");
        addSearchable(items, UItem.asCheck(ID_ALLOW_SECRET_SCREENSHOTS, YumiLocale.getString(R.string.YumiAllowSecretScreenshots)).setChecked(YumiConfig.isAllowScreenshotsInSecretMedia()), "screenshots screenshot скриншоты скриншот знімки екрана skrinshoty");
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSendSecretMediaReadInfo)));

    }

    private void addSearchable(ArrayList<UItem> items, UItem item, String terms) {
        if (searchItemId == 0 && !textSearchMatched && !searchQuery.isEmpty()
                && org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(
                        searchQuery, terms + " " + (item.text == null ? "" : item.text.toString())
                                + " " + YumiLocale.getString(R.string.YumiSectionGhost))) {
            searchTargetPosition = items.size();
            textSearchMatched = true;
        }
        items.add(item);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (!ensureSettingsAccountCurrent()) return;
        if (item.id == ADVANCED) {
            advancedExpanded = !Boolean.TRUE.equals(advancedExpanded);
            updateList();
            return;
        }
        YumiGhostController profile = YumiGhostController.forAccount(currentAccount);
        switch (item.id) {
            case PROFILE:
                int currentMask = profile.mask();
                int selectedProfile = currentMask == YumiGhostController.FULL ? 0
                        : currentMask == YumiGhostController.READING ? 1 : 2;
                final int[] pendingProfile = {selectedProfile};
                new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiPrivacyProfile))
                        .setSingleChoiceItems(new String[]{YumiLocale.getString(R.string.YumiFull),
                                YumiLocale.getString(R.string.YumiReading), YumiLocale.getString(R.string.YumiCustom)},
                                selectedProfile, (d, i) -> pendingProfile[0] = i)
                        .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                        .setPositiveButton(YumiLocale.getString(R.string.Apply), (d, i) -> {
                            if (!ensureSettingsAccountCurrent()) return;
                            int choice = pendingProfile[0];
                            profile.preset(choice == 0 ? YumiGhostController.FULL
                                    : choice == 1 ? YumiGhostController.READING : profile.custom());
                            updateList();
                        }).show();
                break;
            case TIMER:
                int[] minutes = {15, 60, 480};
                String[] choices = new String[4];
                choices[0] = YumiLocale.getString(R.string.YumiGhost15Minutes);
                choices[1] = YumiLocale.getString(R.string.YumiGhost1Hour);
                choices[2] = YumiLocale.getString(R.string.YumiGhost8Hours);
                choices[3] = YumiLocale.getString(R.string.YumiCustom);
                new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiTemporary))
                        .setItems(choices, (d, i) -> {
                            if (!ensureSettingsAccountCurrent()) return;
                            if (i == 3) {
                                Calendar now = Calendar.getInstance();
                                pick(now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE), R.string.YumiUntil, time -> {
                                    if (!ensureSettingsAccountCurrent()) return;
                                    Calendar until = Calendar.getInstance();
                                    until.set(Calendar.HOUR_OF_DAY, time / 60);
                                    until.set(Calendar.MINUTE, time % 60);
                                    until.set(Calendar.SECOND, 0);
                                    until.set(Calendar.MILLISECOND, 0);
                                    if (until.getTimeInMillis() <= System.currentTimeMillis()) until.add(Calendar.DAY_OF_MONTH, 1);
                                    profile.enable(true, until.getTimeInMillis());
                                    updateList();
                                });
                            } else {
                                profile.enable(true, System.currentTimeMillis() + minutes[i] * 60000L);
                                updateList();
                            }
                        }).show();
                break;
            case WEEK:
                boolean[] days = new boolean[7];
                for (int i = 0; i < 7; i++) days[i] = (profile.days() & (1 << i)) != 0;
                new AlertDialog.Builder(getParentActivity()).setTitle(LocaleController.getString(R.string.YumiGhostScheduleLabel))
                        .setMultiChoiceItems(weekdays(), days, (d, i, checked) -> days[i] = checked)
                        .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                        .setPositiveButton(YumiLocale.getString(R.string.Continue), (d, i) -> {
                            if (!ensureSettingsAccountCurrent()) return;
                            int bits = 0;
                            for (int j = 0; j < days.length; j++) if (days[j]) bits |= 1 << j;
                            final int week = bits;
                            if (week == 0) {
                                profile.schedule(0, profile.start(), profile.end());
                                updateList();
                                return;
                            }
                            pick(profile.start(), R.string.YumiFrom, start -> {
                                if (!ensureSettingsAccountCurrent()) return;
                                pick(profile.end(), R.string.YumiUntil, end -> {
                                    if (!ensureSettingsAccountCurrent()) return;
                                    profile.schedule(week, start, end);
                                    updateList();
                                });
                            });
                        }).show();
                break;
            case PHOTO:
            case VIDEO:
                new org.telegram.messenger.yumigram.YumiGallery(currentAccount).toggle(item.id == VIDEO);
                updateList();
                break;
            case AUTO_REMOVE:
                new org.telegram.messenger.yumigram.YumiGallery(currentAccount).select((Long)item.object, false);
                updateList();
                break;
            case AUTO_ADD:
            case ADD:
                Bundle args = new Bundle();
                args.putBoolean("onlySelect", true);
                args.putBoolean("checkCanWrite", false);
                args.putBoolean("allowEncryptedChats", item.id == ADD);
                args.putBoolean("allowGlobalSearch", false);
                DialogsActivity picker = new DialogsActivity(args);
                picker.setDelegate((fragment, ids, message, param, notify, date, repeat, topics) -> {
                    if (!ensureSettingsAccountCurrent() || fragment.getCurrentAccount() != currentAccount) return false;
                    for (org.telegram.messenger.MessagesStorage.TopicKey key : ids) {
                        if (item.id == AUTO_ADD) new org.telegram.messenger.yumigram.YumiGallery(currentAccount).select(key.dialogId, true);
                        else profile.exclude(key.dialogId, true);
                    }
                    fragment.finishFragment();
                    updateList();
                    return true;
                });
                presentFragment(picker);
                break;
            case REMOVE:
                profile.exclude((Long) item.object, false);
                updateList();
                break;
            case ID_GHOST_MODE:
                boolean ghost = !profile.active();
                profile.enable(ghost, 0);
                updateList();
                break;
            case ID_HIDE_READ:
                profile.set(YumiGhostController.READ, !profile.has(YumiGhostController.READ));
                updateList();
                break;
            case ID_HIDE_TYPING:
                profile.set(YumiGhostController.TYPING, !profile.has(YumiGhostController.TYPING));
                updateList();
                break;
            case ID_HIDE_STORIES_SEEN:
                profile.set(YumiGhostController.STORY, !profile.has(YumiGhostController.STORY));
                updateList();
                break;
            case ID_HIDE_VOICE_LISTEN:
                profile.set(YumiGhostController.VOICE, !profile.has(YumiGhostController.VOICE));
                updateList();
                break;
            case ID_STAY_OFFLINE:
                profile.set(YumiGhostController.ONLINE, !profile.has(YumiGhostController.ONLINE));
                updateList();
                break;
            case ID_ANTI_DELETE:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "anti_delete", !YumiConfig.isAntiDeleteEnabled());
                updateList();
                break;
            case ID_SAVE_DELETED_MEDIA:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "save_deleted_media", !YumiConfig.isSaveDeletedMediaEnabled());
                updateList();
                break;
            case ID_DELETED_ARCHIVE:
                presentFragment(new YumiDeletedArchiveActivity());
                break;
            case ID_DELETED_RETENTION:
                int currentDays = YumiConfig.getDeletedRetentionDays();
                int nextDays = currentDays < 7 ? 7 : currentDays < 30 ? 30 : currentDays < 90 ? 90 : currentDays < 365 ? 365 : 7;
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setDeletedRetentionDays(nextDays);
                updateList();
                break;
            case ID_SAVE_SECRET_MEDIA:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "save_secret_media", !YumiConfig.isSaveSecretMediaEnabled());
                updateList();
                break;
            case ID_GALLERY_STORAGE:
                presentFragment(new YumiGalleryStorageActivity());
                break;
            case ID_SEND_SECRET_MEDIA_READ:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "send_secret_media_read", !YumiConfig.shouldSendSecretMediaRead());
                updateList();
                break;
            case ID_ALLOW_SECRET_SCREENSHOTS:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "allow_secret_screenshots", !YumiConfig.isAllowScreenshotsInSecretMedia());
                updateList();
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (!ensureSettingsAccountCurrent()) return true;
        return false;
    }

    private boolean ensureSettingsAccountCurrent() {
        if (settingsOwner != 0 && currentAccount == org.telegram.messenger.UserConfig.selectedAccount
                && currentAccount >= 0 && currentAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && settingsOwner == org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId()) return true;
        if (getParentActivity() != null) {
            new AlertDialog.Builder(getParentActivity())
                    .setMessage(YumiLocale.getString(R.string.YumiSettingsAccountChanged))
                    .setPositiveButton(YumiLocale.getString(R.string.OK), null)
                    .show();
        }
        return false;
    }

    private String[] weekdays() {
        java.util.Locale locale = org.telegram.messenger.LocaleController.getInstance() == null
                ? java.util.Locale.getDefault() : org.telegram.messenger.LocaleController.getInstance().getCurrentLocale();
        if (locale == null) locale = java.util.Locale.getDefault();
        String[] names = new java.text.DateFormatSymbols(locale).getShortWeekdays();
        String[] labels = new String[7];
        for (int i = 0; i < 7; i++) labels[i] = names[(i + 1) % 7 + 1];
        return labels;
    }

    private String clock(int minutes) {
        return String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes / 60, minutes % 60);
    }

    private void pick(int initial, int title, java.util.function.IntConsumer accept) {
        TimePickerDialog picker = new TimePickerDialog(getParentActivity(),
                (view, hour, minute) -> {
                    if (ensureSettingsAccountCurrent()) accept.accept(hour * 60 + minute);
                }, initial / 60, initial % 60, true);
        picker.setTitle(YumiLocale.getString(title));
        picker.show();
    }

    @Override public void onResume() {
        super.onResume();
        refreshGalleryStats();
        updateList();
    }

    @Override public void onPause() {
        if (listView != null) listView.removeCallbacks(refreshTime);
        super.onPause();
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
            listView.removeCallbacks(refreshTime);
            YumiGhostController profile = YumiGhostController.forAccount(currentAccount);
            long now = System.currentTimeMillis();
            long delay = profile.days() != 0 ? 60000 - now % 60000 : Long.MAX_VALUE;
            if (profile.until() > now) delay = Math.min(delay, profile.until() - now);
            if (delay != Long.MAX_VALUE) listView.postDelayed(refreshTime, delay + 50);
        }
    }

    private void refreshGalleryStats() {
        if (android.os.Build.VERSION.SDK_INT < 29 || getContext() == null) return;
        int account = currentAccount;
        long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (galleryStatsAccount != account || galleryStatsOwner != owner) {
            galleryStatsAccount = account;
            galleryStatsOwner = owner;
            galleryStats = null;
            galleryStatsLoading = false;
            galleryStatsRequest++;
        }
        if (galleryStatsLoading) return;
        galleryStatsLoading = true;
        int request = ++galleryStatsRequest;
        galleryStatsOwner = owner;
        new org.telegram.messenger.yumigram.YumiGallery(account).loadStorageStats(stats -> {
            if (request != galleryStatsRequest) return;
            galleryStatsLoading = false;
            if (getContext() == null || account != currentAccount
                    || owner != org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) return;
            galleryStats = stats;
            updateList();
        });
    }
}
