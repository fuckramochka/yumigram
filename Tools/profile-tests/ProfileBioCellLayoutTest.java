package org.telegram.ui.Cells;

import java.util.Random;

public class ProfileBioCellLayoutTest {
    private static int n;
    private static void check(boolean passed, String label) {
        ++n;
        if (!passed) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        for (int count = 0; count <= 20; ++count) {
            check(ProfileBioCellLayout.usePreview(count, false) == (count > 4), "4 lines remain visible");
            check(!ProfileBioCellLayout.usePreview(count, true), "disabled never truncates");
        }
        check(ProfileBioCellLayout.fitsInline(0, 185, 230, 40, 4, false), "LTR fits");
        check(!ProfileBioCellLayout.fitsInline(0, 190, 230, 40, 4, false), "LTR footer fallback");
        check(ProfileBioCellLayout.fitsInline(45, 230, 230, 40, 4, true), "RTL fits");
        check(!ProfileBioCellLayout.fitsInline(40, 230, 230, 40, 4, true), "RTL footer fallback");
        check(ProfileBioCellLayout.collapsedHeight(32, 60, 22, 4, 10, true, 156) == 102, "inline");
        check(ProfileBioCellLayout.collapsedHeight(32, 60, 22, 4, 10, false, 156) == 128, "footer");
        check(ProfileBioCellLayout.collapsedHeight(32, 60, 22, 4, 10, false, 110) == 110, "no larger than full");
        check(ProfileBioCellLayout.animationDuration(0f,1f) == 350L, "full transition 350ms");
        check(ProfileBioCellLayout.animationDuration(0.5f,1f) == 175L, "continuing transition 175ms");
        check(ProfileBioCellLayout.animationDuration(1f,0.5f) == 175L, "reverse transition 175ms");
        Random random = new Random(2026);
        for (int i = 0; i < 10000; ++i) {
            int bodyTop=random.nextInt(100);
            int previewHeight = random.nextInt(100);
            int moreHeight=random.nextInt(40);
            int gap=random.nextInt(20);
            int bottom=random.nextInt(20);
            int fullHeight=bodyTop+previewHeight+bottom+random.nextInt(250);
            boolean inline=random.nextBoolean();
            int collapsed=ProfileBioCellLayout.collapsedHeight(bodyTop,previewHeight,moreHeight,gap,bottom,inline,fullHeight);
            check(collapsed<=fullHeight, "collapsed not larger");
            check(collapsed>=bodyTop+previewHeight+bottom, "preview not clipped");
            check(ProfileBioCellLayout.interpolateHeight(collapsed,fullHeight,-1)==collapsed, "no underflow");
            check(ProfileBioCellLayout.interpolateHeight(collapsed,fullHeight,2)==fullHeight, "no overshoot");
            int previous=collapsed;
            for(int step=1;step<=20;++step){
                int now=ProfileBioCellLayout.interpolateHeight(collapsed,fullHeight,step/20f);
                check(now>=previous&&now<=fullHeight, "monotone expansion");
                previous=now;
            }
            int width=random.nextInt(1600)+100;
            int moreWidth=random.nextInt(100);
            int lineLeft=random.nextInt(width);
            int lineRight=lineLeft+random.nextInt(width-lineLeft+1);
            check(ProfileBioCellLayout.fitsInline(lineLeft,lineRight,width,moreWidth,gap,false)
                    ==ProfileBioCellLayout.fitsInline(width-lineRight,width-lineLeft,width,moreWidth,gap,true), "reflected inline placement");
        }
        System.out.println("ProfileBioCellLayoutTest: " + n + " passed");
    }
}
