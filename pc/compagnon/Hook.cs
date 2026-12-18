// Traduit un événement de hook (Antigravity ou Claude Code) en message du contrat Bercail.
using System;
using System.Collections.Generic;

sealed class HookMessage
{
    public string Id { get; private set; }
    public string Name { get; private set; }
    public string State { get; private set; }

    public HookMessage(string id, string name, string state)
    {
        Id = id;
        Name = name;
        State = state;
    }

    public string ToContractLine()
    {
        return Contract.Line(Id, Name, State);
    }

    public string ToPipeLine()
    {
        return Id + "\t" + Name.Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' ') + "\t" + State;
    }
}

static class Hook
{
    static readonly string[] AntigravityFailureReasons =
    {
        "ERROR",
        "MAX_INVOCATIONS",
        "MAX_FORCED_INVOCATIONS",
        "MAX_TOKEN_BUDGET_EXCEEDED"
    };

    public static HookMessage Translate(string json)
    {
        if (string.IsNullOrWhiteSpace(json)) return null;
        JsonObject obj;
        try
        {
            obj = Json.ParseObject(json);
        }
        catch (FormatException)
        {
            return null;
        }

        if (obj.ContainsKey("hookEventName") || obj.ContainsKey("conversationId"))
            return TranslateAntigravity(obj);
        if (obj.ContainsKey("hook_event_name") || obj.ContainsKey("session_id"))
            return TranslateClaude(obj);
        return null;
    }

    static HookMessage TranslateAntigravity(JsonObject obj)
    {
        string eventName = obj.GetString("hookEventName");
        string state = AntigravityState(obj, eventName);
        if (state == null) return null;

        string sessionId = NonEmpty(obj.GetString("conversationId")) ?? "antigravity";
        string path = NonEmpty(obj.GetString("cwd")) ?? FirstString(obj.GetArray("workspacePaths"));
        string name = FolderOrDefault(path, "antigravity");
        return new HookMessage(Contract.IdOf(sessionId), name, state);
    }

    static string AntigravityState(JsonObject obj, string eventName)
    {
        if (string.IsNullOrEmpty(eventName)) return null;
        if (eventName == "PreInvocation") return "work";
        if (eventName == "PreToolUse")
        {
            JsonObject toolCall = obj.GetObject("toolCall");
            string toolName = toolCall != null ? toolCall.GetString("name") : null;
            return toolName == "ask_question" ? "wait" : "work";
        }
        if (eventName == "PostToolUse")
        {
            JsonObject toolCall = obj.GetObject("toolCall");
            string toolName = toolCall != null ? toolCall.GetString("name") : null;
            return toolName == "ask_question" ? "work" : null;
        }
        if (eventName == "Stop")
        {
            string error = obj.GetString("error");
            string reason = obj.GetString("terminationReason");
            if (!string.IsNullOrEmpty(error) || Array.IndexOf(AntigravityFailureReasons, reason) >= 0)
                return "fail";
            if (reason == "USER_CANCELED") return "off";
            return "done";
        }
        return null;
    }

    static HookMessage TranslateClaude(JsonObject obj)
    {
        string eventName = obj.GetString("hook_event_name");
        string state = ClaudeState(obj, eventName);
        if (state == null) return null;

        string sessionId = NonEmpty(obj.GetString("session_id")) ?? "claude";
        string path = NonEmpty(obj.GetString("cwd"));
        string name = FolderOrDefault(path, "claude");
        return new HookMessage(Contract.IdOf(sessionId), name, state);
    }

    static string ClaudeState(JsonObject obj, string eventName)
    {
        if (string.IsNullOrEmpty(eventName)) return null;
        if (eventName == "UserPromptSubmit") return "work";
        if (eventName == "PreToolUse")
        {
            return obj.GetString("tool_name") == "AskUserQuestion" ? "wait" : "work";
        }
        if (eventName == "PostToolUse")
        {
            return obj.GetString("tool_name") == "AskUserQuestion" ? "work" : null;
        }
        if (eventName == "PermissionRequest" || eventName == "Notification") return "wait";
        if (eventName == "Stop") return "done";
        if (eventName == "StopFailure") return "fail";
        if (eventName == "SessionEnd") return "off";
        return null;
    }

    static string FolderOrDefault(string path, string fallback)
    {
        if (string.IsNullOrEmpty(path)) return fallback;
        string folder = Contract.FolderName(path);
        return string.IsNullOrEmpty(folder) ? fallback : folder;
    }

    static string FirstString(List<object> list)
    {
        if (list == null) return null;
        foreach (object item in list)
        {
            string s = item as string;
            if (!string.IsNullOrWhiteSpace(s)) return s;
        }
        return null;
    }

    static string NonEmpty(string value)
    {
        return string.IsNullOrWhiteSpace(value) ? null : value;
    }
}
