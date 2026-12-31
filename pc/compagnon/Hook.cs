// Traduit un événement de hook (Antigravity, Claude Code…) en message du contrat Bercail.
// Un adaptateur par outil : pour brancher un nouvel agent, ajouter une classe AgentAdapter et sa ligne dans Adapters,
// puis des tests qui rejouent ses vrais événements (voir RunHookTests). Rien d'autre ne change.
using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;

sealed class HookMessage
{
    public string Id { get; private set; }
    public string Name { get; private set; }
    public string State { get; private set; }
    public string Work { get; private set; }
    public bool IsSubagent { get; private set; }
    public string SubagentId { get; private set; }
    public bool IsSubagentStop { get; private set; }

    public HookMessage(string id, string name, string state)
        : this(id, name, state, null, false, null, false)
    {
    }

    public HookMessage(string id, string name, string state, bool isSubagent)
        : this(id, name, state, null, isSubagent, isSubagent ? "sub" : null, false)
    {
    }

    public HookMessage(string id, string name, string state, string work, bool isSubagent, string subagentId, bool isSubagentStop)
    {
        Id = id;
        Name = name;
        State = state;
        Work = state == "work" && Contract.IsWork(work) ? work : null;
        IsSubagent = isSubagent;
        SubagentId = subagentId;
        IsSubagentStop = isSubagentStop;
    }

    public string ToContractLine()
    {
        return Contract.Line(Id, Name, State, Work, 0);
    }

    public string ToPipeLine()
    {
        string line = Id + "\t" + Name.Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' ') + "\t" + State;
        string subKey = string.IsNullOrEmpty(SubagentId) ? "sub" : SubagentId;
        if (IsSubagentStop) line += "\tsubend=" + subKey;
        else if (IsSubagent) line += "\tsub=" + subKey;
        if (State == "work" && !string.IsNullOrEmpty(Work) && !IsSubagentStop) line += "\twork=" + Work;
        return line;
    }
}

sealed class HookOutcome
{
    public string State { get; private set; }
    public string Work { get; private set; }
    public bool IsSubagentStop { get; private set; }

    public HookOutcome(string state, string work, bool isSubagentStop)
    {
        State = state;
        Work = work;
        IsSubagentStop = isSubagentStop;
    }

    public static HookOutcome Of(string state)
    {
        return state == null ? null : new HookOutcome(state, null, false);
    }

    public static HookOutcome Working(string work)
    {
        return new HookOutcome("work", work, false);
    }

    public static HookOutcome SubagentStop()
    {
        return new HookOutcome("work", null, true);
    }
}

/// <summary>
/// Ce qu'il faut savoir d'un outil : le reconnaître, lire sa session et son dossier, et une table
/// événement → état. Un événement de la table qui rend null est connu et volontairement sans effet ; un événement
/// absent de la table est inconnu : il ne change rien et part dans le journal des inconnus.
/// </summary>
abstract class AgentAdapter
{
    public abstract string Agent { get; }
    public abstract bool Recognizes(JsonObject obj);
    public abstract string EventName(JsonObject obj);
    public abstract string SessionId(JsonObject obj);
    public abstract string Folder(JsonObject obj);
    public virtual bool IsSubagent(JsonObject obj) { return false; }
    public virtual string SubagentId(JsonObject obj) { return null; }
    protected abstract Dictionary<string, Func<JsonObject, HookOutcome>> Events { get; }

    public bool Knows(string eventName)
    {
        return !string.IsNullOrEmpty(eventName) && Events.ContainsKey(eventName);
    }

    public HookOutcome Outcome(JsonObject obj, string eventName)
    {
        Func<JsonObject, HookOutcome> rule;
        return Events.TryGetValue(eventName, out rule) ? rule(obj) : null;
    }

    protected static string NonEmpty(string value)
    {
        return string.IsNullOrWhiteSpace(value) ? null : value;
    }
}

sealed class ClaudeAdapter : AgentAdapter
{
    public const string AskTool = "AskUserQuestion";

    static readonly string[] ReadTools =
    {
        "Read", "Grep", "Glob", "WebFetch", "WebSearch", "LS", "ListMcpResourcesTool", "ReadMcpResourceTool"
    };

    static readonly string[] ThinkTools =
    {
        "Agent", "Task", "TodoWrite", "Skill"
    };

    /// <summary>Les notifications qui veulent vraiment une réponse ; idle_prompt (60 s après la fin) n'en est pas.</summary>
    public static readonly string[] WaitingNotifications = { "elicitation_dialog", "elicitation_url_dialog" };

    static readonly Dictionary<string, Func<JsonObject, HookOutcome>> Table = new Dictionary<string, Func<JsonObject, HookOutcome>>
    {
        { "UserPromptSubmit", o => HookOutcome.Working("think") },
        { "PreToolUse", o => o.GetString("tool_name") == AskTool ? HookOutcome.Of("wait") : HookOutcome.Working(WorkForTool(o.GetString("tool_name"))) },
        // Après n'importe quel outil, Claude travaille : c'est ce qui efface le « wait » d'une permission accordée.
        { "PostToolUse", o => HookOutcome.Working(o.GetString("tool_name") == AskTool ? "think" : WorkForTool(o.GetString("tool_name"))) },
        { "PostToolUseFailure", o => HookOutcome.Working(o.GetString("tool_name") == AskTool ? "think" : WorkForTool(o.GetString("tool_name"))) },
        { "PermissionRequest", o => HookOutcome.Of("wait") },
        { "Notification", o => Array.IndexOf(WaitingNotifications, o.GetString("notification_type")) >= 0 ? HookOutcome.Of("wait") : null },
        { "Stop", o => IsSubagentObject(o) ? HookOutcome.SubagentStop() : HookOutcome.Of("done") },
        { "StopFailure", o => IsSubagentObject(o) ? HookOutcome.SubagentStop() : HookOutcome.Of("fail") },
        // Échap ne déclenche pas Stop : sans ça, la session resterait « travaille » puis somnolente.
        { "Interrupt", o => IsSubagentObject(o) ? HookOutcome.SubagentStop() : HookOutcome.Of("done") },
        { "SessionEnd", o => HookOutcome.Of("off") },
        { "SessionStart", o => null },
        { "SubagentStart", o => HookOutcome.Working("think") },
        { "SubagentStop", o => HookOutcome.SubagentStop() },
    };

    public override string Agent { get { return "claude"; } }
    protected override Dictionary<string, Func<JsonObject, HookOutcome>> Events { get { return Table; } }

    public override bool Recognizes(JsonObject obj)
    {
        return obj.ContainsKey("hook_event_name") || obj.ContainsKey("session_id");
    }

    public override string EventName(JsonObject obj) { return obj.GetString("hook_event_name"); }
    public override string SessionId(JsonObject obj) { return NonEmpty(obj.GetString("session_id")); }
    public override string Folder(JsonObject obj) { return NonEmpty(obj.GetString("cwd")); }

    public override bool IsSubagent(JsonObject obj)
    {
        string evt = obj.GetString("hook_event_name");
        return evt == "SubagentStart" || evt == "SubagentStop" || IsSubagentObject(obj);
    }

    public override string SubagentId(JsonObject obj)
    {
        string agentId = NonEmpty(obj.GetString("agent_id"));
        return agentId != null ? Contract.IdOf(agentId) : "sub";
    }

    static bool IsSubagentObject(JsonObject obj)
    {
        return NonEmpty(obj.GetString("agent_id")) != null;
    }

    static string WorkForTool(string toolName)
    {
        if (string.IsNullOrEmpty(toolName)) return "think";
        if (Array.IndexOf(ReadTools, toolName) >= 0) return "read";
        if (Array.IndexOf(ThinkTools, toolName) >= 0) return "think";
        return "code";
    }
}

sealed class AntigravityAdapter : AgentAdapter
{
    public const string AskTool = "ask_question";

    static readonly string[] ReadTools =
    {
        "read_file", "read_resource", "list_resources", "search_web", "search_marketplace",
        "view_file", "grep_search", "find_by_name", "list_dir"
    };

    static readonly string[] ThinkTools =
    {
        "invoke_subagent", "define_subagent", "send_message", "exit_plan_mode", "swarm"
    };

    static readonly string[] FailureReasons =
    {
        "ERROR",
        "MAX_INVOCATIONS",
        "MAX_FORCED_INVOCATIONS",
        "MAX_TOKEN_BUDGET_EXCEEDED"
    };

    static readonly Dictionary<string, Func<JsonObject, HookOutcome>> Table = new Dictionary<string, Func<JsonObject, HookOutcome>>
    {
        { "PreInvocation", o => HookOutcome.Working("think") },
        { "PreToolUse", o => ToolName(o) == AskTool ? HookOutcome.Of("wait") : HookOutcome.Working(WorkForTool(ToolName(o))) },
        { "PostToolUse", o => ToolName(o) == AskTool ? HookOutcome.Working("think") : null },
        { "Stop", StopOutcome },
        { "SessionStart", o => null },
        { "PostInvocation", o => null },
    };

    public override string Agent { get { return "antigravity"; } }
    protected override Dictionary<string, Func<JsonObject, HookOutcome>> Events { get { return Table; } }

    public override bool Recognizes(JsonObject obj)
    {
        return obj.ContainsKey("hookEventName") || obj.ContainsKey("conversationId");
    }

    public override string EventName(JsonObject obj) { return obj.GetString("hookEventName"); }

    /// <summary>Un sous-agent a son propre conversationId : rootConversationId les ramène à une seule session.</summary>
    public override string SessionId(JsonObject obj)
    {
        return NonEmpty(obj.GetString("rootConversationId")) ?? NonEmpty(obj.GetString("conversationId"));
    }

    public override string Folder(JsonObject obj)
    {
        return NonEmpty(obj.GetString("cwd")) ?? FirstString(obj.GetArray("workspacePaths"));
    }

    public override bool IsSubagent(JsonObject obj)
    {
        return IsSubagentObject(obj);
    }

    public override string SubagentId(JsonObject obj)
    {
        string conv = NonEmpty(obj.GetString("conversationId"));
        return conv != null ? Contract.IdOf(conv) : "sub";
    }

    static bool IsSubagentObject(JsonObject obj)
    {
        if (NonEmpty(obj.GetString("parentConversationId")) != null) return true;
        string conv = NonEmpty(obj.GetString("conversationId"));
        string root = NonEmpty(obj.GetString("rootConversationId"));
        return root != null && conv != null && !string.Equals(root, conv, StringComparison.Ordinal);
    }

    static string ToolName(JsonObject obj)
    {
        JsonObject toolCall = obj.GetObject("toolCall");
        return toolCall != null ? toolCall.GetString("name") : null;
    }

    static string WorkForTool(string toolName)
    {
        if (string.IsNullOrEmpty(toolName)) return "think";
        if (Array.IndexOf(ReadTools, toolName) >= 0) return "read";
        if (Array.IndexOf(ThinkTools, toolName) >= 0) return "think";
        return "code";
    }

    static HookOutcome StopOutcome(JsonObject obj)
    {
        // Un sous-agent qui finit ou échoue retire seulement son satellite, sans fermer la session parente.
        if (IsSubagentObject(obj)) return HookOutcome.SubagentStop();
        string reason = obj.GetString("terminationReason");
        if (!string.IsNullOrEmpty(obj.GetString("error")) || Array.IndexOf(FailureReasons, reason) >= 0) return HookOutcome.Of("fail");
        // Annulé par toi : la session a fini, elle ne disparaît pas.
        if (reason == "USER_CANCELED") return HookOutcome.Of("done");
        // Tâche de fond ou sous-agent encore actif : la session travaille toujours.
        if (obj.GetBool("fullyIdle") == false) return HookOutcome.Working("think");
        return HookOutcome.Of("done");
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
}

static class Hook
{
    public static readonly AgentAdapter[] Adapters = { new AntigravityAdapter(), new ClaudeAdapter() };

    public static HookMessage Translate(string json)
    {
        return Translate(json, null);
    }

    /// <summary>
    /// unknown reçoit une ligne courte quand l'événement n'est pas compris : l'outil et le nom de l'événement, ou
    /// les seules clés du JSON pour un outil inconnu. Jamais de valeur : pas de prompt, de code ni de chemin.
    /// </summary>
    public static HookMessage Translate(string json, Action<string> unknown)
    {
        return Translate(json, unknown, null);
    }

    public static HookMessage Translate(string json, Action<string> unknown, Action<string> trace)
    {
        if (string.IsNullOrWhiteSpace(json)) return null;
        JsonObject obj;
        try
        {
            obj = Json.ParseObject(json);
        }
        catch (FormatException)
        {
            Report(unknown, "?\tJSON illisible");
            if (trace != null) Report(trace, "agent=?\tevent=?\tparse=error");
            return null;
        }

        AgentAdapter adapter = Adapters.FirstOrDefault(a => a.Recognizes(obj));
        if (adapter == null)
        {
            Report(unknown, "?\tclés : " + string.Join(",", obj.Entries.Select(p => p.Key).OrderBy(k => k, StringComparer.Ordinal).ToArray()));
            if (trace != null) Report(trace, DescribeForTrace(obj, null, null, null));
            return null;
        }

        string eventName = adapter.EventName(obj);
        if (!adapter.Knows(eventName))
        {
            Report(unknown, adapter.Agent + "\t" + (string.IsNullOrEmpty(eventName) ? "(sans nom)" : eventName));
            if (trace != null) Report(trace, DescribeForTrace(obj, adapter, eventName, null));
            return null;
        }

        HookOutcome outcome = adapter.Outcome(obj, eventName);
        if (outcome == null)
        {
            if (trace != null) Report(trace, DescribeForTrace(obj, adapter, eventName, null));
            return null;
        }

        string sessionId = adapter.SessionId(obj) ?? adapter.Agent;
        string name = FolderOrDefault(adapter.Folder(obj), adapter.Agent);
        bool isSub = adapter.IsSubagent(obj);
        bool subWork = isSub && outcome.State == "work" && !outcome.IsSubagentStop;
        string subId = (subWork || outcome.IsSubagentStop) ? adapter.SubagentId(obj) : null;
        HookMessage message = new HookMessage(
            Contract.IdOf(sessionId),
            name,
            outcome.State,
            outcome.Work,
            subWork,
            subId,
            outcome.IsSubagentStop);
        if (trace != null) Report(trace, DescribeForTrace(obj, adapter, eventName, message));
        return message;
    }

    public static string DescribeForTrace(JsonObject obj, AgentAdapter adapter, string eventName, HookMessage message)
    {
        string convRaw = obj.GetString("conversationId") ?? obj.GetString("session_id");
        JsonObject toolCall = obj.GetObject("toolCall");
        string tool = toolCall != null ? toolCall.GetString("name") : obj.GetString("tool_name");
        string reason = obj.GetString("terminationReason") ?? obj.GetString("notification_type");
        bool? idle = obj.GetBool("fullyIdle");
        bool? cont = obj.GetBool("continuationActive");
        List<object> ws = obj.GetArray("workspacePaths");
        string keys = string.Join(",", obj.Entries.Select(p => p.Key).OrderBy(k => k, StringComparer.Ordinal).ToArray());

        return "agent=" + (adapter != null ? adapter.Agent : "?") +
            "\tevent=" + DashIfEmpty(eventName) +
            "\tconv=" + HashOrDash(convRaw) +
            "\troot=" + HashOrDash(obj.GetString("rootConversationId")) +
            "\tparent=" + HashOrDash(obj.GetString("parentConversationId")) +
            "\tagentId=" + HashOrDash(obj.GetString("agent_id")) +
            "\tsub=" + (adapter != null && adapter.IsSubagent(obj) ? "1" : "0") +
            "\ttool=" + DashIfEmpty(tool) +
            "\treason=" + DashIfEmpty(reason) +
            "\tidle=" + (idle.HasValue ? (idle.Value ? "true" : "false") : "-") +
            "\tcont=" + (cont.HasValue ? (cont.Value ? "true" : "false") : "-") +
            "\terr=" + (!string.IsNullOrEmpty(obj.GetString("error")) ? "1" : "0") +
            "\tcwd=" + (!string.IsNullOrWhiteSpace(obj.GetString("cwd")) ? "1" : "0") +
            "\tws=" + (ws != null ? ws.Count.ToString() : "0") +
            "\tfolder=" + (message != null ? message.Name : "-") +
            "\tout=" + (message != null ? message.State : "null") +
            "\tkeys=" + keys;
    }

    static string DashIfEmpty(string value)
    {
        return string.IsNullOrWhiteSpace(value) ? "-" : value.Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' ');
    }

    static string HashOrDash(string value)
    {
        return string.IsNullOrWhiteSpace(value) ? "-" : Contract.IdOf(value);
    }

    static void Report(Action<string> unknown, string line)
    {
        if (unknown != null) unknown(line.Replace('\r', ' ').Replace('\n', ' '));
    }

    static string FolderOrDefault(string path, string fallback)
    {
        if (string.IsNullOrEmpty(path)) return fallback;
        string folder = Contract.FolderName(path);
        return string.IsNullOrEmpty(folder) ? fallback : folder;
    }
}

/// <summary>compagnon.trace.txt à côté du .exe : activé seulement si compagnon.trace existe (métadonnées uniquement).</summary>
static class TraceLog
{
    public const string FlagFileName = "compagnon.trace";
    public const string FileName = "compagnon.trace.txt";
    const long MaxBytes = 64 * 1024;

    public static bool Enabled()
    {
        try
        {
            return File.Exists(Path.Combine(AppDomain.CurrentDomain.BaseDirectory, FlagFileName));
        }
        catch
        {
            return false;
        }
    }

    public static void Append(string line)
    {
        if (!Enabled()) return;
        try
        {
            string file = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, FileName);
            if (File.Exists(file) && new FileInfo(file).Length > MaxBytes) File.Delete(file);
            File.AppendAllText(file, DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss.fff") + "\t" + line + "\r\n",
                new UTF8Encoding(false));
        }
        catch
        {
            // La trace ne doit jamais faire échouer un hook.
        }
    }

    public static int SetEnabled(bool enable)
    {
        string flag = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, FlagFileName);
        if (enable)
        {
            File.WriteAllText(flag, "", new UTF8Encoding(false));
            Console.WriteLine("Trace activée : " + Path.Combine(AppDomain.CurrentDomain.BaseDirectory, FileName));
        }
        else
        {
            if (File.Exists(flag)) File.Delete(flag);
            Console.WriteLine("Trace désactivée.");
        }
        return 0;
    }
}

/// <summary>compagnon.inconnus.txt à côté du .exe : un événement par ligne, remis à zéro au-delà de 64 Ko.</summary>
static class UnknownLog
{
    public const string FileName = "compagnon.inconnus.txt";
    const long MaxBytes = 64 * 1024;

    public static void Append(string line)
    {
        try
        {
            string file = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, FileName);
            if (File.Exists(file) && new FileInfo(file).Length > MaxBytes) File.Delete(file);
            File.AppendAllText(file, DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "\t" + line + "\r\n",
                new UTF8Encoding(false));
        }
        catch
        {
            // Le journal ne doit jamais faire échouer un hook.
        }
    }
}
