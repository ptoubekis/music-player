package com.ptoubekis.musicplayer.ui;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.TooltipCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;

/**
 * Removes the tooltips of the tabs of a tab layout. A tab view sets its text as its tooltip,
 * which only repeats the visible label, and it sets it again every time it's refreshed: when the
 * selected tab changes and while the pager scrolls. So the tooltips are cleared after each of
 * those.
 */
public final class TabTooltips {

    private TabTooltips() {
    }

    /**
     * Removes the tooltips of the tabs of the tab layout, which is linked to the view pager. Call it
     * after attaching the {@code TabLayoutMediator}, so that the callbacks run after the ones of
     * the mediator.
     */
    public static void remove(@NonNull TabLayout tabLayout, @NonNull ViewPager2 viewPager) {
        clear(tabLayout);
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageScrolled(int position, float positionOffset,
                                       int positionOffsetPixels) {
                clear(tabLayout);
            }

            @Override
            public void onPageSelected(int position) {
                clear(tabLayout);
            }
        });
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                clear(tabLayout);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                clear(tabLayout);
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private static void clear(@NonNull TabLayout tabLayout) {
        for (int i = 0; i < tabLayout.getTabCount(); i++) {
            TabLayout.Tab tab = tabLayout.getTabAt(i);
            if (tab != null) {
                TooltipCompat.setTooltipText(tab.view, null);
            }
        }
    }
}
