package org.telegram.messenger;
public class UserConfig {
 public static final int MAX_ACCOUNT_COUNT=4;
 public static final UserConfig[] all={new UserConfig(),new UserConfig(),new UserConfig(),new UserConfig()};
 public long owner;
 public static UserConfig getInstance(int a){return all[a];}
 public long getClientUserId(){return owner;}
}
