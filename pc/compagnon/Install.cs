// Détection des appareils Bluetooth déjà appairés et installation/désinstallation des hooks PC.
using System;
using System.Collections.Generic;
using System.IO;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;

sealed class PairedDevice
{
    public string Name { get; private set; }
    public ulong Address { get; private set; }
    public string FormattedAddress { get; private set; }

    public PairedDevice(string name, ulong address)
    {
        Name = name;
        Address = address;
        FormattedAddress = PairedBluetooth.FormatAddress(address);
    }
}

static class PairedBluetooth
{
    public static string FormatAddress(ulong address)
    {
        string hex = (address & 0xFFFFFFFFFFFFUL).ToString("X12");
        return hex.Substring(0, 2) + ":" + hex.Substring(2, 2) + ":" + hex.Substring(4, 2) + ":" +
               hex.Substring(6, 2) + ":" + hex.Substring(8, 2) + ":" + hex.Substring(10, 2);
    }

    public static List<PairedDevice> List()
    {
        List<PairedDevice> devices = new List<PairedDevice>();
        try
        {
            BLUETOOTH_DEVICE_SEARCH_PARAMS search = new BLUETOOTH_DEVICE_SEARCH_PARAMS();
            search.dwSize = (uint)Marshal.SizeOf(typeof(BLUETOOTH_DEVICE_SEARCH_PARAMS));
            search.fReturnAuthenticated = true;
            search.fReturnRemembered = true;
            search.fReturnUnknown = false;
            search.fReturnConnected = true;
            search.fIssueInquiry = false;

            BLUETOOTH_DEVICE_INFO info = new BLUETOOTH_DEVICE_INFO();
            info.dwSize = (uint)Marshal.SizeOf(typeof(BLUETOOTH_DEVICE_INFO));

            IntPtr handle = BluetoothFindFirstDevice(ref search, ref info);
            if (handle == IntPtr.Zero) return devices;
            try
            {
                do
                {
                    if (info.Address != 0)
                    {
                        string name = string.IsNullOrWhiteSpace(info.szName) ? "(sans nom)" : info.szName.Trim();
                        devices.Add(new PairedDevice(name, info.Address));
                    }
                    info.dwSize = (uint)Marshal.SizeOf(typeof(BLUETOOTH_DEVICE_INFO));
                }
                while (BluetoothFindNextDevice(handle, ref info));
            }
            finally
            {
                BluetoothFindDeviceClose(handle);
            }
        }
        catch
        {
            // Machine sans pile Bluetooth Windows ou bthprops.cpl indisponible.
        }
        return devices;
    }

    [StructLayout(LayoutKind.Sequential)]
    struct BLUETOOTH_DEVICE_SEARCH_PARAMS
    {
        public uint dwSize;
        [MarshalAs(UnmanagedType.Bool)] public bool fReturnAuthenticated;
        [MarshalAs(UnmanagedType.Bool)] public bool fReturnRemembered;
        [MarshalAs(UnmanagedType.Bool)] public bool fReturnUnknown;
        [MarshalAs(UnmanagedType.Bool)] public bool fReturnConnected;
        [MarshalAs(UnmanagedType.Bool)] public bool fIssueInquiry;
        public byte cTimeoutMultiplier;
        public IntPtr hRadio;
    }

    [StructLayout(LayoutKind.Sequential)]
    struct SYSTEMTIME
    {
        public ushort wYear;
        public ushort wMonth;
        public ushort wDayOfWeek;
        public ushort wDay;
        public ushort wHour;
        public ushort wMinute;
        public ushort wSecond;
        public ushort wMilliseconds;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct BLUETOOTH_DEVICE_INFO
    {
        public uint dwSize;
        public ulong Address;
        public uint ulClassofDevice;
        [MarshalAs(UnmanagedType.Bool)] public bool fConnected;
        [MarshalAs(UnmanagedType.Bool)] public bool fRemembered;
        [MarshalAs(UnmanagedType.Bool)] public bool fAuthenticated;
        public SYSTEMTIME stLastSeen;
        public SYSTEMTIME stLastUsed;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 248)]
        public string szName;
    }

    [DllImport("bthprops.cpl", SetLastError = true)]
    static extern IntPtr BluetoothFindFirstDevice(
        ref BLUETOOTH_DEVICE_SEARCH_PARAMS pbtsp,
        ref BLUETOOTH_DEVICE_INFO pbtdi);

    [DllImport("bthprops.cpl", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    static extern bool BluetoothFindNextDevice(
        IntPtr hFind,
        ref BLUETOOTH_DEVICE_INFO pbtdi);

    [DllImport("bthprops.cpl", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    static extern bool BluetoothFindDeviceClose(IntPtr hFind);
}

static class HookConfig
{
    public const string AntigravityHookKey = "bercail-compagnon";
    public const int HookTimeoutSeconds = 5;

    public static string HookCommand(string exePath)
    {
        return "\"" + exePath + "\" hook";
    }

    public static string NodeHookCommand(string scriptPath)
    {
        return "node \"" + scriptPath + "\"";
    }

    /// <summary>Antigravity lance ses hooks par cmd.exe sous Windows : chemin Windows entre guillemets.</summary>
    public static string MergeAntigravity(string existingJson, string exePath)
    {
        return MergeAntigravity(existingJson, exePath, null);
    }

    public static string MergeAntigravity(string existingJson, string exePath, string hookScriptPath)
    {
        JsonObject root = ParseOrEmpty(existingJson);
        string command = !string.IsNullOrEmpty(hookScriptPath) ? NodeHookCommand(hookScriptPath) : HookCommand(exePath);

        JsonObject entry = new JsonObject();
        entry.Set("PreInvocation", FlatHandlers(command));
        // Sans filtre : rafraîchit « travaille » et l'activité réelle (read/think/code) pendant les longs tours.
        entry.Set("PreToolUse", FlatHandlers(command));
        entry.Set("PostToolUse", GroupedHandlers(AntigravityAdapter.AskTool, command));
        entry.Set("Stop", FlatHandlers(command));

        root.Set(AntigravityHookKey, entry);
        return Json.Format(root) + "\n";
    }

    public static string RemoveAntigravity(string existingJson)
    {
        JsonObject root = ParseOrEmpty(existingJson);
        root.Remove(AntigravityHookKey);
        return Json.Format(root) + "\n";
    }

    public static string MergeClaude(string existingJson, string exePath)
    {
        return MergeClaude(existingJson, exePath, null);
    }

    public static string MergeClaude(string existingJson, string exePath, string hookScriptPath)
    {
        JsonObject root = ParseOrEmpty(existingJson);
        JsonObject hooks = root.GetObject("hooks");
        if (hooks == null)
        {
            hooks = new JsonObject();
            root.Set("hooks", hooks);
        }
        StripBercailFromClaudeHooks(hooks);

        AddClaudeEntry(hooks, "UserPromptSubmit", null, exePath, hookScriptPath);
        // Sans filtre : pilote l'activité réelle (read/think/code) tout en gardant AskUserQuestion en « wait ».
        AddClaudeEntry(hooks, "PreToolUse", null, exePath, hookScriptPath);
        // Sans filtre : après chaque outil, la session repasse à « travaille » (permission accordée comprise).
        AddClaudeEntry(hooks, "PostToolUse", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "PostToolUseFailure", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "PermissionRequest", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "Notification", string.Join("|", ClaudeAdapter.WaitingNotifications), exePath, hookScriptPath);
        AddClaudeEntry(hooks, "SubagentStart", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "SubagentStop", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "Stop", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "StopFailure", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "Interrupt", null, exePath, hookScriptPath);
        AddClaudeEntry(hooks, "SessionEnd", null, exePath, hookScriptPath);

        return Json.Format(root) + "\n";
    }

    public static string RemoveClaude(string existingJson)
    {
        JsonObject root = ParseOrEmpty(existingJson);
        JsonObject hooks = root.GetObject("hooks");
        if (hooks != null)
        {
            StripBercailFromClaudeHooks(hooks);
            if (hooks.Entries.Count == 0) root.Remove("hooks");
        }
        return Json.Format(root) + "\n";
    }

    static JsonObject ParseOrEmpty(string json)
    {
        if (string.IsNullOrWhiteSpace(json)) return new JsonObject();
        return Json.ParseObject(json);
    }

    static JsonObject CommandHandler(string command)
    {
        JsonObject handler = new JsonObject();
        handler.Set("type", "command");
        handler.Set("command", command);
        handler.Set("timeout", HookTimeoutSeconds);
        return handler;
    }

    static List<object> FlatHandlers(string command)
    {
        List<object> list = new List<object>();
        list.Add(CommandHandler(command));
        return list;
    }

    static List<object> GroupedHandlers(string matcher, string command)
    {
        JsonObject group = new JsonObject();
        if (!string.IsNullOrEmpty(matcher)) group.Set("matcher", matcher);
        group.Set("hooks", FlatHandlers(command));

        List<object> list = new List<object>();
        list.Add(group);
        return list;
    }

    /// <summary>
    /// Forme « exec » de Claude Code (command + args, sans shell) : utilise node hook.mjs quand Node est là,
    /// sinon envoyer.exe hook en repli.
    /// </summary>
    static JsonObject ClaudeHandler(string exePath, string hookScriptPath)
    {
        JsonObject handler = new JsonObject();
        handler.Set("type", "command");
        List<object> args = new List<object>();
        if (!string.IsNullOrEmpty(hookScriptPath))
        {
            handler.Set("command", "node");
            args.Add(hookScriptPath);
        }
        else
        {
            handler.Set("command", exePath);
            args.Add("hook");
        }
        handler.Set("args", args);
        handler.Set("timeout", HookTimeoutSeconds);
        return handler;
    }

    static void AddClaudeEntry(JsonObject hooks, string eventName, string matcher, string exePath, string hookScriptPath)
    {
        List<object> eventList = hooks.GetArray(eventName);
        if (eventList == null)
        {
            eventList = new List<object>();
            hooks.Set(eventName, eventList);
        }
        JsonObject group = new JsonObject();
        if (!string.IsNullOrEmpty(matcher)) group.Set("matcher", matcher);
        List<object> handlers = new List<object>();
        handlers.Add(ClaudeHandler(exePath, hookScriptPath));
        group.Set("hooks", handlers);
        eventList.Add(group);
    }

    static void StripBercailFromClaudeHooks(JsonObject hooks)
    {
        List<string> emptyEvents = new List<string>();
        foreach (KeyValuePair<string, object> pair in hooks.Entries)
        {
            List<object> groups = pair.Value as List<object>;
            if (groups == null) continue;
            for (int g = groups.Count - 1; g >= 0; g--)
            {
                JsonObject group = groups[g] as JsonObject;
                if (group == null) continue;
                List<object> handlers = group.GetArray("hooks");
                if (handlers == null) continue;
                for (int h = handlers.Count - 1; h >= 0; h--)
                {
                    if (IsBercailHandler(handlers[h] as JsonObject)) handlers.RemoveAt(h);
                }
                if (handlers.Count == 0) groups.RemoveAt(g);
            }
            if (groups.Count == 0) emptyEvents.Add(pair.Key);
        }
        foreach (string key in emptyEvents) hooks.Remove(key);
    }

    /// <summary>Reconnaît les hooks Bercail : node hook.mjs, forme exec (args ["hook"]) et ancienne forme texte.</summary>
    static bool IsBercailHandler(JsonObject handler)
    {
        if (handler == null) return false;
        string command = handler.GetString("command");
        List<object> args = handler.GetArray("args");
        if (!string.IsNullOrEmpty(command))
        {
            if (command.IndexOf("hook.mjs", StringComparison.OrdinalIgnoreCase) >= 0) return true;
            if (command.IndexOf("envoyer.exe", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                if (command.IndexOf("hook", StringComparison.OrdinalIgnoreCase) >= 0) return true;
                if (args != null && args.Contains("hook")) return true;
            }
        }
        if (args != null)
        {
            foreach (object arg in args)
            {
                string s = arg as string;
                if (!string.IsNullOrEmpty(s) && s.IndexOf("hook.mjs", StringComparison.OrdinalIgnoreCase) >= 0) return true;
            }
        }
        return false;
    }
}

static class Installer
{
    static string DefaultTargetDir()
    {
        string localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        return Path.Combine(localAppData, "Bercail");
    }

    static string AntigravityHooksPath()
    {
        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(Path.Combine(Path.Combine(home, ".gemini"), "config"), "hooks.json");
    }

    static string ClaudeSettingsPath()
    {
        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(Path.Combine(home, ".claude"), "settings.json");
    }

    public static int RunDevices()
    {
        List<PairedDevice> devices = PairedBluetooth.List();
        if (devices.Count == 0)
        {
            Console.WriteLine("Aucun appareil Bluetooth appairé trouvé.");
            return 0;
        }
        for (int i = 0; i < devices.Count; i++)
        {
            Console.WriteLine((i + 1) + ". " + devices[i].Name + "  (" + devices[i].FormattedAddress + ")");
        }
        return 0;
    }

    public static int RunInstall(string[] args)
    {
        string addressArg = null;
        string targetDir = DefaultTargetDir();
        bool wantAntigravity = false;
        bool wantClaude = false;
        bool skipTest = false;
        bool explicitAgents = false;

        for (int i = 1; i < args.Length; i++)
        {
            if (args[i] == "--adresse" && i + 1 < args.Length) addressArg = args[++i];
            else if (args[i] == "--dossier" && i + 1 < args.Length) targetDir = args[++i];
            else if (args[i] == "--antigravity") { wantAntigravity = true; explicitAgents = true; }
            else if (args[i] == "--claude") { wantClaude = true; explicitAgents = true; }
            else if (args[i] == "--sans-test") skipTest = true;
            else throw new ArgumentException("Option inconnue : " + args[i]);
        }

        Relay.StopRunning();

        Directory.CreateDirectory(targetDir);
        string currentExe = Path.GetFullPath(System.Reflection.Assembly.GetExecutingAssembly().Location);
        string targetExe = Path.GetFullPath(Path.Combine(targetDir, "envoyer.exe"));
        if (!string.Equals(currentExe, targetExe, StringComparison.OrdinalIgnoreCase))
        {
            RetryFileOp(() => File.Copy(currentExe, targetExe, true));
            Console.WriteLine("Copié : " + targetExe);
        }

        string sourceHookScript = Path.Combine(Path.GetDirectoryName(currentExe), "hook.mjs");
        string targetHookScript = Path.GetFullPath(Path.Combine(targetDir, "hook.mjs"));
        if (File.Exists(sourceHookScript) && !string.Equals(sourceHookScript, targetHookScript, StringComparison.OrdinalIgnoreCase))
        {
            RetryFileOp(() => File.Copy(sourceHookScript, targetHookScript, true));
            Console.WriteLine("Copié : " + targetHookScript);
        }
        string hookScriptForConfig = File.Exists(targetHookScript) && HasNode() ? targetHookScript : null;

        string addressFile = Path.Combine(targetDir, Program.AddressFile);
        ulong address = ResolveAddress(addressArg, addressFile);
        string formatted = PairedBluetooth.FormatAddress(address);
        File.WriteAllText(addressFile, formatted + "\r\n", new UTF8Encoding(false));
        Console.WriteLine("Adresse enregistrée : " + formatted + " (" + addressFile + ")");

        if (!explicitAgents)
        {
            string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            bool hasGemini = Directory.Exists(Path.Combine(home, ".gemini"));
            bool hasClaude = Directory.Exists(Path.Combine(home, ".claude"));
            wantAntigravity = AskYesNo("Brancher Antigravity (~/.gemini/config/hooks.json) ?", hasGemini);
            wantClaude = AskYesNo("Brancher Claude Code (~/.claude/settings.json) ?", hasClaude);
        }

        if (wantAntigravity)
        {
            string path = AntigravityHooksPath();
            UpdateJsonFile(path, existing => HookConfig.MergeAntigravity(existing, targetExe, hookScriptForConfig));
            Console.WriteLine("Hooks Antigravity mis à jour : " + path);
        }

        if (wantClaude)
        {
            string path = ClaudeSettingsPath();
            UpdateJsonFile(path, existing => HookConfig.MergeClaude(existing, targetExe, hookScriptForConfig));
            Console.WriteLine("Hooks Claude Code mis à jour : " + path);
        }

        if (hookScriptForConfig != null)
        {
            Console.WriteLine("Mode hooks : node hook.mjs (zéro exécution d'envoyer.exe par hook ; lance automatiquement le relais au premier hook s'il est absent).");
        }

        if (!skipTest) SendTestPing(address);

        Console.WriteLine("Installation terminée.");
        return 0;
    }

    static bool HasNode()
    {
        string pathEnv = Environment.GetEnvironmentVariable("PATH");
        if (string.IsNullOrEmpty(pathEnv)) return false;
        foreach (string dir in pathEnv.Split(';'))
        {
            if (string.IsNullOrWhiteSpace(dir)) continue;
            try
            {
                if (File.Exists(Path.Combine(dir.Trim().Trim('"'), "node.exe"))) return true;
            }
            catch
            {
            }
        }
        return false;
    }

    public static int RunUninstall(string[] args)
    {
        string targetDir = DefaultTargetDir();
        for (int i = 1; i < args.Length; i++)
        {
            if (args[i] == "--dossier" && i + 1 < args.Length) targetDir = args[++i];
            else throw new ArgumentException("Option inconnue : " + args[i]);
        }

        Relay.StopRunning();

        string antigravityPath = AntigravityHooksPath();
        if (File.Exists(antigravityPath))
        {
            UpdateJsonFile(antigravityPath, HookConfig.RemoveAntigravity);
            Console.WriteLine("Hooks Antigravity retirés : " + antigravityPath);
        }

        string claudePath = ClaudeSettingsPath();
        if (File.Exists(claudePath))
        {
            UpdateJsonFile(claudePath, HookConfig.RemoveClaude);
            Console.WriteLine("Hooks Claude Code retirés : " + claudePath);
        }

        string currentExe = Path.GetFullPath(System.Reflection.Assembly.GetExecutingAssembly().Location);
        string targetExe = Path.GetFullPath(Path.Combine(targetDir, "envoyer.exe"));
        if (File.Exists(targetExe))
        {
            if (string.Equals(currentExe, targetExe, StringComparison.OrdinalIgnoreCase))
            {
                Console.WriteLine("Pour finir, tu peux supprimer : " + targetExe);
            }
            else
            {
                RetryFileOp(() => File.Delete(targetExe));
                Console.WriteLine("Supprimé : " + targetExe);
            }
        }

        string targetHookScript = Path.GetFullPath(Path.Combine(targetDir, "hook.mjs"));
        if (File.Exists(targetHookScript))
        {
            RetryFileOp(() => File.Delete(targetHookScript));
            Console.WriteLine("Supprimé : " + targetHookScript);
        }

        string cooldownFile = Path.GetFullPath(Path.Combine(targetDir, "compagnon.relais.ts"));
        if (File.Exists(cooldownFile))
        {
            RetryFileOp(() => File.Delete(cooldownFile));
        }

        string lockFile = Path.GetFullPath(Path.Combine(targetDir, "compagnon.relais.lock"));
        if (File.Exists(lockFile))
        {
            RetryFileOp(() => File.Delete(lockFile));
        }

        string statusFile = Path.GetFullPath(Path.Combine(targetDir, "compagnon.statut.txt"));
        if (File.Exists(statusFile))
        {
            RetryFileOp(() => File.Delete(statusFile));
        }

        Console.WriteLine("Désinstallation terminée.");
        return 0;
    }

    static void RetryFileOp(Action action)
    {
        for (int i = 0; i < 25; i++)
        {
            try
            {
                action();
                return;
            }
            catch (IOException)
            {
                if (i == 24) throw;
                Thread.Sleep(150);
            }
            catch (UnauthorizedAccessException)
            {
                if (i == 24) throw;
                Thread.Sleep(150);
            }
        }
    }

    static ulong ResolveAddress(string addressArg, string addressFile)
    {
        if (!string.IsNullOrWhiteSpace(addressArg))
            return Bluetooth.ParseAddress(addressArg);

        if (File.Exists(addressFile))
        {
            string existing = File.ReadAllText(addressFile).Trim();
            try
            {
                ulong parsed = Bluetooth.ParseAddress(existing);
                if (AskYesNo("Garder l'adresse existante (" + PairedBluetooth.FormatAddress(parsed) + ") ?", true))
                    return parsed;
            }
            catch (FormatException)
            {
            }
        }

        List<PairedDevice> devices = PairedBluetooth.List();
        if (devices.Count > 0)
        {
            Console.WriteLine("Appareils Bluetooth appairés :");
            for (int i = 0; i < devices.Count; i++)
            {
                Console.WriteLine("  " + (i + 1) + ". " + devices[i].Name + " (" + devices[i].FormattedAddress + ")");
            }
            Console.Write("Choisis un numéro (1-" + devices.Count + ") ou tape une adresse AA:BB:CC:DD:EE:FF : ");
            string input = (Console.ReadLine() ?? "").Trim();
            int choice;
            if (int.TryParse(input, out choice) && choice >= 1 && choice <= devices.Count)
                return devices[choice - 1].Address;
            if (!string.IsNullOrEmpty(input))
                return Bluetooth.ParseAddress(input);
            throw new InvalidOperationException("Aucune adresse saisie.");
        }

        Console.Write("Adresse Bluetooth du téléphone (AA:BB:CC:DD:EE:FF) : ");
        string manual = (Console.ReadLine() ?? "").Trim();
        return Bluetooth.ParseAddress(manual);
    }

    static bool AskYesNo(string question, bool defaultYes)
    {
        Console.Write(question + (defaultYes ? " [O/n] " : " [o/N] "));
        string answer = (Console.ReadLine() ?? "").Trim().ToLowerInvariant();
        if (answer.Length == 0) return defaultYes;
        return answer == "o" || answer == "oui" || answer == "y" || answer == "yes";
    }

    static void UpdateJsonFile(string path, Func<string, string> transform)
    {
        string dir = Path.GetDirectoryName(path);
        if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
        string existing = File.Exists(path) ? File.ReadAllText(path, Encoding.UTF8) : null;
        string updated = transform(existing);
        if (existing == updated) return;
        if (existing != null)
        {
            string backup = path + ".bercail-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + ".bak";
            File.Copy(path, backup, true);
            Console.WriteLine("Sauvegarde : " + backup);
        }
        File.WriteAllText(path, updated, new UTF8Encoding(false));
    }

    static void SendTestPing(ulong address)
    {
        Console.WriteLine("Envoi d'un test vers le téléphone…");
        try
        {
            using (Socket socket = Bluetooth.Connect(address))
            {
                List<Entry> entries = new List<Entry>
                {
                    new Entry(Contract.IdOf("bercail-test"), "installation", "done")
                };
                string line = Contract.Line(entries) + "\n";
                socket.Send(new UTF8Encoding(false).GetBytes(line));
            }
            Console.WriteLine("Test reçu par le téléphone.");
        }
        catch (SocketException e)
        {
            Console.WriteLine("Le téléphone n'a pas répondu (" + e.SocketErrorCode + "). Ce n'est pas bloquant.");
        }
    }
}
