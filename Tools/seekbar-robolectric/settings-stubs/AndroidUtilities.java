package org.telegram.messenger;

public class AndroidUtilities {
    public static float density = 1f;
    public static int dp(float size) { return (int) Math.ceil(size * density); }
}
