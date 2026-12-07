package org.telegram.messenger.yumigram.style;

import org.telegram.messenger.MessagesController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Per-account ordering for the Yumi projection of Telegram's existing dialog filters. */
public final class YumiSpaceOrder {

    private static final String PREFIX = "yumi_space_order_";

    private YumiSpaceOrder() {}

    public static int[] orderedIndices(int account, ArrayList<MessagesController.DialogFilter> filters) {
        ArrayList<Integer> indices = new ArrayList<>(filters.size());
        ArrayList<Integer> customIndices = new ArrayList<>();
        for (int i = 0; i < filters.size(); i++) {
            if (filters.get(i).isDefault()) {
                indices.add(i);
            } else {
                customIndices.add(i);
            }
        }
        Map<Integer, Integer> ranks = ranks(account);
        customIndices.sort((left, right) -> {
            int leftRank = ranks.getOrDefault(filters.get(left).id, Integer.MAX_VALUE);
            int rightRank = ranks.getOrDefault(filters.get(right).id, Integer.MAX_VALUE);
            return Integer.compare(leftRank, rightRank);
        });
        indices.addAll(customIndices);
        int[] result = new int[indices.size()];
        for (int i = 0; i < indices.size(); i++) {
            result[i] = indices.get(i);
        }
        return result;
    }

    public static boolean canMove(int account, int filterId, int direction,
                                  ArrayList<MessagesController.DialogFilter> filters) {
        ArrayList<Integer> ids = orderedFilterIds(account, filters);
        return findMoveTarget(account, filterId, direction, ids) >= 0;
    }

    public static boolean move(int account, int filterId, int direction,
                               ArrayList<MessagesController.DialogFilter> filters) {
        ArrayList<Integer> ids = orderedFilterIds(account, filters);
        int index = ids.indexOf(filterId);
        int target = findMoveTarget(account, filterId, direction, ids);
        if (index < 0 || target < 0) {
            return false;
        }
        Collections.swap(ids, index, target);
        StringBuilder value = new StringBuilder();
        for (Integer id : ids) {
            if (value.length() > 0) value.append(',');
            value.append(id);
        }
        MessagesController.getGlobalMainSettings().edit().putString(key(account), value.toString()).apply();
        return true;
    }

    private static int findMoveTarget(int account, int filterId, int direction, ArrayList<Integer> ids) {
        int index = ids.indexOf(filterId);
        if (index < 0 || direction == 0) {
            return -1;
        }
        boolean visible = YumiSpaceLabels.isVisible(account, filterId);
        for (int target = index + Integer.signum(direction); target >= 0 && target < ids.size();
             target += Integer.signum(direction)) {
            if (YumiSpaceLabels.isVisible(account, ids.get(target)) == visible) {
                return target;
            }
        }
        return -1;
    }

    private static ArrayList<Integer> orderedFilterIds(int account,
                                                        ArrayList<MessagesController.DialogFilter> filters) {
        int[] indices = orderedIndices(account, filters);
        ArrayList<Integer> ids = new ArrayList<>();
        for (int index : indices) {
            MessagesController.DialogFilter filter = filters.get(index);
            if (!filter.isDefault() && filter.id > 0) {
                ids.add(filter.id);
            }
        }
        return ids;
    }

    private static Map<Integer, Integer> ranks(int account) {
        HashMap<Integer, Integer> result = new HashMap<>();
        if (account < 0) {
            return result;
        }
        String value = MessagesController.getGlobalMainSettings().getString(key(account), "");
        if (value.isEmpty()) {
            return result;
        }
        String[] ids = value.split(",");
        for (int i = 0; i < ids.length; i++) {
            try {
                int id = Integer.parseInt(ids[i]);
                if (id > 0 && !result.containsKey(id)) {
                    result.put(id, i);
                }
            } catch (NumberFormatException ignore) {
            }
        }
        return result;
    }

    private static String key(int account) {
        return PREFIX + account;
    }
}
