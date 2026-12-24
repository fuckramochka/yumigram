package org.telegram.ui;

final class ProfileV2StatusGeometryCheck {
    private static int checks;
    private static void near(float actual,float expected,String label) {
        checks++;
        if (Math.abs(actual-expected)>.025f) throw new AssertionError(label+": "+actual+" != "+expected);
    }
    private static void check(boolean value,String label) {
        checks++;
        if(!value) throw new AssertionError(label);
    }
    private static int dp(float x,float d) {return (int)Math.ceil(x*d);}
    public static void main(String[] args) {
        float oldTextStart=105+8+(4-8)*(17f/13.5f);
        float oldBadgeRight=103+(32-24)/2+24-22;
        check(oldTextStart-oldBadgeRight<0,"old full-visible rating overlapped text");
        for(float d:new float[]{1,1.5f,2,2.625f,3.5f}) {
            int size=dp(24,d),gap=dp(4,d),ratingWidth=dp(32,d),ratingHeight=dp(32,d);
            int rLeft=dp(103,d),sLeft=dp(105,d),statusTop=dp(-2,d),ratingTop=dp(-2,d);
            for(float scale:new float[]{11f/13.5f,1f,17f/13.5f,1.38f}) {
                float pivot=dp(8,d),padding=dp(4,d),vPad=dp(2,d);
                for(float vis:new float[]{0,.05f,.25f,.5f,.75f,1}) {
                    float lead=ProfileV2StatusGeometry.badgeLead(size,gap,vis);
                    near(lead,(size+gap)*vis,"visible badge+gap");
                    for(int viewport:new int[]{240,320,360,402,674,706,874}) {
                        float band=dp(viewport,d)-dp(48,d);
                        int cap=ProfileV2StatusGeometry.statusLayoutWidth(band,lead,scale,2*dp(4,d));
                        check(cap>0,"positive layout width");
                        float painted=Math.max(0,cap-2*dp(4,d))*scale;
                        check(painted+lead <= band+.025f,"group cap excludes decoration");
                        for(float textWidth:new float[]{0, painted/3, painted}) {
                            float center=dp(viewport,d)/2f;
                            float textLeft=center+(lead-textWidth)/2f;
                            float translation=textLeft-sLeft-ProfileV2StatusGeometry.textStart(pivot,scale,padding);
                            float offset=ProfileV2StatusGeometry.ratingXOffset(rLeft,ratingWidth,sLeft,pivot,scale,padding,size,gap,vis);
                            float badgeLeft=translation-offset+rLeft+(ratingWidth-size)/2;
                            float badgeRight=badgeLeft+size*vis;
                            if(vis>0f) {
                                near(textLeft-badgeRight,gap*vis,"badge right gap matches iOS");
                                near((badgeLeft+textLeft+textWidth)/2f,center,"whole status group centered");
                            } else {
                                near(offset,0f,"invisible rating no translation offset");
                                near(textLeft+textWidth/2f,center,"no-badge status centered");
                            }
                            check(textLeft+textWidth <= center+band/2+.025f,"text within right safe band");
                        }
                    }
                    for(int h:new int[]{0,dp(14,d),dp(20,d),dp(28,d)}) {
                        int measured=h+2*dp(2,d);
                        float tr=31*d;
                        float y=ProfileV2StatusGeometry.ratingYTranslation(tr,statusTop,ratingTop,ratingHeight,size,pivot,scale,vPad,h,measured);
                        float badgeCenter=y+ratingTop+(ratingHeight-size)/2+size/2f;
                        float statusCenter=tr+statusTop+ProfileV2StatusGeometry.textCenter(pivot,scale,vPad,h,measured);
                        near(badgeCenter,statusCenter,"measured status and rating centers agree");
                    }
                }
            }
        }
        System.out.println(checks+" V2 status/rating group geometry assertions passed.");
    }
}
