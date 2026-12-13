package org.telegram.ui;

public interface MainTabsActivityController {
    void setTabsVisible(boolean visible);

    default void setComposeActionAvailable(boolean available) {
    }
}
