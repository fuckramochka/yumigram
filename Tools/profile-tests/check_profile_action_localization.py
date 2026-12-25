#!/usr/bin/env python3
"""Check profile action XML, model exact strings-task binary and optionally audit a real APK."""
from pathlib import Path
import argparse
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile
import struct

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / "Tools"))
from check_apk_badge_localization import java_hash, read_dictionary, read_ids, read_member

KEYS = ("ProfileActionsMessage", "ProfileActionsCall", "ProfileActionsVideo",
        "ProfileButtonMute", "ProfileButtonUnmute", "YumiProfileMore",
        "ProfileActionsShare", "ProfileActionsStop", "BotShare", "DeleteAndBlock",
        "ProfileSendAGift", "EditInfo", "AddPhoto", "ProfileColorEdit",
        "ProfileUsernameEdit", "ProfileCopyLink", "ProfileUsernameSet",
        "Username", "UsernameAlso", "UsernameEmpty",
        "ProfileNotes", "ProfileNotesInfo", "DescriptionMore",
        "Copy", "TextCopied", "Edit", "Remove", "ProfileNotesRemoveTitle",
        "ProfileNotesRemoveText", "Delete", "Cancel", "EditContact", "Save", "AddNotes", "AddNotesInfo")
EXPECTED = {
    "en": ("Message", "Call", "Video", "Mute", "Unmute", "More",
           "Share", "Stop", "Share", "Delete and Block", "Send a Gift", "Edit Info", "Set new photo", "Change profile color", "Change Username", "Copy link to profile", "Set Username", "Username", "also %1$s", "None",
           "Notes", "only visible to you", "more", "Copy", "Text copied to clipboard", "Edit", "Remove", "Delete Note", "Are you sure you want to remove the note?", "Delete", "Cancel", "Edit Contact", "Save", "Add Notes...", "Notes are only visible to you."),
    "uk": ("Повідомлення", "Дзвінок", "Відео", "Вимк. звук", "Увімк. звук", "Ще",
           "Поділитися", "Зупинити", "Поділитися", "Видалити й заблокувати", "Надіслати подарунок", "Редагувати інформацію", "Встановити нове фото", "Змінити колір профілю", "Змінити ім’я користувача", "Копіювати посилання на профіль", "Встановити ім’я користувача", "Ім’я користувача", "також %1$s", "Немає",
           "Нотатки", "видно лише вам", "ще", "Копіювати", "Текст скопійовано в буфер обміну", "Редагувати", "Видалити", "Видалити нотатку", "Ви впевнені, що хочете видалити нотатку?", "Видалити", "Скасувати", "Редагувати контакт", "Зберегти", "Додати нотатку...", "Нотатки видно лише вам."),
    "ru": ("Сообщение", "Звонок", "Видео", "Выкл. звук", "Вкл. звук", "Ещё",
           "Поделиться", "Остановить", "Поделиться", "Удалить и заблокировать", "Отправить подарок", "Изменить информацию", "Установить новое фото", "Изменить цвет профиля", "Изменить имя пользователя", "Скопировать ссылку на профиль", "Установить имя пользователя", "Имя пользователя", "также %1$s", "Нет",
           "Заметки", "видны только вам", "ещё", "Копировать", "Текст скопирован в буфер обмена", "Редактировать", "Удалить", "Удалить заметку", "Вы уверены, что хотите удалить заметку?", "Удалить", "Отмена", "Редактировать контакт", "Сохранить", "Добавить заметку...", "Заметки видны только вам."),
    "de": ("Nachricht", "Anruf", "Video", "Stumm", "Ton an", "Mehr",
           "Teilen", "Stoppen", "Teilen", "Löschen und blockieren", "Geschenk senden", "Info bearbeiten", "Neues Foto festlegen", "Profilfarbe ändern", "Benutzernamen ändern", "Profillink kopieren", "Benutzernamen festlegen", "Benutzername", "auch %1$s", "Nicht festgelegt",
           "Notizen", "nur für dich sichtbar", "mehr", "Kopieren", "Text in die Zwischenablage kopiert", "Bearbeiten", "Entfernen", "Notiz löschen", "Möchtest du die Notiz wirklich löschen?", "Löschen", "Abbrechen", "Kontakt bearbeiten", "Speichern", "Notiz hinzufügen...", "Notizen sind nur für dich sichtbar."),
}
INPUT_FILES = ("strings.xml", "plugin_strings.xml", "yumigram_badges.xml",
               "yumigram_cache_copy.xml", "yumigram_pinned_return.xml")

def normalize(value):
    # TelegramStringsTask.normalizeXmlString.
    return value.replace("\\n", "\n").replace("\\", "").replace("&lt;", "<")

def rows(path):
    return [(node.attrib["name"], normalize("".join(node.itertext())))
            for node in ET.parse(path).getroot().findall("string")]

def read_locale(modules, code):
    merged, counts = {}, {}
    for module in modules:
        for basename in INPUT_FILES:
            path = root / module / "src/main/res" / ("values" if code == "en" else f"values-{code}") / basename
            if not path.exists():
                continue
            for name, value in rows(path):
                merged[name] = value
                counts[name] = counts.get(name, 0) + 1
    return merged, counts

def pack_model(values):
    # Mirrors TelegramStringsTask.generateLocalization/writeString/writeInt32.
    items = sorted((java_hash(name), value) for name, value in values.items())
    assert len(set(hash for hash, _ in items)) == len(items), "Hash collision"
    output = bytearray(struct.pack("<I", len(items)))
    for hash, value in items:
        raw = value.encode("utf-8")
        assert len(raw) < 1 << 24
        output += struct.pack("<I", hash)
        if len(raw) < 254:
            output.append(len(raw))
        else:
            output.append(254)
            output += len(raw).to_bytes(3, "little")
        output += raw
        output += bytes((-len(output)) % 4)
    return bytes(output)

def verify_values(dictionary, code):
    for key, expected in zip(KEYS, EXPECTED[code]):
        actual = dictionary.get(java_hash(key))
        assert actual == expected, f"{code}: {key}: {actual!r} != {expected!r}"

def check_visible_profile_routes():
    ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
    view = (ui / "Components/ProfileActionsView.java").read_text()
    profile = (ui / "ProfileActivity.java").read_text()
    bot = view.split("case MODE_BOT:", 1)[1].split("break;", 1)[0]
    assert "insertIfAvailable(out, KEY_SHARE)" in bot and "KEY_STOP" in bot
    assert "SHARE(R.string.ProfileActionsShare" in view and "STOP(R.string.ProfileActionsStop" in view
    assert "actionsView.set(ProfileActionsView.KEY_GIFT, giftAction" in profile
    assert "!(isProfileV2User() && actionsView.mode == ProfileActionsView.MODE_USER)" in profile
    assert "otherItem.addSubItem(gift_premium, R.drawable.msg_gift_premium, LocaleController.getString(R.string.ProfileSendAGift))" in profile
    assert profile.count("actionsView.set(ProfileActionsView.KEY_GIFT, gift);") == 2
    for prefix in profile.split("actionsView.set(ProfileActionsView.KEY_GIFT, gift);")[:-1]:
        assert "if (chatId != 0)" in prefix[-600:], "Late gift setter must be chat-only"
    assert "otherItem.addSubItem(share, R.drawable.msg_share, LocaleController.getString(R.string.BotShare))" in profile
    assert "otherItem.addSubItem(block_contact, R.drawable.msg_block2, LocaleController.getString(R.string.DeleteAndBlock))" in profile
    own = profile.split("private void createActionBarMenu(boolean animated)", 1)[1].split("selfUser = true;", 1)[0]
    for key in ("EditInfo", "AddPhoto", "ProfileColorEdit", "ProfileUsernameEdit", "ProfileCopyLink"):
        assert f"R.string.{key}" in own
    assert "if (UserObject.isUserSelf(user))" in own
    assert "linkItem.setVisibility(UserObject.getPublicUsername(user) != null ? View.VISIBLE : View.GONE);" in profile
    assert "setUsernameItem.setText(hasUsername ? getString(R.string.ProfileUsernameEdit) : getString(R.string.ProfileUsernameSet));" in profile
    position = profile.split("private void updateActionsPosition()", 1)[1].split("actionsView.setVisibility(View.VISIBLE);", 1)[0]
    assert "if (isProfileV2User() && myProfile)" in position and "actionsView.setVisibility(View.GONE);" in position
    # R6 USER_V2 also reaches the username labels in the self settings route
    # (self && !myProfile), not only the separate own-profile menu.
    assert "return getProfileLayout() == ProfileLayoutSelector.Layout.USER_V2;" in profile
    selector = (root / "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/ProfileLayoutSelector.java").read_text()
    assert "if (userId != 0)" in selector and "return userProfileV2Enabled ? Layout.USER_V2 : Layout.LEGACY;" in selector
    settings = profile.split("if (UserObject.isUserSelf(user) && !myProfile) {")
    assert any("setUsernameRow = rowCount++;" in piece[:1300] for piece in settings[1:])
    username = profile.split("} else if (position == usernameRow) {")
    assert any("detailCell.setProfileV2Username(text, value, alsoUsernamesString(username, usernames, null), divider);" in piece
               and "value = LocaleController.getString(R.string.Username);" in piece for piece in username[1:])
    own_username = profile.split("} else if (position == setUsernameRow) {")
    assert any("R.string.UsernameEmpty" in piece and "R.string.Username" in piece and "detailCell.setProfileV2Username(text, value," in piece
               for piece in own_username[1:])
    alias = profile.split("private CharSequence alsoUsernamesString(", 1)[1].split("private final HashMap", 1)[0]
    assert 'String string = getString(R.string.UsernameAlso);' in alias and 'final String toFind = "%1$s";' in alias
    assert 'finalString.replace(index, index + toFind.length(), usernames);' in alias
    # The R8 note preview is a real separate footer, not a generated mock.
    note = profile.split("detailCell.setProfileV2Note(", 1)[1].split("} else {", 1)[0]
    assert "getString(R.string.ProfileNotes)" in note and "getString(R.string.ProfileNotesInfo)" in note
    detail = (ui / "Cells/TextDetailCell.java").read_text()
    binder = detail.split("public void setProfileV2Note(", 1)[1].split("private void clearProfileV2Note", 1)[0]
    assert "showMoreTextView.setText(LocaleController.getString(org.telegram.messenger.R.string.DescriptionMore));" in binder
    assert "showMoreTextView.setOnClickListener" in binder and "profileV2NoteExpandAction.run()" in binder
    assert "setProfileV2NoteMoreVisible(profileV2NotePreview);" in detail
    more_visibility = detail.split("private void setProfileV2NoteMoreVisible(boolean visible)", 1)[1].split("private void clearProfileV2Note", 1)[0]
    assert "showMoreTextView.setVisibility(visible ? VISIBLE : GONE);" in more_visibility
    assert "showMoreTextView.setClickable(visible);" in more_visibility
    menu = profile.split("private boolean editNotes(", 1)[1].split("private boolean editRow(", 1)[0]
    for key in ("Copy", "TextCopied", "Edit", "Remove", "ProfileNotesRemoveTitle", "ProfileNotesRemoveText", "Delete", "Cancel"):
        assert "R.string." + key in menu
    assert 'args.putBoolean("focus_notes", true);' in menu
    assert 'presentFragment(new ContactAddActivity(args, resourcesProvider));' in menu
    editor = (ui / "ContactAddActivity.java").read_text()
    assert 'focusNotes = getArguments().getBoolean("focus_notes", false);' in editor
    assert "simpleActionBar.setTitle(getString(R.string.EditContact));" in editor
    assert "getString(addContact ? R.string.Create : R.string.Save)" in editor
    assert "noteField = new EditTextCell(context, getString(R.string.AddNotes)" in editor
    assert "items.add(UItem.asShadow(getString(R.string.AddNotesInfo)));" in editor
    print("PASS: actual bot/other-user/own/username routes plus R8 note preview, edit menu, delete confirmation and focus-notes editor")

def check_xml_and_pack():
    check_visible_profile_routes()
    plugin = (root / "buildSrc/src/main/kotlin/org/telegram/plugin/TelegramBuildAppPlugin.kt").read_text()
    assert 'include("values-*/strings.xml", "values-*/plugin_strings.xml", "values-*/yumigram_badges.xml")' in plugin
    packer = (root / "buildSrc/src/main/kotlin/org/telegram/tasks/TelegramStringsTask.kt").read_text()
    for invariant in ("name.hashCode()", "Integer.compareUnsigned(first.hash, second.hash)",
                      "writeInt32(output, entries.size)", "if (length < 254)", "while (totalSize % 4 != 0)"):
        assert invariant in packer, f"Recheck model: packer changed {invariant}"
    for app in ("TMessagesProj_AppStandalone", "TMessagesProj_AppTests"):
        modules = ("TMessagesProj", app)
        for code, labels in EXPECTED.items():
            values, counts = read_locale(modules, code)
            for key, expected in zip(KEYS, labels):
                assert counts.get(key) == 1, f"{app}/{code}: {key} missing or duplicated"
                assert values[key] == expected, f"{app}/{code}: {key}: unexpected value"
                if key == "UsernameAlso":
                    assert values[key].count("%1$s") == 1
                    assert "%" not in values[key].replace("%1$s", "")
                    assert values[key].replace("%1$s", "@sample_a, @sample_b").endswith("@sample_a, @sample_b")
                else:
                    assert "%" not in values[key]
                assert not any(ch in values[key] for ch in '\\<>"\'')
                assert not values[key].startswith(("@", "?"))
                if key in ("ProfileNotes", "ProfileNotesInfo", "DescriptionMore", "Copy", "TextCopied",
                            "Edit", "Remove", "ProfileNotesRemoveTitle", "ProfileNotesRemoveText", "Delete",
                            "Cancel", "EditContact", "Save", "AddNotes", "AddNotesInfo"):
                    assert "\n" not in values[key] and "\r" not in values[key]
                    assert values[key] == values[key].strip()
                assert 0 < len(values[key].encode("utf-8")) < 254
            data = pack_model(values)
            # Existing repo APK reader independently parses the modeled binary.
            decoded = read_dictionary(data)
            assert len(decoded) == len(values)
            verify_values(decoded, code)
            print(f"{app}/{code}: {len(values)} entries, {len(data)} bytes; {len(KEYS)}/{len(KEYS)} profile labels")
    print(f"PASS: {2*len(EXPECTED)*len(KEYS)} exact source/model-serialized label checks across both APK variants")

def audit_apk(path):
    with ZipFile(path) as archive:
        ids = read_ids(read_member(archive, "assets/string_resource_ids.bin"))
        for key in KEYS:
            assert len(ids.get(java_hash(key), ())) == 1, f"No unique numeric resource binding: {key}"
        for code in EXPECTED:
            verify_values(read_dictionary(read_member(archive, f"assets/localization_{code}.bin")), code)
    print(f"PASS: real APK {len(EXPECTED)*len(KEYS)} exact label values and {len(KEYS)} unique resource bindings")

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", type=Path, help="Optional locally built, exact candidate APK")
    args = parser.parse_args()
    check_xml_and_pack()
    if args.apk:
        audit_apk(args.apk)
    else:
        print("NOTE: format-compatible model only; actual Gradle package/APK not built")
