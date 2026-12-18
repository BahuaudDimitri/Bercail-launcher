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
    protected abstract Dictionary<string, Func<JsonObject, string>> Events { get; }

    public bool Knows(string eventName)
    {
        return !string.IsNullOrEmpty(eventName) && Events.ContainsKey(eventName);
    }

    public string State(JsonObject obj, string eventName)
    {
        Func<JsonObject, string> rule;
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

    /// <summary>Les notifications qui veulent vraiment une réponse ; idle_prompt (60 s après la fin) n'en est pas.</summary>
    public static readonly string[] WaitingNotifications = { "elicitation_dialog", "elicitation_url_dialog" };

    static readonly Dictionary<string, Func<JsonObject, string>> Table = new Dictionary<string, Func<JsonObject, string>>
    {
        { "UserPromptSubmit", o => "work" },
        { "PreToolUse", o => o.GetString("tool_name") == AskTool ? "wait" : "work" },
        // Après n'importe quel outil, Claude travaille : c'est ce qui efface le « wait » d'une permission accordée.
        { "PostToolUse", o => "work" },
        { "PostToolUseFailure", o => "work" },
        { "PermissionRequest", o => "wait" },
        { "Notification", o => Array.IndexOf(WaitingNotifications, o.GetString("notification_type")) >= 0 ? "wait" : null },
        { "Stop", o => "done" },
        { "StopFailure", o => "fail" },
        // Échap ne déclenche pas Stop : sans ça, la session resterait « travaille » puis somnolente.
        { "Interrupt", o => "done" },
        { "SessionEnd", o => "off" },
        { "SessionStart", o => null },
        { "SubagentStart", o => null },
        { "SubagentStop", o => null },
    };

    public override string Agent { get { return "claude"; } }
    protected override Dictionary<string, Func<JsonObject, string>> Events { get { return Table; } }

    public override bool Recognizes(JsonObject obj)
    {
        return obj.ContainsKey("hook_event_name") || obj.ContainsKey("session_id");
    }

    public override string EventName(JsonObject obj) { return obj.GetString("hook_event_name"); }
    public override string SessionId(JsonObject obj) { return NonEmpty(obj.GetString("session_id")); }
    public override string Folder(JsonObject obj) { return NonEmpty(obj.GetString("cwd")); }
}

sealed class AntigravityAdapter : AgentAdapter
{
    public const string AskTool = "ask_question";

    static readonly string[] FailureReasons =
    {
        "ERROR",
        "MAX_INVOCATIONS",
        "MAX_FORCED_INVOCATIONS",
        "MAX_TOKEN_BUDGET_EXCEEDED"
    };

    static readonly Dictionary<string, Func<JsonObject, string>> Table = new Dictionary<string, Func<JsonObject, string>>
    {
        { "PreInvocation", o => "work" },
        { "PreToolUse", o => ToolName(o) == AskTool ? "wait" : "work" },
        { "PostToolUse", o => ToolName(o) == AskTool ? "work" : null },
        { "Stop", StopState },
        { "SessionStart", o => null },
        { "PostInvocation", o => null },
    };

    public override string Agent { get { return "antigravity"; } }
    protected override Dictionary<string, Func<JsonObject, string>> Events { get { return Table; } }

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

    static string ToolName(JsonObject obj)
    {
        JsonObject toolCall = obj.GetObject("toolCall");
        return toolCall != null ? toolCall.GetString("name") : null;
    }

    static string StopState(JsonObject obj)
    {
        string reason = obj.GetString("terminationReason");
        if (!string.IsNullOrEmpty(obj.GetString("error")) || Array.IndexOf(FailureReasons, reason) >= 0) return "fail";
        // Annulé par toi : la session a fini, elle ne disparaît pas.
        return "done";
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
        if (string.IsNullOrWhiteSpace(json)) return null;
        JsonObject obj;
        try
        {
            obj = Json.ParseObject(json);
        }
        catch (FormatException)
        {
            Report(unknown, "?\tJSON illisible");
            return null;
        }

        AgentAdapter adapter = Adapters.FirstOrDefault(a => a.Recognizes(obj));
        if (adapter == null)
        {
            Report(unknown, "?\tclés : " + string.Join(",", obj.Entries.Select(p => p.Key).OrderBy(k => k, StringComparer.Ordinal).ToArray()));
            return null;
        }

        string eventName = adapter.EventName(obj);
        if (!adapter.Knows(eventName))
        {
            Report(unknown, adapter.Agent + "\t" + (string.IsNullOrEmpty(eventName) ? "(sans nom)" : eventName));
            return null;
        }

        string state = adapter.State(obj, eventName);
        if (state == null) return null;

        string sessionId = adapter.SessionId(obj) ?? adapter.Agent;
        string name = FolderOrDefault(adapter.Folder(obj), adapter.Agent);
        return new HookMessage(Contract.IdOf(sessionId), name, state);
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
