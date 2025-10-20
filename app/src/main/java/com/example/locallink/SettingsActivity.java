package com.example.locallink;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import com.google.firebase.auth.FirebaseAuth;

public class SettingsActivity extends AppCompatActivity {

    private static final int EDIT_PROFILE_REQUEST_CODE = 1001; // Request code for EditProfileActivity

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings); // Create this layout

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.settings_container, new SettingsFragment())
                    .commit();
        }
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("Settings");
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat
            implements SharedPreferences.OnSharedPreferenceChangeListener {

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.root_preferences, rootKey);

            // Set app version dynamically
            Preference appVersionPreference = findPreference("app_version");
            if (appVersionPreference != null) {
                try {
                    String versionName = requireActivity().getPackageManager()
                            .getPackageInfo(requireActivity().getPackageName(), 0).versionName;
                    appVersionPreference.setSummary(versionName);
                } catch (Exception e) {
                    appVersionPreference.setSummary("N/A");
                }
            }

            // Handle "Edit Profile" click
            Preference editProfilePreference = findPreference("edit_profile");
            if (editProfilePreference != null) {
                editProfilePreference.setOnPreferenceClickListener(preference -> {
                    Intent intent = new Intent(getActivity(), EditProfileActivity.class);
                    // Using startActivityForResult if you need to refresh ProfileFragment after changes
                    if (getActivity() != null) {
                        getActivity().startActivityForResult(intent, EDIT_PROFILE_REQUEST_CODE);
                    }
                    return true;
                });
            }


            // Handle "Logout" click
            Preference logoutPreference = findPreference("logout");
            if (logoutPreference != null) {
                logoutPreference.setOnPreferenceClickListener(preference -> {
                    showLogoutConfirmationDialog();
                    return true;
                });
            }

            // Update summary for ListPreference initially
            updateListPreferenceSummary("map_default_zoom");
        }

        private void showLogoutConfirmationDialog() {
            if (getContext() == null) return;
            new AlertDialog.Builder(getContext())
                    .setTitle("Logout")
                    .setMessage("Are you sure you want to log out?")
                    .setPositiveButton("Logout", (dialog, which) -> {
                        FirebaseAuth.getInstance().signOut();
                        Intent intent = new Intent(getActivity(), LoginActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        if (getActivity() != null) {
                            getActivity().finishAffinity(); // Finish all activities in the task
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        @Override
        public void onResume() {
            super.onResume();
            getPreferenceScreen().getSharedPreferences().registerOnSharedPreferenceChangeListener(this);
        }

        @Override
        public void onPause() {
            super.onPause();
            getPreferenceScreen().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(this);
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, @Nullable String key) {
            if (key == null) return;

            if (key.equals("map_default_zoom")) {
                updateListPreferenceSummary(key);
            }
            // Add other preference change handling here if needed
            // Example:
            // if (key.equals("notifications_new_post")) {
            // boolean isEnabled = sharedPreferences.getBoolean(key, true);
            // Toast.makeText(getContext(), "New Post Notifications: " + (isEnabled ? "Enabled" : "Disabled"), Toast.LENGTH_SHORT).show();
            // }
        }

        private void updateListPreferenceSummary(String key) {
            Preference preference = findPreference(key);
            if (preference instanceof ListPreference) {
                ListPreference listPreference = (ListPreference) preference;
                preference.setSummary(listPreference.getEntry()); // Display the selected entry text
            }
        }
    }


    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    // Optional: Handle result from EditProfileActivity if needed
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == EDIT_PROFILE_REQUEST_CODE && resultCode == RESULT_OK) {
            // Profile was updated, you might want to trigger a refresh
            // in ProfileFragment or send a broadcast/event.
            Toast.makeText(this, "Profile updated. Refresh profile screen to see changes.", Toast.LENGTH_LONG).show();
            // This is a simple way; for more robust updates, consider ViewModel and LiveData or EventBus.
        }
    }
}

