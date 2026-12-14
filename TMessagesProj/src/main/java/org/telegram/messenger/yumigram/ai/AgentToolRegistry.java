package org.telegram.messenger.yumigram.ai;

import org.json.JSONArray;
import org.json.JSONObject;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Central capability policy for tools returned by the model. */
public final class AgentToolRegistry {
    private static final Set<String> CHAT_READ_TOOLS = immutableSet(
            "analyze_chat", "research_messages", "search_messages", "find_chats", "suggest_reply",
            "read_my_profile", "react_to_message", "forward_message", "reply_to_message", "pin_message",
            "delete_message", "edit_message");
    private static final Set<String> SEND_TOOLS = immutableSet(
            "send_message", "send_file", "react_to_message", "forward_message", "reply_to_message",
            "pin_message", "delete_message", "edit_message", "toggle_mute", "toggle_pin",
            "archive_chat", "mark_chat_read", "mark_chat_unread", "set_username", "delete_chat",
            "clear_chat_history", "rename_chat", "update_profile", "set_avatar", "set_user_blocked",
            "create_contact", "create_group", "create_channel", "start_call", "open_url", "search_web");
    private static final Set<String> NAVIGATION_TOOLS = immutableSet(
            "open_archive", "open_call_log", "open_chat", "open_contacts", "open_profile",
            "open_saved_messages", "open_settings");

    private AgentToolRegistry() {}

    private static Set<String> immutableSet(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }

    /** Every model tool must be explicitly registered, including navigation-only tools. */
    public static boolean isRegistered(String tool) {
        return CHAT_READ_TOOLS.contains(tool) || SEND_TOOLS.contains(tool) || NAVIGATION_TOOLS.contains(tool)
                || "set_app_setting".equals(tool) || "set_app_settings".equals(tool)
                || "read_app_setting".equals(tool);
    }

    /** Returns an empty string when the tool is allowed, otherwise a user-facing denial. */
    public static String denial(String tool, int account, long owner) {
        if ("send_file".equals(tool) && !AgentPermissionManager.canAccessFiles(account, owner))
            return YumiLocale.getString(R.string.YumiAiFilePermissionInfo);
        if (("set_app_setting".equals(tool) || "set_app_settings".equals(tool))
                && !AgentPermissionManager.canChangeSettings(account, owner))
            return YumiLocale.getString(R.string.YumiAiSettingPermissionDenied);
        if ("read_app_setting".equals(tool) && !AgentPermissionManager.canReadSettings(account, owner))
            return YumiLocale.getString(R.string.YumiAiSettingsReadDenied);
        if (CHAT_READ_TOOLS.contains(tool) && !AgentPermissionManager.canReadChats(account, owner))
            return YumiLocale.getString(R.string.YumiAiAgentReadDenied);
        if (SEND_TOOLS.contains(tool) && !AgentPermissionManager.canSendActions(account, owner))
            return YumiLocale.getString(R.string.YumiAiActionPermissionChanged);
        return "";
    }

    /** Compact prompt form for local models, generated from the same schemas sent to cloud models. */
    public static String promptCatalog() {
        return promptCatalog(createFunctionDeclarations());
    }

    public static String promptCatalog(JSONArray declarations) {
        if (declarations == null) return "";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < declarations.length(); i++) {
            JSONObject declaration = declarations.optJSONObject(i);
            if (declaration == null) continue;
            String name = declaration.optString("name");
            if (!isRegistered(name)) continue;
            if (result.length() > 0) result.append(", ");
            result.append(name).append('(');
            JSONObject parameters = declaration.optJSONObject("parameters");
            JSONObject properties = parameters == null ? null : parameters.optJSONObject("properties");
            JSONArray required = parameters == null ? null : parameters.optJSONArray("required");
            if (properties != null) {
                java.util.Iterator<String> keys = properties.keys();
                boolean first = true;
                while (keys.hasNext()) {
                    String key = keys.next();
                    if (!first) result.append(',');
                    first = false;
                    result.append(key);
                    if (isRequired(required, key)) result.append('*');
                }
            }
            result.append("): ").append(declaration.optString("description"));
        }
        return result.toString();
    }

    private static boolean isRequired(JSONArray required, String key) {
        if (required == null) return false;
        for (int i = 0; i < required.length(); i++) if (key.equals(required.optString(i))) return true;
        return false;
    }

    public static JSONArray createFunctionDeclarations() {
        JSONArray functions = new JSONArray();
        addTool(functions, "open_chat", "Open an existing chat by its display name or @username.", new String[]{"chat"}, "chat", "STRING", "Contact or chat title, or Telegram @username");
        addTool(functions, "open_profile", "Open a user's or group's profile.", new String[]{"user"}, "user", "STRING", "Contact name or Telegram @username");
        addTool(functions, "find_chats", "Open Telegram chat search for a name or query.", new String[]{"query"}, "query", "STRING", "Name, username, or search text");
        addTool(functions, "open_contacts", "Open the contacts list.", new String[0]);
        addTool(functions, "create_contact", "Open Telegram's native add-contact form.", new String[0]);
        addTool(functions, "open_call_log", "Open the call history.", new String[0]);
        addTool(functions, "open_saved_messages", "Open the current user's Saved Messages chat.", new String[0]);
        addTool(functions, "open_archive", "Open archived chats.", new String[0]);
        addTool(functions, "create_group", "Open Telegram's native group creation flow.", new String[0]);
        addTool(functions, "create_channel", "Open Telegram's native channel creation flow.", new String[0]);
        addTool(functions, "search_web", "Open a web search for the user's query after confirmation.", new String[]{"query"}, "query", "STRING", "Search terms");
        addTool(functions, "open_url", "Open a web page after confirmation. Only HTTP and HTTPS URLs are supported.", new String[]{"url"}, "url", "STRING", "HTTP or HTTPS URL");
        addTool(functions, "start_call", "Start a Telegram voice or video call after confirmation.", new String[]{"user"}, "user", "STRING", "Contact name or Telegram @username", "video", "BOOLEAN", "Whether to start a video call; false for voice only");
        addTool(functions, "suggest_reply", "Generate reply drafts for the latest incoming message in a chat; this never sends them.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        addTool(functions, "send_message", "Prepare a Telegram text message for user confirmation.", new String[]{"recipient", "text"}, "recipient", "STRING", "Chat title or @username", "text", "STRING", "Exact message text to send");
        addTool(functions, "send_file", "Choose a local file, show it to the user for confirmation, then queue it as a Telegram attachment.", new String[]{"recipient"}, "recipient", "STRING", "Chat title or @username", "caption", "STRING", "Optional caption to attach to the file");
        addTool(functions, "rename_chat", "Rename a group, channel, or saved contact after confirmation.", new String[]{"chat", "title"}, "chat", "STRING", "Current chat or contact title", "title", "STRING", "New title");
        addTool(functions, "delete_chat", "Ask the user to confirm deleting a personal conversation or leaving a group/channel.", new String[]{"chat"}, "chat", "STRING", "Chat title or username");
        addTool(functions, "clear_chat_history", "Ask the user to confirm clearing message history while keeping the chat in the list.", new String[]{"chat"}, "chat", "STRING", "Chat title or username");
        addTool(functions, "delete_message", "Search for a message, let the user choose it, and ask before deleting.", new String[]{"query"}, "query", "STRING", "Words from the message", "chat", "STRING", "Optional chat title");
        addTool(functions, "edit_message", "Search for a sent message, let the user choose it, and ask before editing.", new String[]{"query", "text"}, "query", "STRING", "Words from the old message", "chat", "STRING", "Optional chat title", "text", "STRING", "Exact replacement text");
        addTool(functions, "react_to_message", "Search for a message, let the user choose it, and ask before adding an emoji reaction.", new String[]{"query", "reaction"}, "query", "STRING", "Words from the message", "reaction", "STRING", "One standard emoji reaction", "chat", "STRING", "Optional chat title");
        addTool(functions, "forward_message", "Search for a message, let the user choose it, show the exact destination, and ask before forwarding.", new String[]{"query", "recipient"}, "query", "STRING", "Words from the message", "recipient", "STRING", "Destination chat title or @username", "chat", "STRING", "Optional source chat title");
        addTool(functions, "reply_to_message", "Search for a message, let the user choose it, show the exact reply text, and ask before sending the reply in that chat.", new String[]{"query", "text"}, "query", "STRING", "Words from the message", "text", "STRING", "Exact reply text", "chat", "STRING", "Optional chat title");
        addTool(functions, "pin_message", "Search for a message, let the user choose it, and ask before pinning or unpinning it.", new String[]{"query"}, "query", "STRING", "Words from the message", "chat", "STRING", "Optional chat title");
        addTool(functions, "open_settings", "Open a matching settings screen.", new String[]{"section"}, "section", "STRING", "Settings area, such as AI, privacy, notifications, data, devices, folders, archive, language, themes, performance, stickers, interface, proxy, calls, or profile");
        addTool(functions, "update_profile", "Prepare account first name, last name, or bio changes for confirmation.", new String[0], "first_name", "STRING", "New first name when requested", "last_name", "STRING", "New last name when requested", "bio", "STRING", "New bio when requested");
        addTool(functions, "read_my_profile", "Read the current account's name and public username.", new String[0]);
        addTool(functions, "set_username", "Set the current account's Telegram @username after confirmation.", new String[]{"username"}, "username", "STRING", "New username without or with @");
        addTool(functions, "set_user_blocked", "Block or unblock a Telegram user after confirmation.", new String[]{"user", "blocked"}, "user", "STRING", "Contact name or Telegram @username", "blocked", "BOOLEAN", "True to block, false to unblock");
        addTool(functions, "set_app_setting", "Change a supported Yumigram setting after confirmation.", new String[]{"setting", "enabled"}, "setting", "STRING", "One of the supported setting names in the system instructions", "enabled", "BOOLEAN", "Whether to enable the setting");
        addSettingsBatchTool(functions);
        addTool(functions, "read_app_setting", "Read the current value of a supported Yumigram setting.", new String[]{"setting"}, "setting", "STRING", "One of the supported setting names in the system instructions");
        addTool(functions, "set_avatar", "Choose a new profile photo and ask for confirmation before upload.", new String[0]);
        addTool(functions, "analyze_chat", "Read recent local chat messages and answer a question when the user enabled chat reading.", new String[]{"chat"}, "chat", "STRING", "Chat title", "question", "STRING", "Question about the conversation");
        addTool(functions, "research_messages", "Use for multi-step requests to find messages then summarize, extract tasks or draft a reply. A separate step lets the user select evidence. Never sends anything.", new String[]{"query"}, "query", "STRING", "Short literal keywords from the user request", "chat", "STRING", "Optional exact source chat name, never the draft recipient", "yesterday", "BOOLEAN", "True only when explicitly limited to yesterday", "days_back", "INTEGER", "Optional recent period in days (1-365); use only when the user gives a relative date range", "from_date", "STRING", "Optional inclusive local start date in YYYY-MM-DD format", "to_date", "STRING", "Optional inclusive local end date in YYYY-MM-DD format");
        addTool(functions, "search_messages", "Search Telegram messages by query, optionally limited to one chat.", new String[]{"query"}, "query", "STRING", "Search text", "chat", "STRING", "Optional chat title");
        addTool(functions, "toggle_mute", "Ask before toggling notifications for a chat.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        addTool(functions, "toggle_pin", "Ask before pinning or unpinning a chat.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        addTool(functions, "archive_chat", "Ask before moving a chat into or out of the archive.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        addTool(functions, "mark_chat_read", "Ask before marking a chat as read through Telegram.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        addTool(functions, "mark_chat_unread", "Ask before marking a chat as unread through Telegram.", new String[]{"chat"}, "chat", "STRING", "Chat title");
        return functions;
    }

    private static void addSettingsBatchTool(JSONArray functions) {
        try {
            for (int i = 0; i < functions.length(); i++) {
                JSONObject existing = functions.optJSONObject(i);
                if (existing != null && "set_app_settings".equals(existing.optString("name"))) return;
            }
            JSONObject declaration = new JSONObject();
            declaration.put("name", "set_app_settings");
            declaration.put("description", "Prepare two or more supported Yumigram setting changes together. The app shows every old and new value and applies none until the user confirms.");
            JSONObject parameters = new JSONObject();
            parameters.put("type", "OBJECT");
            JSONArray required = new JSONArray();
            required.put("changes");
            parameters.put("required", required);
            JSONObject change = new JSONObject();
            change.put("type", "OBJECT");
            JSONObject changeProperties = new JSONObject();
            JSONObject setting = new JSONObject();
            setting.put("type", "STRING");
            setting.put("description", "One exact setting key from the supported catalog");
            changeProperties.put("setting", setting);
            JSONObject enabled = new JSONObject();
            enabled.put("type", "BOOLEAN");
            enabled.put("description", "Whether to enable the setting");
            changeProperties.put("enabled", enabled);
            change.put("properties", changeProperties);
            JSONArray changeRequired = new JSONArray();
            changeRequired.put("setting");
            changeRequired.put("enabled");
            change.put("required", changeRequired);
            JSONObject changes = new JSONObject();
            changes.put("type", "ARRAY");
            changes.put("minItems", 2);
            changes.put("maxItems", 8);
            changes.put("items", change);
            JSONObject properties = new JSONObject();
            properties.put("changes", changes);
            parameters.put("properties", properties);
            declaration.put("parameters", parameters);
            functions.put(declaration);
        } catch (Exception error) {
            org.telegram.messenger.FileLog.e("AgentToolRegistry: unable to add setting batch tool", error);
        }
    }

    private static void addTool(JSONArray functions, String name, String description, String[] required, String... propertyTriples) {
        try {
            if (!isRegistered(name)) {
                org.telegram.messenger.FileLog.e("AgentToolRegistry: refusing unregistered tool " + name);
                return;
            }
            for (int i = 0; i < functions.length(); i++) {
                JSONObject existing = functions.optJSONObject(i);
                if (existing != null && name.equals(existing.optString("name"))) {
                    org.telegram.messenger.FileLog.e("AgentToolRegistry: refusing duplicate tool " + name);
                    return;
                }
            }
            JSONObject declaration = new JSONObject();
            declaration.put("name", name);
            declaration.put("description", description);
            if (propertyTriples.length > 0) {
                JSONObject parameters = new JSONObject();
                parameters.put("type", "OBJECT");
                JSONObject properties = new JSONObject();
                for (int i = 0; i + 2 < propertyTriples.length; i += 3) {
                    JSONObject property = new JSONObject();
                    property.put("type", propertyTriples[i + 1]);
                    property.put("description", propertyTriples[i + 2]);
                    properties.put(propertyTriples[i], property);
                }
                parameters.put("properties", properties);
                if (required.length > 0) parameters.put("required", new JSONArray(java.util.Arrays.asList(required)));
                declaration.put("parameters", parameters);
            }
            functions.put(declaration);
        } catch (Exception e) {
            org.telegram.messenger.FileLog.e("AgentToolRegistry", e);
        }
    }

}
