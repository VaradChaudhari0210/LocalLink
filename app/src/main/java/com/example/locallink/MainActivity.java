package com.example.locallink;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.FrameLayout;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import android.content.Intent;

public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNavigationView;
    private FrameLayout frameLayout;

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();

        // Check if user is signed in, if not, redirect to LoginActivity
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            // No user is signed in, redirect to LoginActivity
            // This check should ideally be in onStart or even before setContentView
            // if you don't want to inflate MainActivity's layout at all for unauth users.
            // For simplicity in this example, it's here.
            // Consider moving this to LoginActivity's onStart to handle the initial check.
            startActivity(new Intent(MainActivity.this, LoginActivity.class));
            finish(); // Finish MainActivity so user can't go back
            return; // Important to return to prevent further execution of onCreate
        }


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_container), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // Apply padding to the main container, not just the FrameLayout
            // This ensures the BottomNavigationView is also inset correctly if needed
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0); // Bottom padding handled by BottomNav
            // Adjust FrameLayout bottom margin to account for BottomNavigationView height
            // This is a simple way; for more complex layouts, consider CoordinatorLayout
            frameLayout.setPadding(0,0,0, systemBars.bottom);
            return WindowInsetsCompat.CONSUMED; // Consume insets as we've handled them
        });

        frameLayout = findViewById(R.id.fragment_container);
        bottomNavigationView = findViewById(R.id.bottom_navigation);

        // Load the default fragment (FeedFragment)
        if (savedInstanceState == null) {
            loadFragment(FeedFragment.newInstance(), false);
        }

        bottomNavigationView.setOnItemSelectedListener(new NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                Fragment selectedFragment = null;
                int itemId = item.getItemId();

                if (itemId == R.id.navigation_feed) {
                    selectedFragment = FeedFragment.newInstance();
                } else if (itemId == R.id.navigation_map) {
                    selectedFragment = MapFragment.newInstance();
                } else if (itemId == R.id.navigation_events) {
                    selectedFragment = EventsFragment.newInstance();
                } else if (itemId == R.id.navigation_profile) {
                    selectedFragment = ProfileFragment.newInstance();
                }

                if (selectedFragment != null) {
                    loadFragment(selectedFragment, true); // Add to backstack for non-default fragments
                    return true;
                }
                return false;
            }
        });

        // Set default selected item (optional, but good for initial state)
        // bottomNavigationView.setSelectedItemId(R.id.navigation_feed); // Already handled by loading default fragment
    }

    private void loadFragment(Fragment fragment, boolean addToBackStack) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(R.id.fragment_container, fragment);
        if (addToBackStack) {
            fragmentTransaction.addToBackStack(null); // Optional: add to back stack
        }
        fragmentTransaction.commit();
    }

    // Optional: Handle back press for fragments if you are using addToBackStack
    @Override
    public void onBackPressed() {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
        } else {
            super.onBackPressed();
        }
    }
}
