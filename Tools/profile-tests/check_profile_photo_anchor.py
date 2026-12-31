#!/usr/bin/env python3
"""Replay actual ProfileActivity's PhotoViewer selection/anchor methods using view fixtures.

The outer LaunchActivity content is deliberately hidden by PhotoViewer at opacity 255;
the current profile's local geometry remains available for the closing zoom.
This is a host regression rather than an Android rendering test.
"""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
profile = normalize_tl_fixture_names((ui / "ProfileActivity.java").read_text())
gallery = normalize_tl_fixture_names((ui / "Components/ProfileGalleryView.java").read_text())
viewer = normalize_tl_fixture_names((ui / "PhotoViewer.java").read_text())
launch = normalize_tl_fixture_names((ui / "LaunchActivity.java").read_text())


def extract(source, signature):
    start = source.index(signature)
    brace = source.index("{", start)
    level = 0
    for end in range(brace, len(source)):
        if source[end] == "{":
            level += 1
        elif source[end] == "}":
            level -= 1
            if level == 0:
                return source[start:end + 1]
    raise AssertionError("Missing method end: " + signature)


assert "provider.getPlaceForPhoto(messageObject, fileLocation, index, true, false)" in viewer
assert "placeProvider.getPlaceForPhoto(currentMessageObject, getFileLocation(currentFileLocation), currentIndex, true, true)" in viewer
assert "activityVisibilityController.setHidden(!allowDrawContent)" in viewer
assert "frameLayout.setVisibility(reasonsToHideMainContent > 0 ? View.GONE : View.VISIBLE)" in launch
assert "currentAccount = UserConfig.selectedAccount;" in viewer
assert "avatarsDialogId = object != null ? object.dialogId : 0;" in viewer
assert "if (imageLocation == null && avatarsDialogId != 0)" in viewer
methods = "\n".join(extract(profile, signature) for signature in (
    "private boolean isCurrentProfileV2PhotoContext()",
    "private boolean isProfileV2PhotoAnchorReady()",
    "private boolean isVisibleProfilePhotoAnchor(",
    "private boolean isProfileV2PhotoCarouselReady()",
    "private boolean isProfileV2NormalAvatarReady()",
    "public PhotoViewer.PlaceProviderObject getPlaceForPhoto(",
    "public void willHidePhotoViewer()",
    "private void openAvatar(boolean ignoreDragging)",
)).replace("ProfileActivity.this", "ProfilePhotoAnchorCheck.this")
getter = extract(gallery, "public BackupImageView getCurrentItemView()")

fixture = r"""
import java.util.ArrayList;
import java.util.List;

public final class ProfilePhotoAnchorCheck {
    static class View {
        static final int VISIBLE = 0, GONE = 8;
        View parent;
        boolean attached = true;
        int visibility = VISIBLE, width = 100, height = 100, x = 100, y = 70;
        float alpha = 1f, scaleX = 1f, scaleY = 1f;
        int getVisibility() { return visibility; }
        float getAlpha() { return alpha; }
        float getScaleX() { return scaleX; }
        float getScaleY() { return scaleY; }
        int getWidth() { return width; }
        int getHeight() { return height; }
        boolean isAttachedToWindow() { return attached; }
        View getParent() { return parent; }
        void getLocationInWindow(int[] out) { out[0] = x; out[1] = y; }
    }
    static class ImageReceiver {
        boolean visible = true;
        Object getBitmapSafe() { return this; }
        int getRoundRadius(boolean scaled) { return 50; }
        void setVisible(boolean v, boolean invalidate) { visible = v; }
    }
    static class BackupImageView extends View {
        ImageReceiver receiver = new ImageReceiver();
        ImageReceiver getImageReceiver() { return receiver; }
    }
    static class MessageObject {}
    static class TLRPC {
        static class FileLocation {
            int local_id, dc_id = 2;
            long volume_id = 10;
            FileLocation(int id) { local_id = id; }
        }
        static class VideoSize {}
        static class Photo {
            long id;
            ArrayList<VideoSize> video_sizes = new ArrayList<>();
        }
        static class TL_photo extends Photo {}
        static class ProfilePhoto {
            FileLocation photo_big;
            long photo_id;
            int dc_id = 2;
            boolean personal;
            ProfilePhoto(FileLocation f) { photo_big = f; photo_id = f.local_id; }
        }
        static class User { ProfilePhoto photo; }
        static class Chat { ProfilePhoto photo; }
        static class UserFull { Photo personal_photo, profile_photo, fallback_photo; }
        static class ChatFull { Photo chat_photo; }
    }
    static class ImageLocation {
        TLRPC.FileLocation location;
        int dc_id;
        ImageLocation(TLRPC.FileLocation f) { location = f; dc_id = f.dc_id; }
        static ImageLocation getForPhoto(TLRPC.VideoSize v, TLRPC.Photo p) {
            return new ImageLocation(new TLRPC.FileLocation((int) p.id + 100));
        }
    }
    static class FileLoader {
        static TLRPC.VideoSize getClosestVideoSizeWithSize(List<TLRPC.VideoSize> sizes, int target) {
            return sizes.get(0);
        }
    }
    static class PhotoViewer {
        static class PlaceProviderObject {
            int viewX, viewY, size, radius;
            View parentView;
            ImageReceiver imageReceiver;
            long dialogId;
            Object thumb;
            float scale;
            boolean canEdit, fadeIn, keepImageReceiverVisible;
        }
        static final PhotoViewer instance = new PhotoViewer();
        static PhotoViewer getInstance() { return instance; }
        ProfilePhotoAnchorCheck owner;
        TLRPC.FileLocation openedFile;
        ImageLocation openedImage, openedVideo;
        PlaceProviderObject place;
        int opens;
        void setParentActivity(ProfilePhotoAnchorCheck f) { owner = f; }
        void openPhotoWithVideo(TLRPC.FileLocation file, ImageLocation image, ImageLocation video, Object provider) {
            openedFile = file;
            openedImage = image;
            openedVideo = video;
            opens++;
            place = owner.getPlaceForPhoto(null, file, 0, true, false);
        }
    }
    static class ProfileGalleryView extends View {
        final ArrayList<ImageLocation> images = new ArrayList<>();
        final ArrayList<TLRPC.Photo> photos = new ArrayList<>();
        final ArrayList<BackupImageView> items = new ArrayList<>();
        int current;
        boolean selectionBlocked, missingItem;
        int getRealCount() { return images.size(); }
        int getRealPosition() { return current; }
        ImageLocation getRealImageLocation(int i) { return i < images.size() ? images.get(i) : null; }
        TLRPC.Photo getPhoto(int i) { return i < photos.size() ? photos.get(i) : null; }
        int positionChanges;
        void setCurrentRealPosition(int i, boolean smooth) {
            positionChanges++;
            if (!selectionBlocked) current = i;
        }
        BackupImageView getCurrentItemView() { return missingItem ? null : items.get(current); }
    }
    static class UserConfig { static int selectedAccount; long clientUserId = 42; }
    static class MessagesController {
        TLRPC.User user = new TLRPC.User();
        TLRPC.Chat chat = new TLRPC.Chat();
        TLRPC.User getUser(long id) { return user; }
        TLRPC.Chat getChat(long id) { return chat; }
    }
    static class Animator { boolean running; boolean isRunning() { return running; } }
    static class RecyclerView { static final int SCROLL_STATE_DRAGGING = 1; }
    static class ListView { int scrollState; int getScrollState() { return scrollState; } }

    final View outerWindow = new View();
    View fragmentView = new View(), avatarContainer = new View(), header = new View();
    BackupImageView avatarImage = new BackupImageView();
    ProfileGalleryView avatarsViewPager = new ProfileGalleryView();
    float headerTitlesAlpha = 1f, pullUpProgress;
    boolean openAnimationInProgress, transitionAnimationInProress, isPulledDown, v2 = true;
    Animator expandAnimator = new Animator();
    int currentAccount;
    long userId = 42, chatId;
    final UserConfig config = new UserConfig();
    final MessagesController messages = new MessagesController();
    final TLRPC.UserFull userInfo = new TLRPC.UserFull();
    final TLRPC.ChatFull chatInfo = new TLRPC.ChatFull();
    final ListView listView = new ListView();
    final Object provider = this;
    final TLRPC.FileLocation primary = new TLRPC.FileLocation(1);
    final TLRPC.FileLocation historical = new TLRPC.FileLocation(2);
    UserConfig getUserConfig() { return config; }
    MessagesController getMessagesController() { return messages; }
    boolean isProfileV2User() { return v2; }

    ProfilePhotoAnchorCheck() {
        UserConfig.selectedAccount = 0;
        fragmentView.parent = outerWindow;
        fragmentView.x = fragmentView.y = 0;
        fragmentView.width = 360; fragmentView.height = 780;
        header.parent = fragmentView; header.width = 360; header.height = 500;
        avatarContainer.parent = header; avatarContainer.scaleX = avatarContainer.scaleY = 1.2f;
        avatarImage.parent = avatarContainer;
        avatarsViewPager.parent = header; avatarsViewPager.width = 360; avatarsViewPager.height = 360;
        avatarsViewPager.x = avatarsViewPager.y = 0; avatarsViewPager.visibility = View.GONE;
        messages.user.photo = new TLRPC.ProfilePhoto(primary);
        userInfo.profile_photo = new TLRPC.TL_photo();
        userInfo.profile_photo.id = 1;
        for (TLRPC.FileLocation f : new TLRPC.FileLocation[]{primary, historical}) {
            avatarsViewPager.images.add(new ImageLocation(f));
            TLRPC.Photo photo = new TLRPC.TL_photo();
            photo.id = f.local_id;
            photosAdd(photo);
            BackupImageView item = new BackupImageView();
            item.parent = avatarsViewPager; item.x = item.y = 0;
            item.width = 360; item.height = 360;
            avatarsViewPager.items.add(item);
        }
        avatarsViewPager.photos.get(1).video_sizes.add(new TLRPC.VideoSize());
    }
    void photosAdd(TLRPC.Photo p) { avatarsViewPager.photos.add(p); }
    void expanded() {
        isPulledDown = true;
        avatarContainer.visibility = View.GONE;
        avatarsViewPager.visibility = View.VISIBLE;
    }
    void normal() {
        isPulledDown = false;
        avatarContainer.visibility = View.VISIBLE;
        avatarsViewPager.visibility = View.GONE;
    }
    PhotoViewer.PlaceProviderObject anchor(TLRPC.FileLocation f, boolean close) {
        return getPlaceForPhoto(null, f, 0, true, close);
    }
    static int checks;
    static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        checks++;
    }
"""
cases = r"""
    static void testRestingAndOuterHidden() {
        for (int[] size : new int[][] {{360,780},{780,360},{320,640},{640,320}}) {
            ProfilePhotoAnchorCheck f = new ProfilePhotoAnchorCheck();
            f.fragmentView.width = size[0]; f.fragmentView.height = size[1];
            PhotoViewer.PlaceProviderObject opened = f.anchor(f.primary, false);
            check(opened != null && opened.parentView == f.avatarImage && opened.scale == 1.2f,
                    "resting V2 opens to actual 120dp avatar");
            check(!opened.fadeIn && !opened.keepImageReceiverVisible && opened.radius == 50,
                    "normal avatar uses zoom rather than fades");
            // PhotoViewer sets the outer window GONE while the opaque overlay covers it.
            f.outerWindow.visibility = View.GONE;
            f.avatarImage.receiver.visible = false;
            PhotoViewer.PlaceProviderObject closing = f.anchor(f.primary, true);
            check(closing != null && closing.parentView == f.avatarImage && closing.scale == 1.2f,
                    "closing has retained local anchor despite hidden outer activity and receiver");
            check(!closing.fadeIn, "closing zooms into visible profile subtree");
            f.willHidePhotoViewer();
            check(f.avatarImage.receiver.visible, "receiver restored on close");
        }
    }
    static void testCarouselAndOpenSelection() {
        ProfilePhotoAnchorCheck f = new ProfilePhotoAnchorCheck();
        f.avatarsViewPager.current = 1; // previously browsed history, but gallery hidden now
        f.openAvatar(false);
        check(PhotoViewer.instance.openedFile == f.primary && PhotoViewer.instance.openedImage == null,
                "normal avatar opens primary, not stale hidden gallery page");
        check(PhotoViewer.instance.place.parentView == f.avatarImage, "normal open uses primary anchor");
        check(f.anchor(f.historical, true) == null, "historical photo never closes into unrelated primary");
        f.expanded();
        f.openAvatar(false);
        check(PhotoViewer.instance.openedFile == f.historical && PhotoViewer.instance.openedImage.location == f.historical,
                "expanded carousel opens actually selected photo");
        check(PhotoViewer.instance.openedVideo != null, "expanded historical video remains selected");
        f.outerWindow.visibility = View.GONE;
        PhotoViewer.PlaceProviderObject historical = f.anchor(f.historical, true);
        check(historical != null && historical.parentView == f.avatarsViewPager.items.get(1)
                && historical.scale == 1f && historical.keepImageReceiverVisible && !historical.fadeIn,
                "expanded carousel closes into exact historical page, not avatar");
        PhotoViewer.PlaceProviderObject primary = f.anchor(f.primary, true);
        check(primary != null && primary.parentView == f.avatarsViewPager.items.get(0)
                && f.avatarsViewPager.current == 0, "closing resolves exact active carousel position");
        f.avatarsViewPager.selectionBlocked = true;
        check(f.anchor(f.historical, true) == null, "wrong carousel selection cannot anchor another photo");
        f.avatarsViewPager.selectionBlocked = false;
        f.avatarsViewPager.missingItem = true;
        check(f.anchor(f.primary, true) == null, "missing carousel view doesn't anchor hidden avatar");
        final int opens = PhotoViewer.instance.opens;
        f.openAvatar(false);
        check(PhotoViewer.instance.opens == opens, "missing carousel page never opens a blank viewer");
    }
    static void testInvalidAndTransitionStates() {
        ProfilePhotoAnchorCheck f = new ProfilePhotoAnchorCheck();
        f.openAnimationInProgress = true;
        check(f.anchor(f.primary, true) == null, "opening transition no unstable anchor");
        f.openAnimationInProgress = false;
        f.transitionAnimationInProress = true;
        check(f.anchor(f.primary, true) == null, "fragment transition no unstable anchor");
        f.transitionAnimationInProress = false;
        f.expanded();
        f.expandAnimator.running = true;
        check(f.anchor(f.historical, true) == null, "expanding animation no unstable gallery anchor");
        int transitionOpens = PhotoViewer.instance.opens;
        f.openAvatar(true);
        check(PhotoViewer.instance.opens == transitionOpens, "rapid expansion doesn't open blank primary viewer");
        f.normal();
        check(f.anchor(f.primary, true) == null, "collapsing animation no premature avatar anchor");
        f.expandAnimator.running = false;
        check(f.anchor(f.primary, true) != null, "settled avatar recovers anchor");
        f.expanded();
        f.avatarsViewPager.alpha = 0f;
        check(f.anchor(f.primary, true) == null, "transparent gallery no wrong fallback");
        f.normal();
        f.headerTitlesAlpha = 0f;
        check(f.anchor(f.primary, true) == null, "manually faded header no invisible anchor");
        f.headerTitlesAlpha = 1f;
        f.pullUpProgress = 1f;
        check(f.anchor(f.primary, true) == null, "collapsed avatar no offscreen anchor");
        f.pullUpProgress = 0f;
        f.avatarImage.y = -500;
        check(f.anchor(f.primary, true) == null, "view geometrically outside profile no anchor");
        f.avatarImage.y = 70;
        f.header.alpha = 0f;
        check(f.anchor(f.primary, true) == null, "hidden in-profile parent no anchor");
        f.header.alpha = 1f;
        f.avatarImage.attached = false;
        check(f.anchor(f.primary, true) == null, "detached anchor rejected");
        f.avatarImage.attached = true;
        f.currentAccount = 1;
        check(f.anchor(f.primary, true) == null, "other account anchor rejected");
        int opens = PhotoViewer.instance.opens;
        f.openAvatar(false);
        check(PhotoViewer.instance.opens == opens, "stale account cannot open viewer");
        f.avatarImage.receiver.visible = false;
        f.willHidePhotoViewer();
        check(!f.avatarImage.receiver.visible, "other account receiver untouched");
        f.currentAccount = 0;
        View newFragment = new View(); newFragment.width = 360; newFragment.height = 780;
        f.fragmentView = newFragment;
        check(f.anchor(f.primary, true) == null, "stale avatar from previous view subtree rejected");
        f.header.parent = newFragment;
        check(f.anchor(f.primary, true) != null, "replacement profile's valid anchor works");
    }
    static void testLegacy() {
        ProfilePhotoAnchorCheck f = new ProfilePhotoAnchorCheck();
        f.v2 = false;
        f.avatarContainer.scaleX = f.avatarContainer.scaleY = .96f;
        check(f.anchor(f.primary, true) != null && !f.anchor(f.primary, true).fadeIn,
                "old normal profile preserves previous close behavior");
        f.avatarContainer.scaleX = f.avatarContainer.scaleY = 1.2f;
        check(f.anchor(f.primary, true) == null, "legacy expanded profile still uses old close path");
        check(f.anchor(f.primary, false) != null && f.anchor(f.primary, false).fadeIn,
                "legacy expanded profile still uses old fade");
        f.avatarsViewPager.current = 1;
        f.openAvatar(false);
        check(PhotoViewer.instance.openedFile == f.historical, "legacy historical selection unchanged");
    }
    static class GalleryGetterFixture {
        static class Item { BackupImageView imageView = new BackupImageView(); }
        static class Adapter { ArrayList<Item> objects = new ArrayList<>(); }
        Adapter adapter;
        int currentItem;
        int getCurrentItem() { return currentItem; }
        GALLERY_GETTER
    }
    static void testGalleryGetter() {
        GalleryGetterFixture f = new GalleryGetterFixture();
        check(f.getCurrentItemView() == null, "absent adapter safe");
        f.adapter = new GalleryGetterFixture.Adapter();
        check(f.getCurrentItemView() == null, "empty adapter safe");
        f.adapter.objects.add(new GalleryGetterFixture.Item());
        check(f.getCurrentItemView() == f.adapter.objects.get(0).imageView, "valid item unchanged");
        f.currentItem = 1;
        check(f.getCurrentItemView() == null, "repopulating gallery stale positive index safe");
        f.currentItem = -1;
        check(f.getCurrentItemView() == null, "negative index safe");
    }
    public static void main(String[] args) {
        testRestingAndOuterHidden();
        testCarouselAndOpenSelection();
        testInvalidAndTransitionStates();
        testLegacy();
        testGalleryGetter();
        System.out.println(checks + " real ProfileActivity/PhotoViewer anchor regression assertions passed.");
    }
}
""".replace("GALLERY_GETTER", getter)

with tempfile.TemporaryDirectory() as t:
    java = Path(t) / "ProfilePhotoAnchorCheck.java"
    java.write_text(fixture + methods + "\n" + cases)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", t, str(java)], check=True)
    subprocess.run(["java", "-cp", t, "ProfilePhotoAnchorCheck"], check=True)
