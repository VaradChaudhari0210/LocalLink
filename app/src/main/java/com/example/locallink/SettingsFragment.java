package com.example.locallink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.firebase.auth.FirebaseAuth;

public class SettingsFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        // Load the preferences from the XML resource
        setPreferencesFromResource(R.xml.root_preferences, rootKey);

        // Find the "Edit Profile" preference
        Preference editProfilePref = findPreference("edit_profile");
        if (editProfilePref != null) {
            editProfilePref.setOnPreferenceClickListener(preference -> {
                // TODO: Create and launch an EditProfileActivity
//                Toast.makeText(getContext(), "Edit Profile clicked (Activity not yet created)", Toast.LENGTH_SHORT).show();
                 Intent intent = new Intent(getActivity(), EditProfileActivity.class);
                 startActivity(intent);
                return true;
            });
        }

        // Find the "Logout" preference
        Preference logoutPref = findPreference("logout");
        if (logoutPref != null) {
            logoutPref.setOnPreferenceClickListener(preference -> {
                showLogoutConfirmationDialog();
                return true;
            });
        }
    }

    private void showLogoutConfirmationDialog() {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Logout", (dialog, which) -> {
                    // Sign the user out from Firebase
                    FirebaseAuth.getInstance().signOut();

                    // Redirect to LoginActivity
                    if (getActivity() != null) {
                        Intent intent = new Intent(getActivity(), LoginActivity.class);
                        // Clear the activity stack to prevent the user from going back to the main app
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        getActivity().finish();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
