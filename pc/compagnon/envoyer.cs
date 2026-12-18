// Le programme du PC pour le compagnon de Bercail : il joint le Pixel appairé en Bluetooth (RFCOMM) et lui envoie
// l'état d'une session, une ligne JSON par message. Le téléphone ne répond jamais.
//
// Compilé par construire.cmd avec le csc.exe de .NET Framework 4 (C# 5 seulement : ni $"…", ni =>, ni out var).
// Usage : voir Aide() plus bas, ou « envoyer.exe » sans rien.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using Microsoft.Win32;

/// <summary>Le contrat de message, le même que celui du téléphone (CompanionMessage).</summary>
static class Contract
{
    public const int MaxNameLength = 12;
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

/// <summary>Le mode démo : les quatre visages du compagnon, l'un après l'autre, en boucle.</summary>
static class Demo
{
    public static readonly string[] States = { "work", "wait", "done", "fail" };
    public const int SecondsPerState = 8;

    public static string StateAt(int step)
    {
        return States[step % States.Length];
    }
}

/// <summary>
/// Session Windows verrouillée : le téléphone passe au noir (« off ») ; déverrouillée, il retrouve le dernier état.
/// </summary>
static class Presence
{
    public static string StateFor(string last, bool locked)
    {
        return locked ? "off" : last;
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
    string last = "off";
    bool locked;

    public Session(Socket socket)
    {
        this.socket = socket;
        SystemEvents.SessionSwitch += OnSwitch;
    }

    public void Send(string state)
    {
        lock (gate)
        {
            last = state;
            if (locked)
            {
                Console.WriteLine("« " + state + " » gardé : la session est verrouillée, le téléphone reste noir.");
                return;
            }
            Stopwatch clock = Stopwatch.StartNew();
            Program.Send(socket, state);
            Console.WriteLine("« " + state + " » envoyé en " + clock.ElapsedMilliseconds + " ms.");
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
                Program.Send(socket, Presence.StateFor(last, locked));
                Console.WriteLine(locked ? "Session verrouillée : téléphone au noir." : "Session déverrouillée : « " + last + " » renvoyé.");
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

static class Program
{
    const string AddressFile = "compagnon.local.txt";

    static int Main(string[] args)
    {
        Console.OutputEncoding = new UTF8Encoding(false);
        try
        {
            if (args.Length == 1 && args[0] == "--test") return Tests.Run();
            if (args.Length == 0) return Interactive();
            if (args[0] == "essai") return Trial(args.Length > 1 ? int.Parse(args[1]) : 20);
            if (args[0] == "demo") return RunDemo(args.Length > 1 ? int.Parse(args[1]) : 3);
            if (Contract.IsState(args[0])) return Once(args[0], args.Length > 1 ? args[1] : null);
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
        Console.WriteLine("envoyer.exe work|wait|done|fail|off [nom]  envoie un état puis ferme la connexion");
        Console.WriteLine("envoyer.exe                                 garde la connexion ouverte : w, a, f, e, o, q");
        Console.WriteLine("envoyer.exe essai [20]                      alterne work et wait, une fois toutes les 3 s");
        Console.WriteLine("envoyer.exe demo [3]                        fait défiler les 4 visages, 8 s chacun, 3 tours");
        Console.WriteLine("envoyer.exe --test                          joue les tests du contrat");
        Console.WriteLine("L'adresse Bluetooth du téléphone se met dans " + AddressFile + ", à côté du .exe.");
        return 1;
    }

    static string Id()
    {
        return Contract.IdOf("essai-manuel");
    }

    static string DefaultName()
    {
        return Contract.FolderName(Environment.CurrentDirectory);
    }

    /// <summary>Un envoi : connexion (avec nouveaux essais), une ligne, fermeture.</summary>
    static int Once(string state, string name)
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
                    Send(socket, state, name ?? DefaultName());
                    Console.WriteLine("Envoyé « " + state + " » : connexion " + connected + " ms, total " +
                        clock.ElapsedMilliseconds + " ms.");
                    return 0;
                }
            }
            catch (SocketException e)
            {
                Console.WriteLine("Le téléphone ne répond pas (" + e.SocketErrorCode + ", " + clock.ElapsedMilliseconds +
                    " ms). Est-il en charge, sur le côté, l'écran de veille lancé ?");
            }
        }
        Console.WriteLine("Abandon jusqu'au prochain envoi.");
        return 3;
    }

    /// <summary>Connexion gardée ouverte : chaque touche envoie un état, avec le temps de l'envoi.</summary>
    static int Interactive()
    {
        Dictionary<char, string> keys = new Dictionary<char, string>
        {
            { 'w', "work" }, { 'a', "wait" }, { 'f', "done" }, { 'e', "fail" }, { 'o', "off" }
        };
        using (Session session = new Session(ConnectTimed()))
        {
            Console.WriteLine("Connecté. w = travaille, a = t'attend, f = a fini, e = a échoué, o = éteint, q = quitter.");
            Console.WriteLine("Verrouiller la session Windows met le téléphone au noir.");
            while (true)
            {
                char key = char.ToLowerInvariant(Console.ReadKey(true).KeyChar);
                if (key == 'q') return 0;
                string state;
                if (keys.TryGetValue(key, out state)) session.Send(state);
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
                Send(socket, state, DefaultName());
                Console.WriteLine((i + 1) + "/" + count + " « " + state + " » envoyé en " + clock.ElapsedMilliseconds + " ms.");
                Thread.Sleep(3000);
            }
        }
        return 0;
    }

    /// <summary>Le mode démo : chaque visage 8 s, connexion ouverte, puis « off » pour finir au noir.</summary>
    static int RunDemo(int rounds)
    {
        using (Session session = new Session(ConnectTimed()))
        {
            int steps = rounds * Demo.States.Length;
            for (int step = 0; step < steps; step++)
            {
                session.Send(Demo.StateAt(step));
                Thread.Sleep(Demo.SecondsPerState * 1000);
            }
            session.Send("off");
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
                Console.WriteLine("Première connexion : " + clock.ElapsedMilliseconds + " ms.");
                return socket;
            }
            catch (SocketException e)
            {
                last = e;
                Console.WriteLine("Le téléphone ne répond pas (" + e.SocketErrorCode + ", " + clock.ElapsedMilliseconds +
                    " ms). Est-il en charge, sur le côté, l'écran de veille lancé ?");
            }
        }
        Console.WriteLine("Abandon.");
        throw last;
    }

    public static void Send(Socket socket, string state)
    {
        Send(socket, state, DefaultName());
    }

    static void Send(Socket socket, string state, string name)
    {
        byte[] line = new UTF8Encoding(false).GetBytes(Contract.Line(Id(), name, state) + "\n");
        socket.Send(line);
    }

    static ulong Address()
    {
        string file = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, AddressFile);
        if (!File.Exists(file))
            throw new FileNotFoundException("Il manque " + file + " : mets-y l'adresse Bluetooth du téléphone " +
                "(Réglages du Pixel > À propos du téléphone > Adresse Bluetooth).");
        return Bluetooth.ParseAddress(File.ReadAllText(file));
    }
}
