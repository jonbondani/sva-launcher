package com.sva.launcher;

/** Where to install apps from: Amazon Appstore on Fire TV, Google Play on other TVs. */
final class AppStore {
    static final String[] PACKAGES = {"com.amazon.venezia", "com.android.vending"};
    /** Opens the Appstore even when its launcher entry is hidden. */
    static final String AMAZON_SEARCH = "amzn://apps/android?s=";

    private AppStore() { }
}
