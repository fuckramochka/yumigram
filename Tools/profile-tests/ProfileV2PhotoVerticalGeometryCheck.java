package org.telegram.ui;

final class ProfileV2PhotoVerticalGeometryCheck {
    private static int checks;
    private static void near(float x, float y, String message) {
        checks++;
        if (Math.abs(x-y) > .02f) throw new AssertionError(message + ": "+x+" != "+y);
    }
    private static int dp(float x, float density) {return (int)Math.ceil(x*density);}
    public static void main(String[] args) {
        for (float d : new float[]{1f,1.5f,2f,2.625f,3.5f}) {
            for (int w : new int[]{240,320,360,402,480,674,706,874}) {
                float photo = dp(w,d);
                int actionInset = dp(8,d), gap = ProfileV2PhotoVerticalGeometry.extraTail(dp(46,d),actionInset);
                for(int row : new int[]{28,102,107,116}) for (boolean pill : new boolean[]{false,true}) {
                    int pillHeight = pill ? dp(40,d) : 0;
                    int tail = dp(row,d) + pillHeight + gap;
                    near(ProfileV2PhotoVerticalGeometry.photoBottom(photo+tail,tail),photo,"square crop retained");
                    near(ProfileV2PhotoVerticalGeometry.actionTop(photo,gap,pillHeight)+actionInset,
                            photo+dp(46,d)+pillHeight,"action top");
                    near(photo+tail-ProfileV2PhotoVerticalGeometry.actionTop(photo,gap,pillHeight),
                            dp(row,d),"actions remain within tail");
                    for(int t=0;t<=10;t++) {
                        float f=t/10f, rest=dp(150,d), full=photo+tail-dp(56,d);
                        if(full>rest) near(ProfileV2PhotoVerticalGeometry.expandProgress(rest+(full-rest)*f,rest,full),f,"snap progress");
                        for (boolean longName : new boolean[]{false,true}) {
                            float target=photo-dp(11,d)-(longName?dp(17,d):0);
                            for(float scale:new float[]{1f,1.26f,1.6f}) {
                                float top=dp(-6,d), pad=dp(6,d), text=dp(longName?42:21,d), height=text+pad+dp(4,d);
                                for(float pivot:new float[]{0f,height/2f,height}) {
                                    float tr=ProfileV2PhotoVerticalGeometry.targetTranslation(target,top,pivot,scale,pad,text,height);
                                    near(top+tr+pivot+(pad+text/2f-pivot)*scale,target,"measured name center");
                                    near(ProfileV2PhotoVerticalGeometry.interpolate(rest,tr,f),rest+(tr-rest)*f,"title interpolation");
                                }
                                float status=photo+dp(19,d), stPad=dp(2,d), stText=dp(18,d), stPivot=dp(8,d), stTop=dp(-2,d);
                                float tr=ProfileV2PhotoVerticalGeometry.targetTranslation(status,stTop,stPivot,scale,stPad,stText,stText+2*stPad);
                                near(stTop+tr+stPivot+(stPad+stText/2f-stPivot)*scale,status,"measured status center");
                            }
                        }
                    }
                }
            }
        }
        near(ProfileV2PhotoVerticalGeometry.targetTranslation(100,0,25,1,0,0,50),75,"unmeasured text fallback");
        System.out.println(checks+" expanded profile vertical geometry assertions passed.");
    }
}
