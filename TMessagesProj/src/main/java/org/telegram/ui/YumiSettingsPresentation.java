package org.telegram.ui;

/** Fragment-owned presentation state; searching never replaces the chosen home mode. */
final class YumiSettingsPresentation {
    private int account = -1;
    private long owner;
    private boolean listMode;
    private boolean searchOpen;

    void bindOwner(int account, long owner) {
        if (this.account != account || this.owner != owner) {
            this.account = account;
            this.owner = owner;
            listMode = false;
        }
        searchOpen = false;
    }

    boolean setListMode(boolean value) {
        if (searchOpen || listMode == value) return false;
        listMode = value;
        return true;
    }

    boolean setSearchOpen(boolean value) {
        if (searchOpen == value) return false;
        searchOpen = value;
        return true;
    }

    boolean isListMode() { return listMode; }
    boolean isSearchOpen() { return searchOpen; }
    boolean showOrbit() { return !searchOpen && !listMode; }
    boolean showDashboard() { return !searchOpen; }
    boolean showRows() { return searchOpen || listMode; }
}
