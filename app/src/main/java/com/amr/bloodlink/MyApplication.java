package com.amr.bloodlink;

import android.app.Application;
import android.content.SharedPreferences;

import com.google.firebase.FirebaseApp;

public class MyApplication extends Application {

    private static final String PREFS_NAME = "settings";
    private static final String DARK_MODE_KEY = "isDarkMode";

    @Override
    public void onCreate() {
        super.onCreate();

        // Initialize Firebase
        FirebaseApp.initializeApp(this);

        // Retrieve the saved dark mode preference
        SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean isDarkMode = sharedPreferences.getBoolean(DARK_MODE_KEY, false);

        // Set the appropriate theme based on the dark mode preference
        if (isDarkMode) {
            setAppThemeDark();
        } else {
            setAppThemeLight();
        }
    }

    private void setAppThemeDark() {
        // Apply dark mode theme globally
        setTheme(R.style.AppTheme_Dark);  // Replace with your actual dark mode theme
    }

    private void setAppThemeLight() {
        // Apply light mode theme globally
        setTheme(R.style.AppTheme);  // Replace with your actual light mode theme
    }
}

