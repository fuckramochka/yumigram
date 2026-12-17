package org.telegram.ui.music;

public final class MusicLibraryOwnerTest {
    public static void main(String[] args) {
        Object oldLibrary = new Object();
        Object replacement = new Object();
        require(MusicLibraryOwner.isCurrent(100, 100, oldLibrary, oldLibrary), "resident account may complete a write");
        require(!MusicLibraryOwner.isCurrent(100, 101, oldLibrary, replacement), "another user reused this account slot");
        require(!MusicLibraryOwner.isCurrent(100, 100, oldLibrary, replacement), "same user logged out and signed back in");
        require(!MusicLibraryOwner.isCurrent(100, 100, oldLibrary, null), "registry slot cleared before deferred write");
        require(!MusicLibraryOwner.isCurrent(0, 0, oldLibrary, oldLibrary), "signed-out account may not persist work");
        require(!MusicLibraryOwner.isCurrent(100, 100, null, null), "unbound jobs do not pass validation");
        System.out.println("MusicLibraryOwnerTest: 6 checks passed");
    }
    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
