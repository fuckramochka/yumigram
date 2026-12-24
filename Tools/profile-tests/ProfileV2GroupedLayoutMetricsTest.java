package org.telegram.ui.Cells;

import java.util.Random;

public class ProfileV2GroupedLayoutMetricsTest {
    private static int n;
    private static void check(boolean passed, String label) {
        ++n;
        if (!passed) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        // Exact fixtures recorded in Telegram-iOS 4334a025 ProfileActionRowTests.swift.
        check(ProfileV2GroupedLayoutMetrics.actionHeight(52, 20.287f, 20.287f) == 52, "default iOS height");
        check(ProfileV2GroupedLayoutMetrics.actionHeight(52, 27.447f, 20.287f) == 59, "large iOS height");
        check(ProfileV2GroupedLayoutMetrics.actionHeight(52, 16.706f, 20.287f) == 52, "small iOS height");
        check(ProfileV2GroupedLayoutMetrics.sectionSpacingDp(false) == 16, "between cards");
        check(ProfileV2GroupedLayoutMetrics.sectionSpacingDp(true) == 24, "before media/bottom");
        check(ProfileV2GroupedLayoutMetrics.titleWidth(240,16,16) == 208, "iconless narrow card");
        check(ProfileV2GroupedLayoutMetrics.titleWidth(240,61,16) == 163, "icon row narrow card");
        check(ProfileV2GroupedLayoutMetrics.titleWidth(56,61,16) == 0, "tiny width clamped");
        Random random = new Random(26);
        for(int i=0;i<10000;i++){
            int w=random.nextInt(1800)+160;
            int leading=random.nextInt(130);
            int trailing=random.nextInt(80);
            int title=ProfileV2GroupedLayoutMetrics.titleWidth(w,leading,trailing);
            check(title>=0,"nonnegative title");
            check(title==0||leading+title+trailing<=w,"title inside insets");
            int min=random.nextInt(130)+52;
            float def=random.nextFloat()*48;
            float actual=random.nextFloat()*80;
            int height=ProfileV2GroupedLayoutMetrics.actionHeight(min,actual,def);
            check(height>=min,"never less than minimum");
            check(actual<=def||height>=min+(int)Math.floor(actual-def),"scaled font expansion");
            check(ProfileV2GroupedLayoutMetrics.actionHeight(min,actual+1,def)>=height,"monotonic font height");
        }
        System.out.println("ProfileV2GroupedLayoutMetricsTest: " + n + " passed");
    }
}
