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
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using Microsoft.Win32;

/// <summary>Le contrat de message, le même que celui du téléphone (companionSessionsOf).</summary>
static class Contract
{
    public const int MaxNameLength = 12;
    public const int MaxSessions = 6;
    public static readonly string[] States = { "work", "wait", "done", "fail", "off" };

    public static bool IsState(string state)
    {
        return Array.IndexOf(States, state) >= 0;
    }

    public static string Line(string id, string name, string state)
    {
        string cut = name.Length > MaxNameLength ? name.Substring(0, MaxNameLength) : name;
        return "{\"id\":\"" + id + "\",\"name\":\"" + Escape(cut) + "\",\"state\":\"" + state + "\"}";
    }

    /// <summary>La ligne de toutes les sessions ouvertes, la plus récente d'abord : {"sessions":[…]}.</summary>
    public static string Line(IList<Entry> sessions)
    {
        List<string> items = new List<string>();
        for (int i = 0; i < sessions.Count && i < MaxSessions; i++)
            items.Add(Line(sessions[i].Id, sessions[i].Name, sessions[i].State));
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

/// <summary>Une session ouverte : son id (début du SHA-256), le nom de son dossier, son état et sa dernière activité.</summary>
sealed class Entry
{
    public readonly string Id;
    public readonly string Name;
    public readonly string State;
    public readonly DateTime UpdatedUtc;

    public Entry(string id, string name, string state)
        : this(id, name, state, DateTime.UtcNow)
    {
    }

    public Entry(string id, string name, string state, DateTime updatedUtc)
    {
        Id = id;
        Name = name;
        State = state;
        UpdatedUtc = updatedUtc.Kind == DateTimeKind.Utc ? updatedUtc : updatedUtc.ToUniversalTime();
    }
}

/// <summary>
/// La liste des sessions ouvertes, tenue par le PC : une session qui change passe en tête, « off » la retire, six
/// au plus. Elle se garde dans un fichier, une session par ligne (id, nom, état, horodatage Unix séparés par des tabulations).
/// </summary>
static class Sessions
{
    static readonly DateTime Epoch = new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc);
    public static readonly TimeSpan WorkTtl = TimeSpan.FromMinutes(30);
    public static readonly TimeSpan IdleTtl = TimeSpan.FromHours(2);

    public static List<Entry> Update(IList<Entry> sessions, string id, string name, string state)
    {
        return Update(sessions, id, name, state, DateTime.UtcNow, false);
    }

    public static List<Entry> Update(IList<Entry> sessions, string id, string name, string state, DateTime nowUtc, bool subagentActivity)
    {
        Entry existing = null;
        foreach (Entry entry in sessions)
        {
            if (entry.Id == id)
            {
                existing = entry;
                break;
            }
        }

        // Un signal de sous-agent rafraîchit « work » (ou l'ouvre s'il n'existe pas), sans jamais écraser wait/done/fail du parent.
        if (subagentActivity && existing != null && existing.State != "work")
            return new List<Entry>(sessions);

        string chosenName = name;
        if (existing != null && !IsFallbackName(existing.Name) && IsFallbackName(name))
            chosenName = existing.Name;

        List<Entry> next = new List<Entry>();
        if (state != "off") next.Add(new Entry(id, chosenName, state, nowUtc));
        foreach (Entry entry in sessions)
            if (entry.Id != id && next.Count < Contract.MaxSessions) next.Add(entry);
        return next;
    }

    public static List<Entry> Prune(IList<Entry> sessions, DateTime nowUtc)
    {
        List<Entry> kept = new List<Entry>();
        foreach (Entry entry in sessions)
        {
            TimeSpan limit = entry.State == "work" ? WorkTtl : IdleTtl;
            if ((nowUtc - entry.UpdatedUtc) < limit) kept.Add(entry);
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
                .Append(unixSeconds).Append('\n');
        }
        return text.ToString();
    }

    /// <summary>Une ligne abîmée est sautée ; l'ancien format à 3 colonnes reste lu.</summary>
    public static List<Entry> Read(string text)
    {
        List<Entry> sessions = new List<Entry>();
        DateTime now = DateTime.UtcNow;
        foreach (string line in text.Split('\n'))
        {
            string[] parts = line.TrimEnd('\r').Split('\t');
            if ((parts.Length != 3 && parts.Length != 4) || parts[0].Length != 8 || !Contract.IsState(parts[2]) || parts[2] == "off")
                continue;
            DateTime updated = now;
            if (parts.Length == 4)
            {
                long unixSeconds;
                if (!long.TryParse(parts[3], out unixSeconds) || unixSeconds < 0 || unixSeconds > 4102444800L)
                    continue;
                updated = Epoch.AddSeconds(unixSeconds);
            }
            sessions.Add(new Entry(parts[0], parts[1], parts[2], updated));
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

    /// <summary>Un essai raté : au deuxième TimedOut de suite, le Bluetooth du PC est relancé si c'est permis.</summary>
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
        Console.WriteLine("Le Bluetooth du PC semble bloqué : je le coupe et le rallume…");
        Cycle();
    }

    /// <summary>« envoyer.exe reveil » : coupe et rallume le Bluetooth du PC, à la demande.</summary>
    public static int Cycle()
    {
        int code = Radio.Cycle();
        Console.WriteLine(code == 0 ? "Bluetooth du PC relancé." :
            "Impossible de relancer le Bluetooth du PC (code " + code + ") : coupe-le et rallume-le à la main.");
        return code == 0 ? 0 : 4;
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
/// Couper et rallumer le Bluetooth du PC, sans droits d'administrateur : l'API Radio de Windows, appelée par
/// PowerShell (le csc.exe de .NET Framework 4 ne sait pas l'appeler seul). Le script passe par l'entrée de
/// PowerShell, une ligne par instruction, et rien n'est écrit sur le disque.
/// </summary>
static class Radio
{
    public static readonly string[] Script =
    {
        "$ErrorActionPreference = 'Stop'",
        "if ($ErrorActionPreference -ne 'Stop') { exit 7 }",
        "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
        "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
        "$null = [Windows.Devices.Radios.Radio,Windows.System.Devices,ContentType=WindowsRuntime]",
        "$status = [Windows.Devices.Radios.RadioAccessStatus]",
        "$t = $asTask.MakeGenericMethod($status).Invoke($null, @([Windows.Devices.Radios.Radio]::RequestAccessAsync())); $null = $t.Wait(-1)",
        "$t = $asTask.MakeGenericMethod([System.Collections.Generic.IReadOnlyList[Windows.Devices.Radios.Radio]]).Invoke($null, @([Windows.Devices.Radios.Radio]::GetRadiosAsync())); $null = $t.Wait(-1)",
        "$bt = @($t.Result | Where-Object { $_.Kind -eq 'Bluetooth' })",
        "if ($bt.Count -eq 0) { exit 2 }",
        "foreach ($r in $bt) { $t = $asTask.MakeGenericMethod($status).Invoke($null, @($r.SetStateAsync('Off'))); $null = $t.Wait(-1); if ($t.Result -ne 'Allowed') { exit 3 } }",
        "Start-Sleep -Seconds 2",
        "foreach ($r in $bt) { $t = $asTask.MakeGenericMethod($status).Invoke($null, @($r.SetStateAsync('On'))); $null = $t.Wait(-1) }",
        "Start-Sleep -Seconds 3",
        "exit 0"
    };

    /// <summary>
    /// Le script passe en -EncodedCommand (UTF-16 en base64), pas par l'entrée standard : le StandardInput de
    /// .NET Framework prend l'encodage de la console et, en UTF-8, écrit un BOM dès Process.Start, que PowerShell lit
    /// comme le début de la première instruction (exit 7). Ici, aucun encodage de console n'entre en jeu.
    /// </summary>
    public static string Arguments()
    {
        string script = string.Join("\n", Script);
        return "-NoProfile -NonInteractive -EncodedCommand " + Convert.ToBase64String(Encoding.Unicode.GetBytes(script));
    }

    /// <summary>0 si le Bluetooth a été coupé puis rallumé ; sinon le code de PowerShell.</summary>
    public static int Cycle()
    {
        ProcessStartInfo start = new ProcessStartInfo("powershell.exe", Arguments());
        start.UseShellExecute = false;
        start.CreateNoWindow = true;
        try
        {
            using (Process shell = Process.Start(start))
            {
                if (!shell.WaitForExit(30000)) return 5;
                return shell.ExitCode;
            }
        }
        catch (System.ComponentModel.Win32Exception)
        {
            return 6;
        }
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
    public const int RefreshSeconds = 60;

    static readonly object Gate = new object();
    static readonly AutoResetEvent Signal = new AutoResetEvent(false);
    static List<Entry> sessions = new List<Entry>();
    static string pendingLine;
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
                }
                ServePipe();
            }
            finally
            {
                lock (Gate)
                {
                    stopping = true;
                }
                Signal.Set();
                SystemEvents.SessionSwitch -= OnSessionSwitch;
                worker.Join(1500);
            }
            return 0;
        }
    }

    public static void EnsureRunningAndSend(string line)
    {
        if (TrySendToPipe(line, 400)) return;
        StartDetached();
        for (int i = 0; i < 8; i++)
        {
            Thread.Sleep(60);
            if (TrySendToPipe(line, 400)) return;
        }
    }

    public static bool StopRunning()
    {
        return TrySendToPipe(StopCommand, 200);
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
        STARTUPINFO si = new STARTUPINFO();
        si.cb = Marshal.SizeOf(typeof(STARTUPINFO));
        PROCESS_INFORMATION pi;
        const uint DetachedNoWindow = 0x08000008; // CREATE_NO_WINDOW | DETACHED_PROCESS
        StringBuilder cmdLine = new StringBuilder("\"" + exe + "\" relais");
        if (CreateProcess(exe, cmdLine, IntPtr.Zero, IntPtr.Zero, false, DetachedNoWindow,
            IntPtr.Zero, Path.GetDirectoryName(exe), ref si, out pi))
        {
            CloseHandle(pi.hProcess);
            CloseHandle(pi.hThread);
        }
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct STARTUPINFO
    {
        public int cb;
        public string lpReserved;
        public string lpDesktop;
        public string lpTitle;
        public int dwX;
        public int dwY;
        public int dwXSize;
        public int dwYSize;
        public int dwXCountChars;
        public int dwYCountChars;
        public int dwFillAttribute;
        public int dwFlags;
        public short wShowWindow;
        public short cbReserved2;
        public IntPtr lpReserved2;
        public IntPtr hStdInput;
        public IntPtr hStdOutput;
        public IntPtr hStdError;
    }

    [StructLayout(LayoutKind.Sequential)]
    struct PROCESS_INFORMATION
    {
        public IntPtr hProcess;
        public IntPtr hThread;
        public int dwProcessId;
        public int dwThreadId;
    }

    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    [return: MarshalAs(UnmanagedType.Bool)]
    static extern bool CreateProcess(
        string lpApplicationName,
        StringBuilder lpCommandLine,
        IntPtr lpProcessAttributes,
        IntPtr lpThreadAttributes,
        [MarshalAs(UnmanagedType.Bool)] bool bInheritHandles,
        uint dwCreationFlags,
        IntPtr lpEnvironment,
        string lpCurrentDirectory,
        ref STARTUPINFO lpStartupInfo,
        out PROCESS_INFORMATION lpProcessInformation);

    [DllImport("kernel32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    static extern bool CloseHandle(IntPtr hObject);

    static bool TrySendToPipe(string line, int timeoutMs)
    {
        try
        {
            using (NamedPipeClientStream client = new NamedPipeClientStream(".", PipeName(), PipeDirection.Out))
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

    static void ServePipe()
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
                using (NamedPipeServerStream server = new NamedPipeServerStream(pipeName, PipeDirection.In, 4))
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
                            if (string.IsNullOrWhiteSpace(line)) continue;
                            if (line == StopCommand)
                            {
                                lock (Gate)
                                {
                                    stopping = true;
                                }
                                Signal.Set();
                                return;
                            }
                            if (line == ClearCommand)
                            {
                                lock (Gate)
                                {
                                    sessions = new List<Entry>();
                                    try { Program.Store(sessions); } catch { }
                                    if (!locked) pendingLine = Contract.Line(sessions);
                                }
                                Signal.Set();
                                continue;
                            }
                            string[] parts = line.Split('\t');
                            bool valid = (parts.Length == 3 || (parts.Length == 4 && parts[3] == "sub"))
                                && parts[0].Length == 8 && Contract.IsState(parts[2]);
                            if (!valid) continue;
                            bool subagentActivity = parts.Length == 4 && parts[3] == "sub";
                            DateTime now = DateTime.UtcNow;
                            lock (Gate)
                            {
                                sessions = Sessions.Update(Sessions.Prune(sessions, now), parts[0], parts[1], parts[2], now, subagentActivity);
                                try { Program.Store(sessions); } catch { }
                                if (!locked) pendingLine = Contract.Line(Presence.Shown(sessions, false));
                            }
                            Signal.Set();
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
            pendingLine = Contract.Line(Presence.Shown(sessions, locked));
        }
        Signal.Set();
    }

    static void BluetoothLoop()
    {
        Socket socket = null;
        string lastSentLine = null;
        DateTime lastSentUtc = DateTime.MinValue;
        try
        {
            while (true)
            {
                string toSend = null;
                bool shouldStop;
                lock (Gate)
                {
                    shouldStop = stopping;
                    if (!shouldStop)
                    {
                        toSend = pendingLine;
                        pendingLine = null;
                    }
                }
                if (shouldStop) return;
                if (toSend == null)
                {
                    bool hasSessions;
                    lock (Gate)
                    {
                        hasSessions = sessions.Count > 0;
                    }
                    if (!hasSessions)
                    {
                        Signal.WaitOne();
                        continue;
                    }
                    if (!Signal.WaitOne(TimeSpan.FromMinutes(5)))
                    {
                        lock (Gate)
                        {
                            List<Entry> pruned = Sessions.Prune(sessions, DateTime.UtcNow);
                            if (pruned.Count != sessions.Count)
                            {
                                sessions = pruned;
                                try { Program.Store(sessions); } catch { }
                                if (!locked) pendingLine = Contract.Line(Presence.Shown(sessions, false));
                            }
                        }
                    }
                    continue;
                }
                if (!ShouldSend(toSend, lastSentLine, lastSentUtc, DateTime.UtcNow)) continue;

                if (SendWithRetry(ref socket, toSend))
                {
                    lastSentLine = toSend;
                    lastSentUtc = DateTime.UtcNow;
                }
            }
        }
        finally
        {
            CloseQuietly(ref socket);
        }
    }

    static bool SendWithRetry(ref Socket socket, string line)
    {
        byte[] payload = new UTF8Encoding(false).GetBytes(line + "\n");
        if (socket != null)
        {
            if (TryWrite(socket, payload)) return true;
            CloseQuietly(ref socket);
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
                if (TryWrite(socket, payload)) return true;
                CloseQuietly(ref socket);
            }
            catch (FileNotFoundException)
            {
                CloseQuietly(ref socket);
                return false;
            }
            catch (SocketException e)
            {
                CloseQuietly(ref socket);
                Unstick.Failed(e);
            }
        }
        return false;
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
        Console.WriteLine("envoyer.exe reveil                          coupe et rallume le Bluetooth du PC");
        Console.WriteLine("envoyer.exe installer [options]             installe le compagnon et branche les hooks détectés");
        Console.WriteLine("envoyer.exe desinstaller                    retire les hooks et l'exécutable installé");
        Console.WriteLine("envoyer.exe appareils                       liste les appareils Bluetooth appairés");
        Console.WriteLine("envoyer.exe relais [--stop]                 garde la connexion ouverte pour les hooks");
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
