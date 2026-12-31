// Le programme du PC pour le compagnon de Bercail : il joint le Pixel appairé en Bluetooth (RFCOMM) et lui envoie
// la liste des sessions ouvertes, une ligne JSON par envoi. C'est le PC qui tient la liste (dans un petit fichier,
// puisque chaque appel est un nouveau processus) ; le téléphone l'affiche telle quelle et ne répond jamais.
//
// Compilé par construire.cmd avec le csc.exe de .NET Framework 4 (C# 5 seulement : ni $"…", ni =>, ni out var).
// Usage : voir Aide() plus bas, ou « envoyer.exe » sans rien.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Pipes;
using System.Net;
using System.Net.Sockets;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using Microsoft.Win32;

[assembly: AssemblyTitle("Bercail Compagnon")]
[assembly: AssemblyDescription("Relais Bluetooth local pour le compagnon de bureau Bercail")]
[assembly: AssemblyProduct("Bercail")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: AssemblyFileVersion("1.0.0.0")]

/// <summary>Le contrat de message, le même que celui du téléphone (companionSessionsOf).</summary>
static class Contract
{
    public const int MaxNameLength = 12;
    public const int MaxSessions = 6;
    public const int MaxSubagents = 9;
    public static readonly string[] States = { "work", "wait", "done", "fail", "off" };
    public static readonly string[] WorkKinds = { "read", "think", "code" };

    public static bool IsState(string state)
    {
        return Array.IndexOf(States, state) >= 0;
    }

    public static bool IsWork(string work)
    {
        return !string.IsNullOrEmpty(work) && Array.IndexOf(WorkKinds, work) >= 0;
    }

    public static string Line(string id, string name, string state)
    {
        return Line(id, name, state, null, 0);
    }

    public static string Line(string id, string name, string state, string work, int subagents)
    {
        string cut = name.Length > MaxNameLength ? name.Substring(0, MaxNameLength) : name;
        StringBuilder json = new StringBuilder();
        json.Append("{\"id\":\"").Append(id)
            .Append("\",\"name\":\"").Append(Escape(cut))
            .Append("\",\"state\":\"").Append(state).Append("\"");
        if (state == "work" && IsWork(work))
            json.Append(",\"work\":\"").Append(work).Append("\"");
        if (state == "work" && subagents > 0)
        {
            int clamped = subagents > MaxSubagents ? MaxSubagents : subagents;
            json.Append(",\"subs\":\"").Append(clamped).Append("\"");
        }
        json.Append("}");
        return json.ToString();
    }

    /// <summary>La ligne de toutes les sessions ouvertes, la plus récente d'abord : {"sessions":[…]}.</summary>
    public static string Line(IList<Entry> sessions)
    {
        List<string> items = new List<string>();
        for (int i = 0; i < sessions.Count && i < MaxSessions; i++)
            items.Add(Line(sessions[i].Id, sessions[i].Name, sessions[i].State, sessions[i].Work, sessions[i].Subagents));
        return "{\"sessions\":[" + string.Join(",", items.ToArray()) + "]}";
    }

    /// <summary>Le début du SHA-256 de l'identifiant de session : jamais l'identifiant lui-même.</summary>
    public static string IdOf(string session)
    {
        using (SHA256 sha = SHA256.Create())
        {
            byte[] hash = sha.ComputeHash(Encoding.UTF8.GetBytes(session));
            return BitConverter.ToString(hash, 0, 4).Replace("-", "").ToLowerInvariant();
        }
    }

    /// <summary>Le nom du dossier, jamais son chemin complet.</summary>
    public static string FolderName(string path)
    {
        string trimmed = path.TrimEnd('\\', '/');
        return trimmed.Substring(trimmed.LastIndexOfAny(new[] { '\\', '/' }) + 1);
    }

    static string Escape(string text)
    {
        StringBuilder escaped = new StringBuilder();
        foreach (char c in text)
        {
            if (c == '"' || c == '\\') escaped.Append('\\').Append(c);
            else if (c < ' ') escaped.Append("\\u").Append(((int)c).ToString("x4"));
            else escaped.Append(c);
        }
        return escaped.ToString();
    }
}

/// <summary>Une session ouverte : son id (début du SHA-256), son dossier, son état, sa dernière activité et ses sous-agents.</summary>
sealed class Entry
{
    public readonly string Id;
    public readonly string Name;
    public readonly string State;
    public readonly DateTime UpdatedUtc;
    public readonly string Work;
    public readonly int Subagents;
    public readonly Dictionary<string, DateTime> ActiveSubagents;

    public Entry(string id, string name, string state)
        : this(id, name, state, DateTime.UtcNow, null, 0, null)
    {
    }

    public Entry(string id, string name, string state, DateTime updatedUtc)
        : this(id, name, state, updatedUtc, null, 0, null)
    {
    }

    public Entry(string id, string name, string state, DateTime updatedUtc, string work, int subagents, Dictionary<string, DateTime> activeSubagents)
    {
        Id = id;
        Name = name;
        State = state;
        UpdatedUtc = updatedUtc.Kind == DateTimeKind.Utc ? updatedUtc : updatedUtc.ToUniversalTime();
        Work = state == "work" && Contract.IsWork(work) ? work : null;
        if (activeSubagents != null && activeSubagents.Count > 0)
        {
            ActiveSubagents = new Dictionary<string, DateTime>(activeSubagents, StringComparer.Ordinal);
            Subagents = ClampSubagents(ActiveSubagents.Count);
        }
        else
        {
            ActiveSubagents = new Dictionary<string, DateTime>(StringComparer.Ordinal);
            Subagents = state == "work" ? ClampSubagents(subagents) : 0;
        }
    }

    static int ClampSubagents(int value)
    {
        if (value < 0) return 0;
        return value > Contract.MaxSubagents ? Contract.MaxSubagents : value;
    }
}

/// <summary>
/// La liste des sessions ouvertes, tenue par le PC : une session qui change passe en tête, « off » la retire, six
/// au plus. Elle se garde dans un fichier, une session par ligne (id, nom, état, horodatage Unix, activité, sous-agents).
/// </summary>
static class Sessions
{
    static readonly DateTime Epoch = new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc);
    public static readonly TimeSpan WorkTtl = TimeSpan.FromMinutes(25);
    public static readonly TimeSpan WaitTtl = TimeSpan.FromMinutes(30);
    public static readonly TimeSpan FailTtl = TimeSpan.FromMinutes(15);
    public static readonly TimeSpan DoneTtl = TimeSpan.FromMinutes(5);
    public static readonly TimeSpan SubagentTtl = TimeSpan.FromMinutes(10);

    public static List<Entry> Update(IList<Entry> sessions, string id, string name, string state)
    {
        return Update(sessions, id, name, state, DateTime.UtcNow, false, null, null, false);
    }

    public static List<Entry> Update(IList<Entry> sessions, string id, string name, string state, DateTime nowUtc, bool subagentActivity)
    {
        return Update(sessions, id, name, state, nowUtc, subagentActivity, null, subagentActivity ? "sub" : null, false);
    }

    public static List<Entry> Update(
        IList<Entry> sessions,
        string id,
        string name,
        string state,
        DateTime nowUtc,
        bool subagentActivity,
        string work,
        string subagentId,
        bool subagentEnd)
    {
        int existingIndex = -1;
        Entry existing = null;
        for (int i = 0; i < sessions.Count; i++)
        {
            if (sessions[i].Id == id)
            {
                existingIndex = i;
                existing = sessions[i];
                break;
            }
        }

        if (subagentEnd)
        {
            if (existing == null) return new List<Entry>(sessions);
            Dictionary<string, DateTime> trimmed = PruneSubagents(existing.ActiveSubagents, nowUtc);
            trimmed.Remove(string.IsNullOrEmpty(subagentId) ? "sub" : subagentId);
            List<Entry> updated = new List<Entry>(sessions);
            updated[existingIndex] = new Entry(
                existing.Id,
                existing.Name,
                existing.State,
                existing.UpdatedUtc,
                existing.Work,
                trimmed.Count,
                trimmed);
            return updated;
        }

        // Un signal de sous-agent rafraîchit « work » (ou l'ouvre s'il n'existe pas), sans jamais écraser wait/done/fail du parent.
        if (subagentActivity && existing != null && existing.State != "work")
            return new List<Entry>(sessions);

        string chosenName = name;
        if (existing != null && !IsFallbackName(existing.Name) && IsFallbackName(name))
            chosenName = existing.Name;

        string chosenWork = null;
        if (state == "work")
        {
            if (Contract.IsWork(work)) chosenWork = work;
            else if (existing != null && existing.State == "work") chosenWork = existing.Work;
        }

        Dictionary<string, DateTime> active = new Dictionary<string, DateTime>(StringComparer.Ordinal);
        if (state == "work" || state == "wait")
        {
            if (existing != null) active = PruneSubagents(existing.ActiveSubagents, nowUtc);
            if (subagentActivity && state == "work")
                active[string.IsNullOrEmpty(subagentId) ? "sub" : subagentId] = nowUtc;
        }

        List<Entry> next = new List<Entry>();
        if (state != "off")
            next.Add(new Entry(id, chosenName, state, nowUtc, chosenWork, active.Count, active));
        foreach (Entry entry in sessions)
            if (entry.Id != id && next.Count < Contract.MaxSessions) next.Add(entry);
        return next;
    }

    public static TimeSpan TtlFor(string state)
    {
        if (state == "work") return WorkTtl;
        if (state == "wait") return WaitTtl;
        if (state == "fail") return FailTtl;
        return DoneTtl;
    }

    public static List<Entry> Prune(IList<Entry> sessions, DateTime nowUtc)
    {
        List<Entry> kept = new List<Entry>();
        foreach (Entry entry in sessions)
        {
            TimeSpan limit = TtlFor(entry.State);
            if ((nowUtc - entry.UpdatedUtc) >= limit) continue;
            Dictionary<string, DateTime> active = PruneSubagents(entry.ActiveSubagents, nowUtc);
            if (active.Count != entry.ActiveSubagents.Count)
                kept.Add(new Entry(entry.Id, entry.Name, entry.State, entry.UpdatedUtc, entry.Work, active.Count, active));
            else
                kept.Add(entry);
        }
        return kept;
    }

    static Dictionary<string, DateTime> PruneSubagents(Dictionary<string, DateTime> source, DateTime nowUtc)
    {
        Dictionary<string, DateTime> kept = new Dictionary<string, DateTime>(StringComparer.Ordinal);
        if (source == null) return kept;
        foreach (KeyValuePair<string, DateTime> pair in source)
        {
            if ((nowUtc - pair.Value) < SubagentTtl) kept[pair.Key] = pair.Value;
        }
        return kept;
    }

    public static string Write(IList<Entry> sessions)
    {
        StringBuilder text = new StringBuilder();
        foreach (Entry entry in sessions)
        {
            long unixSeconds = (long)(entry.UpdatedUtc - Epoch).TotalSeconds;
            if (unixSeconds < 0) unixSeconds = 0;
            text.Append(entry.Id).Append('\t')
                .Append(entry.Name.Replace('\t', ' ').Replace('\n', ' ')).Append('\t')
                .Append(entry.State).Append('\t')
                .Append(unixSeconds).Append('\t')
                .Append(string.IsNullOrEmpty(entry.Work) ? "-" : entry.Work).Append('\t')
                .Append(entry.Subagents).Append('\n');
        }
        return text.ToString();
    }

    /// <summary>Une ligne abîmée est sautée ; les anciens formats à 3 ou 4 colonnes restent lus.</summary>
    public static List<Entry> Read(string text)
    {
        List<Entry> sessions = new List<Entry>();
        DateTime now = DateTime.UtcNow;
        foreach (string line in text.Split('\n'))
        {
            string[] parts = line.TrimEnd('\r').Split('\t');
            if ((parts.Length != 3 && parts.Length != 4 && parts.Length != 6) ||
                parts[0].Length != 8 || !Contract.IsState(parts[2]) || parts[2] == "off")
                continue;
            DateTime updated = now;
            if (parts.Length >= 4)
            {
                long unixSeconds;
                if (!long.TryParse(parts[3], out unixSeconds) || unixSeconds < 0 || unixSeconds > 4102444800L)
                    continue;
                updated = Epoch.AddSeconds(unixSeconds);
            }
            string work = null;
            int subs = 0;
            if (parts.Length == 6)
            {
                if (Contract.IsWork(parts[4])) work = parts[4];
                int parsedSubs;
                if (int.TryParse(parts[5], out parsedSubs) && parsedSubs > 0) subs = parsedSubs;
            }
            sessions.Add(new Entry(parts[0], parts[1], parts[2], updated, work, subs, null));
        }
        return sessions;
    }

    static bool IsFallbackName(string name)
    {
        return string.IsNullOrWhiteSpace(name) || name == "antigravity" || name == "claude";
    }
}

/// <summary>Le Bluetooth de Windows par Winsock : famille AF_BTH (32), protocole RFCOMM (3).</summary>
static class Bluetooth
{
    /// <summary>Le service du compagnon, le même que COMPANION_SERVICE dans Bercail.</summary>
    public static readonly Guid Service = new Guid("e433c386-d14e-45b0-a81a-21521aba92aa");

    const AddressFamily AfBth = (AddressFamily)32;
    const ProtocolType Rfcomm = (ProtocolType)3;

    public static ulong ParseAddress(string text)
    {
        string hex = text.Trim().Replace(":", "").Replace("-", "");
        ulong address;
        if (hex.Length != 12 || !ulong.TryParse(hex, System.Globalization.NumberStyles.HexNumber, null, out address))
            throw new FormatException("Adresse Bluetooth illisible : « " + text + " » (attendu : AA:BB:CC:DD:EE:FF)");
        return address;
    }

    /// <summary>
    /// SOCKADDR_BTH, 30 octets : famille, adresse, UUID du service, canal. Canal 0 avec un UUID : Windows cherche
    /// lui-même le canal du service sur le téléphone (SDP), car Android le choisit au hasard.
    /// </summary>
    public static byte[] SocketAddressBytes(ulong address, Guid service)
    {
        byte[] bytes = new byte[30];
        bytes[0] = 32;
        for (int i = 0; i < 8; i++) bytes[2 + i] = (byte)(address >> (8 * i));
        Array.Copy(service.ToByteArray(), 0, bytes, 10, 16);
        return bytes;
    }

    public static Socket Connect(ulong address)
    {
        Socket socket = new Socket(AfBth, SocketType.Stream, Rfcomm);
        try
        {
            socket.Connect(new Endpoint(address));
            return socket;
        }
        catch
        {
            socket.Close();
            throw;
        }
    }

    sealed class Endpoint : EndPoint
    {
        readonly ulong address;

        public Endpoint(ulong address)
        {
            this.address = address;
        }

        public override AddressFamily AddressFamily
        {
            get { return AfBth; }
        }

        public override SocketAddress Serialize()
        {
            byte[] bytes = SocketAddressBytes(address, Service);
            SocketAddress socketAddress = new SocketAddress(AfBth, bytes.Length);
            for (int i = 2; i < bytes.Length; i++) socketAddress[i] = bytes[i];
            return socketAddress;
        }

        public override EndPoint Create(SocketAddress socketAddress)
        {
            return this;
        }
    }
}

/// <summary>
/// Hors socle, chaque tentative réveille la radio du téléphone : on retente de moins en moins, puis on abandonne
/// jusqu'au prochain changement d'état.
/// </summary>
static class Retry
{
    public static readonly int[] DelaysSeconds = { 0, 5, 10, 30, 60 };
}

/// <summary>
/// Le Bluetooth du PC (adaptateur Intel) se bloque parfois : chaque essai finit en TimedOut à 5 s alors que le
/// téléphone écoute, jusqu'à ce qu'on le coupe et le rallume. Après deux TimedOut de suite, le programme le fait
/// lui-même : une seule fois tant qu'aucune connexion n'a réussi (téléphone vraiment absent : pas de relance en
/// boucle), et au plus une fois par 30 min. Ça coupe aussi un casque Bluetooth 2 à 3 s.
/// </summary>
static class Unstick
{
    public const int TimeoutsBeforeReset = 2;
    public static readonly TimeSpan MinimumGap = TimeSpan.FromMinutes(30);
    const string StateFile = "compagnon.reveil.txt";

    static int timeouts;

    /// <summary>Le dernier réveil et si une connexion a réussi depuis, gardés d'un lancement à l'autre.</summary>
    public sealed class Memory
    {
        public DateTime? LastReset;
        public bool ConnectedSince = true;
    }

    public static bool ShouldReset(int consecutiveTimeouts, Memory memory, DateTime now)
    {
        if (consecutiveTimeouts < TimeoutsBeforeReset) return false;
        if (memory.LastReset == null) return true;
        return memory.ConnectedSince && now - memory.LastReset.Value >= MinimumGap;
    }

    public static string Write(Memory memory)
    {
        string when = memory.LastReset == null ? "-" : memory.LastReset.Value.ToString("o");
        return when + "\t" + (memory.ConnectedSince ? "1" : "0") + "\n";
    }

    public static Memory Read(string text)
    {
        Memory memory = new Memory();
        string[] parts = text.Trim().Split('\t');
        DateTime when;
        if (parts.Length == 2 && DateTime.TryParse(parts[0], null, System.Globalization.DateTimeStyles.RoundtripKind, out when))
        {
            memory.LastReset = when;
            memory.ConnectedSince = parts[1] == "1";
        }
        return memory;
    }

    /// <summary>Une connexion a réussi : le prochain blocage pourra relancer le Bluetooth.</summary>
    public static void Succeeded()
    {
        timeouts = 0;
        Memory memory = Load();
        if (memory.ConnectedSince) return;
        memory.ConnectedSince = true;
        Save(memory);
    }

    /// <summary>Un essai raté : au deuxième TimedOut de suite, rappelle de couper et rallumer le Bluetooth si besoin.</summary>
    public static void Failed(SocketException e)
    {
        if (e.SocketErrorCode != SocketError.TimedOut)
        {
            timeouts = 0;
            return;
        }
        timeouts++;
        Memory memory = Load();
        DateTime now = DateTime.UtcNow;
        if (!ShouldReset(timeouts, memory, now)) return;
        timeouts = 0;
        Save(new Memory { LastReset = now, ConnectedSince = false });
        Console.WriteLine("Le Bluetooth du PC semble bloqué : coupe-le et rallume-le dans les paramètres rapides de Windows.");
    }

    /// <summary>« envoyer.exe reveil » : rappelle comment relancer le Bluetooth à la main (sans script caché).</summary>
    public static int Cycle()
    {
        Console.WriteLine("Le Bluetooth du PC semble bloqué : coupe-le et rallume-le dans les paramètres rapides de Windows.");
        return 0;
    }

    static string FilePath()
    {
        return Path.Combine(AppDomain.CurrentDomain.BaseDirectory, StateFile);
    }

    static Memory Load()
    {
        return File.Exists(FilePath()) ? Read(File.ReadAllText(FilePath())) : new Memory();
    }

    static void Save(Memory memory)
    {
        File.WriteAllText(FilePath(), Write(memory));
    }
}

/// <summary>
/// Le mode démo : les quatre visages d'une session, puis plusieurs sessions (témoins sous les yeux, celle qui
/// attend devant, leur nombre quand plusieurs attendent), en boucle.
/// </summary>
static class Demo
{
    public const int SecondsPerStep = 8;

    /// <summary>Chaque étape : les états des sessions « bercail », « site » et « api », dans l'ordre d'envoi.</summary>
    static readonly string[][] Steps =
    {
        new[] { "work" }, new[] { "wait" }, new[] { "done" }, new[] { "fail" },
        new[] { "work", "work" }, new[] { "work", "wait" }, new[] { "wait", "wait", "work" },
        new[] { "done", "fail", "work" }
    };

    static readonly string[] Names = { "bercail", "site", "api" };

    public static int Count
    {
        get { return Steps.Length; }
    }

    public static List<Entry> At(int step)
    {
        List<Entry> sessions = new List<Entry>();
        string[] states = Steps[step % Steps.Length];
        for (int i = 0; i < states.Length; i++)
            sessions.Add(new Entry(Contract.IdOf("demo-" + Names[i]), Names[i], states[i]));
        return sessions;
    }
}

/// <summary>
/// Session Windows verrouillée : le téléphone passe au noir (aucune session) ; déverrouillée, il retrouve la liste.
/// </summary>
static class Presence
{
    public static IList<Entry> Shown(IList<Entry> sessions, bool locked)
    {
        return locked ? new List<Entry>() : sessions;
    }
}

/// <summary>
/// Une connexion gardée ouverte qui suit le verrou de la session Windows. Les envois du clavier et ceux du verrou
/// passent par le même verrou de code, car ils viennent de deux fils différents.
/// </summary>
sealed class Session : IDisposable
{
    readonly Socket socket;
    readonly object gate = new object();
    IList<Entry> last = new List<Entry>();
    bool locked;

    public Session(Socket socket)
    {
        this.socket = socket;
        SystemEvents.SessionSwitch += OnSwitch;
    }

    public void Send(IList<Entry> sessions)
    {
        lock (gate)
        {
            last = sessions;
            if (locked)
            {
                Console.WriteLine(Program.Describe(sessions) + " gardé : la session est verrouillée, le téléphone reste noir.");
                return;
            }
            Stopwatch clock = Stopwatch.StartNew();
            Program.Send(socket, sessions);
            Console.WriteLine(Program.Describe(sessions) + " envoyé en " + clock.ElapsedMilliseconds + " ms.");
        }
    }

    void OnSwitch(object sender, SessionSwitchEventArgs e)
    {
        if (e.Reason != SessionSwitchReason.SessionLock && e.Reason != SessionSwitchReason.SessionUnlock) return;
        lock (gate)
        {
            locked = e.Reason == SessionSwitchReason.SessionLock;
            try
            {
                Program.Send(socket, Presence.Shown(last, locked));
                Console.WriteLine(locked ? "Session verrouillée : téléphone au noir." : "Session déverrouillée : " + Program.Describe(last) + " renvoyé.");
            }
            catch (SocketException ex)
            {
                Console.WriteLine("Le téléphone ne répond plus (" + ex.SocketErrorCode + ").");
            }
        }
    }

    public void Dispose()
    {
        SystemEvents.SessionSwitch -= OnSwitch;
        socket.Close();
    }
}

/// <summary>
/// Relais local en arrière-plan : reçoit les messages des hooks via un tube nommé Windows et garde la connexion
/// Bluetooth ouverte vers le téléphone, en gérant le verrou de session (Win + L).
/// </summary>
static class Relay
{
    public const string StopCommand = "__quit__";
    public const string ClearCommand = "__vider__";
    public const string StatusCommand = "__statut__";
    public const int RefreshSeconds = 20;
    const int PipeWorkers = 4;
    static readonly TimeSpan ConnectedIdleWait = TimeSpan.FromSeconds(15);
    static readonly TimeSpan RetryIdleWait = TimeSpan.FromSeconds(45);

    static readonly object Gate = new object();
    static readonly AutoResetEvent Signal = new AutoResetEvent(false);
    static List<Entry> sessions = new List<Entry>();
    static string pendingLine;
    static string desiredLine;
    static string deliveredLine;
    static bool btConnected;
    static DateTime? lastSentUtc;
    static string lastBtError;
    static bool locked;
    static bool stopping;

    public static string PipeName()
    {
        return "bercail-compagnon-" + Environment.UserName;
    }

    public static bool ShouldSend(string line, string lastSentLine, DateTime lastSentUtc, DateTime nowUtc)
    {
        if (string.IsNullOrEmpty(line)) return false;
        if (line != lastSentLine) return true;
        return (nowUtc - lastSentUtc).TotalSeconds >= RefreshSeconds;
    }

    public static int Run(bool stopFlag)
    {
        if (stopFlag)
        {
            StopRunning();
            return 0;
        }

        bool created;
        using (Mutex mutex = new Mutex(true, "Local\\BercailCompagnonRelais", out created))
        {
            if (!created) return 0;

            SystemEvents.SessionSwitch += OnSessionSwitch;
            Thread worker = new Thread(BluetoothLoop);
            worker.IsBackground = true;
            worker.Start();

            Thread[] pipeThreads = new Thread[PipeWorkers];
            try
            {
                lock (Gate)
                {
                    List<Entry> stored = Program.Stored();
                    sessions = Sessions.Prune(stored, DateTime.UtcNow);
                    if (sessions.Count != stored.Count)
                    {
                        try { Program.Store(sessions); } catch { }
                    }
                    desiredLine = Contract.Line(Presence.Shown(sessions, false));
                }
                for (int i = 0; i < PipeWorkers; i++)
                {
                    pipeThreads[i] = new Thread(ServePipeWorker);
                    pipeThreads[i].IsBackground = true;
                    pipeThreads[i].Start();
                }
                for (int i = 0; i < PipeWorkers; i++) pipeThreads[i].Join();
            }
            finally
            {
                lock (Gate)
                {
                    stopping = true;
                }
                Signal.Set();
                for (int i = 0; i < PipeWorkers; i++) TrySendToPipe(StopCommand, 50);
                SystemEvents.SessionSwitch -= OnSessionSwitch;
                for (int i = 0; i < PipeWorkers; i++)
                {
                    if (pipeThreads[i] != null) pipeThreads[i].Join(400);
                }
                worker.Join(1500);
            }
            return 0;
        }
    }

    public static void EnsureRunningAndSend(string line)
    {
        if (TrySendToPipe(line, 400)) return;
        StartDetached();
        for (int i = 0; i < 15; i++)
        {
            Thread.Sleep(100);
            if (TrySendToPipe(line, 400)) return;
        }
    }

    public static bool StopRunning()
    {
        bool sent = false;
        for (int i = 0; i < PipeWorkers; i++)
        {
            if (TrySendToPipe(StopCommand, 200)) sent = true;
            else break;
        }
        return sent;
    }

    public static string QueryStatus()
    {
        return TryQueryPipe(StatusCommand, 300);
    }

    /// <summary>
    /// Passe par le relais s'il tourne, sans jamais le lancer. Le relais tient la connexion au téléphone : une
    /// seconde connexion échouerait (AddressAlreadyInUse) et sa liste écraserait la nôtre.
    /// </summary>
    public static bool TrySend(string line)
    {
        return TrySendToPipe(line, 200);
    }

    static void StartDetached()
    {
        string exe = System.Reflection.Assembly.GetExecutingAssembly().Location;
        ProcessStartInfo start = new ProcessStartInfo(exe, "relais");
        start.UseShellExecute = true;
        start.WindowStyle = ProcessWindowStyle.Hidden;
        start.WorkingDirectory = Path.GetDirectoryName(exe);
        Process.Start(start);
    }

    static bool TrySendToPipe(string line, int timeoutMs)
    {
        try
        {
            using (NamedPipeClientStream client = new NamedPipeClientStream(".", PipeName(), PipeDirection.InOut))
            {
                client.Connect(timeoutMs);
                byte[] data = new UTF8Encoding(false).GetBytes(line + "\n");
                client.Write(data, 0, data.Length);
                client.Flush();
                return true;
            }
        }
        catch
        {
            return false;
        }
    }

    static string TryQueryPipe(string line, int timeoutMs)
    {
        try
        {
            using (NamedPipeClientStream client = new NamedPipeClientStream(".", PipeName(), PipeDirection.InOut))
            {
                client.Connect(timeoutMs);
                byte[] data = new UTF8Encoding(false).GetBytes(line + "\n");
                client.Write(data, 0, data.Length);
                client.Flush();
                return ReadPipeLine(client);
            }
        }
        catch
        {
            return null;
        }
    }

    static string ReadPipeLine(Stream stream)
    {
        const int maxBytes = 4096;
        using (MemoryStream buffer = new MemoryStream())
        {
            while (buffer.Length < maxBytes)
            {
                int b = stream.ReadByte();
                if (b < 0 || b == '\n') break;
                if (b == '\r') continue;
                buffer.WriteByte((byte)b);
            }
            return new UTF8Encoding(false).GetString(buffer.ToArray());
        }
    }

    static void HandlePipeLine(Stream server, string line)
    {
        if (string.IsNullOrWhiteSpace(line)) return;
        if (line == StopCommand)
        {
            lock (Gate)
            {
                stopping = true;
            }
            Signal.Set();
            for (int i = 0; i < PipeWorkers - 1; i++) TrySendToPipe(StopCommand, 50);
            return;
        }
        if (line == StatusCommand)
        {
            string reply;
            lock (Gate)
            {
                string sentAt = lastSentUtc.HasValue ? lastSentUtc.Value.ToString("o") : "-";
                string err = string.IsNullOrEmpty(lastBtError) ? "-" : lastBtError.Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' ');
                reply = "connected=" + (btConnected ? "1" : "0") +
                    "\tlastSent=" + sentAt +
                    "\terror=" + err +
                    "\tsessions=" + sessions.Count +
                    "\tlocked=" + (locked ? "1" : "0");
            }
            byte[] data = new UTF8Encoding(false).GetBytes(reply + "\n");
            server.Write(data, 0, data.Length);
            server.Flush();
            return;
        }
        if (line == ClearCommand)
        {
            lock (Gate)
            {
                sessions = new List<Entry>();
                try { Program.Store(sessions); } catch { }
                desiredLine = Contract.Line(sessions);
                if (!locked) pendingLine = desiredLine;
            }
            Signal.Set();
            return;
        }
        string[] parts = line.Split('\t');
        if (parts.Length < 3 || parts[0].Length != 8 || !Contract.IsState(parts[2])) return;
        bool subagentActivity = false;
        bool subagentEnd = false;
        string subagentId = null;
        string work = null;
        for (int i = 3; i < parts.Length; i++)
        {
            string token = parts[i];
            if (token == "sub")
            {
                subagentActivity = true;
                subagentId = "sub";
            }
            else if (token.StartsWith("sub=", StringComparison.Ordinal))
            {
                subagentActivity = true;
                subagentId = token.Substring(4);
            }
            else if (token.StartsWith("subend=", StringComparison.Ordinal))
            {
                subagentEnd = true;
                subagentId = token.Substring(7);
            }
            else if (token.StartsWith("work=", StringComparison.Ordinal))
            {
                string candidate = token.Substring(5);
                if (Contract.IsWork(candidate)) work = candidate;
            }
        }
        DateTime now = DateTime.UtcNow;
        lock (Gate)
        {
            sessions = Sessions.Update(
                Sessions.Prune(sessions, now),
                parts[0],
                parts[1],
                parts[2],
                now,
                subagentActivity,
                work,
                subagentId,
                subagentEnd);
            try { Program.Store(sessions); } catch { }
            desiredLine = Contract.Line(Presence.Shown(sessions, false));
            if (!locked) pendingLine = desiredLine;
        }
        Signal.Set();
    }

    static void ServePipeWorker()
    {
        string pipeName = PipeName();
        while (true)
        {
            lock (Gate)
            {
                if (stopping) return;
            }
            try
            {
                using (NamedPipeServerStream server = new NamedPipeServerStream(pipeName, PipeDirection.InOut, PipeWorkers))
                {
                    while (true)
                    {
                        lock (Gate)
                        {
                            if (stopping) return;
                        }
                        server.WaitForConnection();
                        try
                        {
                            string line = ReadPipeLine(server);
                            HandlePipeLine(server, line);
                        }
                        catch
                        {
                            // Ignore une connexion cliente interrompue et continue d'écouter.
                        }
                        finally
                        {
                            try
                            {
                                if (server.IsConnected) server.Disconnect();
                            }
                            catch
                            {
                            }
                        }
                    }
                }
            }
            catch
            {
                // Recrée le tube si Windows l'a invalidé.
                Thread.Sleep(50);
            }
        }
    }

    static void OnSessionSwitch(object sender, SessionSwitchEventArgs e)
    {
        if (e.Reason != SessionSwitchReason.SessionLock && e.Reason != SessionSwitchReason.SessionUnlock) return;
        lock (Gate)
        {
            locked = e.Reason == SessionSwitchReason.SessionLock;
            if (!locked)
            {
                List<Entry> pruned = Sessions.Prune(sessions, DateTime.UtcNow);
                if (pruned.Count != sessions.Count)
                {
                    sessions = pruned;
                    try { Program.Store(sessions); } catch { }
                }
            }
            desiredLine = Contract.Line(Presence.Shown(sessions, false));
            pendingLine = Contract.Line(Presence.Shown(sessions, locked));
        }
        Signal.Set();
    }

    static void BluetoothLoop()
    {
        Socket socket = null;
        string lastSentLine = null;
        DateTime lastSentTime = DateTime.MinValue;
        try
        {
            while (true)
            {
                string toSend = null;
                bool shouldStop;
                bool hasSessions;
                bool isLocked;
                bool needsResync;
                lock (Gate)
                {
                    shouldStop = stopping;
                    hasSessions = sessions.Count > 0;
                    isLocked = locked;
                    needsResync = !isLocked && hasSessions && !string.IsNullOrEmpty(desiredLine) && desiredLine != deliveredLine;
                    if (!shouldStop)
                    {
                        toSend = pendingLine;
                        pendingLine = null;
                    }
                }
                if (shouldStop) return;
                if (toSend == null)
                {
                    if (!hasSessions && socket == null)
                    {
                        Signal.WaitOne();
                        continue;
                    }
                    TimeSpan wait = socket != null ? ConnectedIdleWait : (needsResync ? RetryIdleWait : TimeSpan.FromMinutes(5));
                    if (!Signal.WaitOne(wait))
                    {
                        if (socket != null && IsSocketClosed(socket))
                        {
                            CloseQuietly(ref socket);
                            lock (Gate)
                            {
                                btConnected = false;
                                deliveredLine = null;
                            }
                        }
                        lock (Gate)
                        {
                            DateTime now = DateTime.UtcNow;
                            List<Entry> pruned = Sessions.Prune(sessions, now);
                            bool changed = pruned.Count != sessions.Count || Contract.Line(pruned) != Contract.Line(sessions);
                            if (changed)
                            {
                                sessions = pruned;
                                try { Program.Store(sessions); } catch { }
                                desiredLine = Contract.Line(Presence.Shown(sessions, false));
                                if (!locked) pendingLine = desiredLine;
                            }
                            else if (socket == null && !locked && sessions.Count > 0 && desiredLine != deliveredLine)
                            {
                                toSend = desiredLine;
                            }
                        }
                        if (toSend != null)
                        {
                            if (TrySingleSend(ref socket, toSend))
                            {
                                lastSentLine = toSend;
                                lastSentTime = DateTime.UtcNow;
                            }
                        }
                    }
                    continue;
                }
                if (socket != null && !ShouldSend(toSend, lastSentLine, lastSentTime, DateTime.UtcNow)) continue;

                if (SendWithRetry(ref socket, toSend))
                {
                    lastSentLine = toSend;
                    lastSentTime = DateTime.UtcNow;
                }
            }
        }
        finally
        {
            CloseQuietly(ref socket);
            lock (Gate)
            {
                btConnected = false;
            }
        }
    }

    static bool IsSocketClosed(Socket socket)
    {
        try
        {
            return socket.Poll(0, SelectMode.SelectRead) && socket.Available == 0;
        }
        catch
        {
            return true;
        }
    }

    static bool TrySingleSend(ref Socket socket, string line)
    {
        byte[] payload = new UTF8Encoding(false).GetBytes(line + "\n");
        try
        {
            socket = Bluetooth.Connect(Program.Address());
            Unstick.Succeeded();
            if (TryWrite(socket, payload))
            {
                MarkDelivered(line);
                return true;
            }
            CloseQuietly(ref socket);
            MarkDisconnected("write failed");
        }
        catch (FileNotFoundException e)
        {
            CloseQuietly(ref socket);
            MarkDisconnected(e.Message);
        }
        catch (SocketException e)
        {
            CloseQuietly(ref socket);
            MarkDisconnected(e.SocketErrorCode.ToString());
            Unstick.Failed(e);
        }
        return false;
    }

    static bool SendWithRetry(ref Socket socket, string line)
    {
        byte[] payload = new UTF8Encoding(false).GetBytes(line + "\n");
        if (socket != null)
        {
            if (TryWrite(socket, payload))
            {
                MarkDelivered(line);
                return true;
            }
            CloseQuietly(ref socket);
            lock (Gate)
            {
                btConnected = false;
                deliveredLine = null;
            }
        }

        foreach (int delay in Retry.DelaysSeconds)
        {
            if (delay > 0)
            {
                if (Signal.WaitOne(delay * 1000))
                {
                    lock (Gate)
                    {
                        if (stopping || pendingLine != null) return false;
                    }
                }
            }
            try
            {
                socket = Bluetooth.Connect(Program.Address());
                Unstick.Succeeded();
                if (TryWrite(socket, payload))
                {
                    MarkDelivered(line);
                    return true;
                }
                CloseQuietly(ref socket);
                MarkDisconnected("write failed");
            }
            catch (FileNotFoundException e)
            {
                CloseQuietly(ref socket);
                MarkDisconnected(e.Message);
                return false;
            }
            catch (SocketException e)
            {
                CloseQuietly(ref socket);
                MarkDisconnected(e.SocketErrorCode.ToString());
                Unstick.Failed(e);
            }
        }
        return false;
    }

    static void MarkDelivered(string line)
    {
        lock (Gate)
        {
            btConnected = true;
            deliveredLine = line;
            lastSentUtc = DateTime.UtcNow;
            lastBtError = null;
        }
    }

    static void MarkDisconnected(string error)
    {
        lock (Gate)
        {
            btConnected = false;
            lastBtError = error;
        }
    }

    static bool TryWrite(Socket socket, byte[] payload)
    {
        try
        {
            if (socket.Poll(0, SelectMode.SelectRead) && socket.Available == 0) return false;
            socket.Send(payload);
            return true;
        }
        catch (SocketException)
        {
            return false;
        }
        catch (ObjectDisposedException)
        {
            return false;
        }
    }

    static void CloseQuietly(ref Socket socket)
    {
        if (socket == null) return;
        try
        {
            socket.Close();
        }
        catch
        {
        }
        socket = null;
    }
}

static class Program
{
    public const string AddressFile = "compagnon.local.txt";
    const string SessionsFile = "compagnon.sessions.txt";

    static int Main(string[] args)
    {
        try { Console.OutputEncoding = new UTF8Encoding(false); } catch { }
        try
        {
            if (args.Length == 1 && args[0] == "--test") return Tests.Run();
            if (args.Length == 0) return Interactive();
            if (args[0] == "hook") return RunHook();
            if (args[0] == "trace") return TraceLog.SetEnabled(args.Length < 2 || args[1] != "off");
            if (args[0] == "relais") return Relay.Run(args.Length > 1 && args[1] == "--stop");
            if (args[0] == "status" || args[0] == "statut") return Status();
            if (args[0] == "appareils") return Installer.RunDevices();
            if (args[0] == "installer") return Installer.RunInstall(args);
            if (args[0] == "desinstaller") return Installer.RunUninstall(args);
            if (args[0] == "essai") return Trial(args.Length > 1 ? int.Parse(args[1]) : 20);
            if (args[0] == "reveil") return Unstick.Cycle();
            if (args[0] == "demo") return RunDemo(args.Length > 1 ? int.Parse(args[1]) : 3);
            if (args[0] == "vider") return Clear();
            if (Contract.IsState(args[0])) return Once(args[0], args.Length > 1 ? args[1] : null, args.Length > 2 ? args[2] : null);
            return Help();
        }
        catch (Exception e)
        {
            Console.WriteLine("Erreur : " + e.Message);
            return 2;
        }
    }

    static int Help()
    {
        Console.WriteLine("envoyer.exe work|wait|done|fail|off [nom] [session]");
        Console.WriteLine("        change l'état d'une session (« off » la retire), puis envoie toute la liste et ferme");
        Console.WriteLine("envoyer.exe vider                           oublie toutes les sessions, le téléphone passe au noir");
        Console.WriteLine("envoyer.exe                                 garde la connexion ouverte : 1, 2, 3, w, a, f, e, o, q");
        Console.WriteLine("envoyer.exe essai [20]                      alterne work et wait, une fois toutes les 3 s");
        Console.WriteLine("envoyer.exe demo [3]                        une session, puis plusieurs, 8 s par étape, 3 tours");
        Console.WriteLine("envoyer.exe reveil                          rappelle comment relancer le Bluetooth à la main");
        Console.WriteLine("envoyer.exe installer [options]             installe le compagnon et branche les hooks détectés");
        Console.WriteLine("envoyer.exe desinstaller                    retire les hooks et l'exécutable installé");
        Console.WriteLine("envoyer.exe appareils                       liste les appareils Bluetooth appairés");
        Console.WriteLine("envoyer.exe relais [--stop]                 garde la connexion ouverte pour les hooks");
        Console.WriteLine("envoyer.exe status                          affiche l'état du relais, des sessions et du journal");
        Console.WriteLine("envoyer.exe hook                            lit un événement de hook sur stdin et l'envoie");
        Console.WriteLine("envoyer.exe trace [on|off]                  active ou coupe la trace locale (métadonnées seules)");
        Console.WriteLine("envoyer.exe --test                          joue les tests du contrat");
        Console.WriteLine("L'adresse Bluetooth du téléphone se met dans " + AddressFile + ", à côté du .exe.");
        return 1;
    }

    static int RunHook()
    {
        try
        {
            string input;
            using (StreamReader reader = new StreamReader(Console.OpenStandardInput(), new UTF8Encoding(false)))
            {
                input = reader.ReadToEnd();
            }
            Action<string> trace = TraceLog.Enabled() ? (Action<string>)TraceLog.Append : null;
            HookMessage message = Hook.Translate(input, UnknownLog.Append, trace);
            if (message != null) Relay.EnsureRunningAndSend(message.ToPipeLine());
        }
        catch
        {
            // Un hook ne doit jamais bloquer ou faire échouer l'agent.
        }
        Console.WriteLine("{}");
        return 0;
    }
    static string DefaultName()
    {
        return Contract.FolderName(Environment.CurrentDirectory);
    }

    /// <summary>« 2 sessions (wait, work) », pour la console.</summary>
    public static string Describe(IList<Entry> sessions)
    {
        if (sessions.Count == 0) return "« aucune session »";
        List<string> states = new List<string>();
        foreach (Entry entry in sessions) states.Add(entry.Name + " " + entry.State);
        return "« " + string.Join(", ", states.ToArray()) + " »";
    }

    static string StorePath()
    {
        return Path.Combine(AppDomain.CurrentDomain.BaseDirectory, SessionsFile);
    }

    public static List<Entry> Stored()
    {
        string file = StorePath();
        return File.Exists(file) ? Sessions.Read(File.ReadAllText(file)) : new List<Entry>();
    }

    public static void Store(IList<Entry> sessions)
    {
        File.WriteAllText(StorePath(), Sessions.Write(sessions), new UTF8Encoding(false));
    }

    /// <summary>
    /// Un envoi : la session change dans la liste gardée (son id vient de [session], ou à défaut de son nom), puis
    /// connexion (avec nouveaux essais), toute la liste en une ligne, fermeture.
    /// </summary>
    static int Once(string state, string name, string session)
    {
        string folder = name ?? DefaultName();
        string id = Contract.IdOf(session ?? folder);
        if (Relay.TrySend(new HookMessage(id, folder, state).ToPipeLine()))
        {
            Console.WriteLine("Confié au relais, qui tient la connexion au téléphone.");
            return 0;
        }
        List<Entry> sessions = Sessions.Update(Stored(), id, folder, state);
        Store(sessions);
        return SendOnce(sessions);
    }

    /// <summary>Oublie toutes les sessions : le téléphone passe au noir.</summary>
    static int Clear()
    {
        if (Relay.TrySend(Relay.ClearCommand))
        {
            Console.WriteLine("Confié au relais : le téléphone passe au noir.");
            return 0;
        }
        List<Entry> none = new List<Entry>();
        Store(none);
        return SendOnce(none);
    }

    static int Status()
    {
        string reply = Relay.QueryStatus();
        if (reply == null)
        {
            Console.WriteLine("Relais : arrêté");
        }
        else
        {
            Console.WriteLine("Relais : actif (" + reply.Replace('\t', ' ') + ")");
        }

        DateTime now = DateTime.UtcNow;
        List<Entry> stored = Sessions.Prune(Stored(), now);
        if (stored.Count == 0)
        {
            Console.WriteLine("Sessions : aucune");
        }
        else
        {
            Console.WriteLine("Sessions (" + stored.Count + ") :");
            foreach (Entry entry in stored)
            {
                int ageSeconds = (int)(now - entry.UpdatedUtc).TotalSeconds;
                string work = string.IsNullOrEmpty(entry.Work) ? "" : " work=" + entry.Work;
                string subs = entry.Subagents > 0 ? " subs=" + entry.Subagents : "";
                Console.WriteLine("  - " + entry.Id + " " + entry.Name + " " + entry.State + work + subs + " (" + ageSeconds + " s)");
            }
        }

        string unknownFile = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, UnknownLog.FileName);
        if (File.Exists(unknownFile))
        {
            string[] lines = File.ReadAllLines(unknownFile, Encoding.UTF8);
            int start = lines.Length > 5 ? lines.Length - 5 : 0;
            Console.WriteLine("Derniers événements inconnus :");
            for (int i = start; i < lines.Length; i++)
                Console.WriteLine("  " + lines[i]);
        }
        return 0;
    }

    static int SendOnce(IList<Entry> sessions)
    {
        ulong address = Address();
        foreach (int delay in Retry.DelaysSeconds)
        {
            if (delay > 0)
            {
                Console.WriteLine("Nouvel essai dans " + delay + " s…");
                Thread.Sleep(delay * 1000);
            }
            Stopwatch clock = Stopwatch.StartNew();
            try
            {
                using (Socket socket = Bluetooth.Connect(address))
                {
                    long connected = clock.ElapsedMilliseconds;
                    Unstick.Succeeded();
                    Send(socket, sessions);
                    Console.WriteLine("Envoyé " + Describe(sessions) + " : connexion " + connected + " ms, total " +
                        clock.ElapsedMilliseconds + " ms.");
                    return 0;
                }
            }
            catch (SocketException e)
            {
                Console.WriteLine("Le téléphone ne répond pas (" + e.SocketErrorCode + ", " + clock.ElapsedMilliseconds +
                    " ms). Est-il en charge, sur le côté, l'écran de veille lancé ?");
                Unstick.Failed(e);
            }
        }
        Console.WriteLine("Abandon jusqu'au prochain envoi.");
        return 3;
    }

    /// <summary>
    /// Connexion gardée ouverte : 1, 2 et 3 choisissent une session, chaque lettre change son état et envoie toute
    /// la liste, avec le temps de l'envoi.
    /// </summary>
    static int Interactive()
    {
        Dictionary<char, string> keys = new Dictionary<char, string>
        {
            { 'w', "work" }, { 'a', "wait" }, { 'f', "done" }, { 'e', "fail" }, { 'o', "off" }
        };
        string folder = DefaultName();
        string[] names = { folder, folder + "-2", folder + "-3" };
        int chosen = 0;
        List<Entry> sessions = new List<Entry>();
        using (Session session = new Session(ConnectTimed()))
        {
            Console.WriteLine("Connecté. 1, 2, 3 = choisir la session ; w = travaille, a = t'attend, f = a fini, " +
                "e = a échoué, o = fermée ; q = quitter.");
            Console.WriteLine("Verrouiller la session Windows met le téléphone au noir.");
            while (true)
            {
                char key = char.ToLowerInvariant(Console.ReadKey(true).KeyChar);
                if (key == 'q') return 0;
                if (key >= '1' && key <= '3')
                {
                    chosen = key - '1';
                    Console.WriteLine("Session « " + names[chosen] + " ».");
                    continue;
                }
                string state;
                if (!keys.TryGetValue(key, out state)) continue;
                sessions = Sessions.Update(sessions, Contract.IdOf(names[chosen]), names[chosen], state);
                session.Send(sessions);
            }
        }
    }

    /// <summary>L'essai de l'étape 4 : n envois alternés, connexion ouverte, pour écouter les coupures.</summary>
    static int Trial(int count)
    {
        using (Socket socket = ConnectTimed())
        {
            for (int i = 0; i < count; i++)
            {
                string state = i % 2 == 0 ? "work" : "wait";
                Stopwatch clock = Stopwatch.StartNew();
                Send(socket, new List<Entry> { new Entry(Contract.IdOf("essai"), DefaultName(), state) });
                Console.WriteLine((i + 1) + "/" + count + " « " + state + " » envoyé en " + clock.ElapsedMilliseconds + " ms.");
                Thread.Sleep(3000);
            }
        }
        return 0;
    }

    /// <summary>Le mode démo : chaque étape 8 s, connexion ouverte, puis aucune session pour finir au noir.</summary>
    static int RunDemo(int rounds)
    {
        using (Session session = new Session(ConnectTimed()))
        {
            int steps = rounds * Demo.Count;
            for (int step = 0; step < steps; step++)
            {
                session.Send(Demo.At(step));
                Thread.Sleep(Demo.SecondsPerStep * 1000);
            }
            session.Send(new List<Entry>());
        }
        return 0;
    }

    /// <summary>Première connexion, avec les mêmes nouveaux essais qu'un envoi seul.</summary>
    static Socket ConnectTimed()
    {
        ulong address = Address();
        SocketException last = null;
        foreach (int delay in Retry.DelaysSeconds)
        {
            if (delay > 0)
            {
                Console.WriteLine("Nouvel essai dans " + delay + " s…");
                Thread.Sleep(delay * 1000);
            }
            Stopwatch clock = Stopwatch.StartNew();
            try
            {
                Socket socket = Bluetooth.Connect(address);
                Unstick.Succeeded();
                Console.WriteLine("Première connexion : " + clock.ElapsedMilliseconds + " ms.");
                return socket;
            }
            catch (SocketException e)
            {
                last = e;
                Console.WriteLine("Le téléphone ne répond pas (" + e.SocketErrorCode + ", " + clock.ElapsedMilliseconds +
                    " ms). Est-il en charge, sur le côté, l'écran de veille lancé ?");
                Unstick.Failed(e);
            }
        }
        Console.WriteLine("Abandon.");
        throw last;
    }

    public static void Send(Socket socket, IList<Entry> sessions)
    {
        byte[] line = new UTF8Encoding(false).GetBytes(Contract.Line(sessions) + "\n");
        socket.Send(line);
    }

    public static ulong Address()
    {
        string file = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, AddressFile);
        if (!File.Exists(file))
            throw new FileNotFoundException("Il manque " + file + " : mets-y l'adresse Bluetooth du téléphone " +
                "(Réglages du Pixel > À propos du téléphone > Adresse Bluetooth).");
        return Bluetooth.ParseAddress(File.ReadAllText(file));
    }
}
