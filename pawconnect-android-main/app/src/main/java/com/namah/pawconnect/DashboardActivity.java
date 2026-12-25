package com.namah.pawconnect;

import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.namah.fragments.FragmentChats;
import com.namah.fragments.FragmentFeed;
import com.namah.fragments.FragmentHome;
import com.namah.fragments.FragmentMarket;
import com.namah.fragments.FragmentProfile;

import me.ibrahimsn.lib.OnItemSelectedListener;
import me.ibrahimsn.lib.SmoothBottomBar;

public class DashboardActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private SmoothBottomBar bottomBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_dashboard);
        // Enable fullscreen / edge-to-edge
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            // 1. Apply padding for Left, Top, and Right (from your 2nd code)
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);

            // 2. Apply margin for the Bottom (from your 1st code)
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            params.bottomMargin = systemBars.bottom;
            v.setLayoutParams(params);

            // 3. Return CONSUMED to stop the inset from bubbling down (from your 1st code)
            // or return insets if you want child views to still see them.
            // Usually, CONSUMED is safer if you've handled the margin manually.
            return WindowInsetsCompat.CONSUMED;
        });

        viewPager = findViewById(R.id.viewPager);
        bottomBar = findViewById(R.id.bottomBar);


        viewPager.setAdapter(new DashboardPagerAdapter(this));

        // Disable user swiping
        viewPager.setUserInputEnabled(false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        1001
                );
            }
        }


        // Sync BottomBar with ViewPager
        bottomBar.setOnItemSelectedListener(new OnItemSelectedListener() {
            @Override
            public boolean onItemSelect(int i) {
                viewPager.setCurrentItem(i, false); // false for no smooth scroll on click
                return true;
            }
        });

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                bottomBar.setItemActiveIndex(position);

                // CHANGE BOTTOM BAR COLOR WHEN FRAGMENT CHANGES
                if (position == 2) {  // Profile Fragment
                    bottomBar.setBarBackgroundColor(
                            ContextCompat.getColor(DashboardActivity.this, R.color.white)
                    );
                    EdgeToEdge.enable(DashboardActivity.this,
                            SystemBarStyle.light(ContextCompat.getColor(DashboardActivity.this, R.color.paw_primary), ContextCompat.getColor(DashboardActivity.this, R.color.paw_primary)),
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    );
                } else {
                    bottomBar.setBarBackgroundColor(
                            ContextCompat.getColor(DashboardActivity.this, R.color.paw_teal_light)
                    );
                    EdgeToEdge.enable(DashboardActivity.this,
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    );
                }
            }
        });
    }

    private static class DashboardPagerAdapter extends FragmentStateAdapter {

        public DashboardPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
            super(fragmentActivity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 0:
                    return new FragmentHome();
                case 1:
                    return new FragmentFeed();
                case 2:
                    return new FragmentChats();
                case 3:
                    return new FragmentMarket();
                case 4:
                    return new FragmentProfile();
                default:
                    return new FragmentHome();
            }
        }

        @Override
        public int getItemCount() {
            return 5;
        }
    }
}
