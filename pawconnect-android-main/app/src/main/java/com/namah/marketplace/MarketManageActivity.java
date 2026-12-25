package com.namah.marketplace;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.namah.fragments.FragmentMarketInquiries;
import com.namah.fragments.FragmentMyProducts;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

public class MarketManageActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_market_manage);

        // Enable fullscreen / edge-to-edge
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        updateUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        TabLayout tabLayout = findViewById(R.id.tabLayout);
        ViewPager2 viewPager = findViewById(R.id.viewPager);

        // Corrected the class name from ViewPagerAdapter to ViewPagerAdapters
        ViewPagerAdapters adapter = new ViewPagerAdapters(this);
        viewPager.setAdapter(adapter);

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch (position) {
                case 0:
                    tab.setText(LanguageManager.getString(this, R.string.en_inquiries, R.string.hi_inquiries, R.string.mr_inquiries));
                    break;
                case 1:
                    tab.setText(LanguageManager.getString(this, R.string.en_my_products, R.string.hi_my_products, R.string.mr_my_products));
                    break;
            }
        }).attach();
    }

    private void updateUI() {
        View header = findViewById(R.id.headerMarketManage);
        if (header instanceof com.google.android.material.card.MaterialCardView) {
            android.view.ViewGroup vg = (android.view.ViewGroup) ((com.google.android.material.card.MaterialCardView) header).getChildAt(0);
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (vg.getChildAt(i) instanceof TextView) {
                    ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_marketplace_manager, R.string.hi_marketplace_manager, R.string.mr_marketplace_manager));
                }
            }
        }
    }

    private static class ViewPagerAdapters extends FragmentStateAdapter {
        public ViewPagerAdapters(@NonNull FragmentActivity fragmentActivity) {
            super(fragmentActivity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 0) {
                return new FragmentMarketInquiries();
            }
            return new FragmentMyProducts();
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }
}
