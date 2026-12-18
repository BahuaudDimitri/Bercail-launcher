// Les tests du contrat, côté PC : « envoyer.exe --test ». Mêmes exemples que CompanionMessageTest, côté téléphone.
using System;
using System.Collections.Generic;
using System.Linq;

static class Tests
{
    static int failures;

    public static int Run()
    {
        Check("un message « wait » donne la ligne du contrat",
            Contract.Line("3f9a0c1e", "bercail", "wait"),
            "{\"id\":\"3f9a0c1e\",\"name\":\"bercail\",\"state\":\"wait\"}");
        Check("un nom trop long est coupé à 12 caractères",
            Contract.Line("00000000", "un-nom-de-dossier-interminable", "work"),
            "{\"id\":\"00000000\",\"name\":\"un-nom-de-do\",\"state\":\"work\"}");
        Check("les guillemets et barres obliques du nom sont échappés",
            Contract.Line("00000000", "l\"été\\", "work"),
            "{\"id\":\"00000000\",\"name\":\"l\\\"été\\\\\",\"state\":\"work\"}");
        Check("un caractère de contrôle du nom est échappé",
            Contract.Line("00000000", "a\tb", "work"),
            "{\"id\":\"00000000\",\"name\":\"a\\u0009b\",\"state\":\"work\"}");
        Check("l'id est le début du SHA-256 de la session, en 8 caractères hexadécimaux",
            Contract.IdOf("abc"), "ba7816bf");
        Check("le nom du dossier est son dernier morceau",
            Contract.FolderName(@"C:\Users\moi\Documents\Bercail-launcher\"), "Bercail-launcher");
        Check("les cinq états du contrat sont reconnus, et eux seuls",
            string.Join(",", new List<string>(Contract.States).ToArray()), "work,wait,done,fail,off");
        Check("« sleep » n'est pas un état", Contract.IsState("sleep").ToString(), "False");
        Check("une adresse Bluetooth se lit en nombre",
            Bluetooth.ParseAddress("AA:BB:CC:DD:EE:01").ToString("X12"), "AABBCCDDEE01");
        Check("une adresse Bluetooth avec des tirets se lit aussi",
            Bluetooth.ParseAddress("aa-bb-cc-dd-ee-01").ToString("X12"), "AABBCCDDEE01");
        CheckThrows("une adresse illisible est refusée", () => Bluetooth.ParseAddress("pas une adresse"));
        Check("l'adresse de Windows : famille, adresse à l'envers, UUID, canal 0",
            BitConverter.ToString(Bluetooth.SocketAddressBytes(0xAABBCCDDEE01UL, Bluetooth.Service)),
            "20-00-01-EE-DD-CC-BB-AA-00-00-86-C3-33-E4-4E-D1-B0-45-A8-1A-21-52-1A-BA-92-AA-00-00-00-00");
        Check("le délai de nouvel essai s'allonge puis s'arrête",
            string.Join(",", Array.ConvertAll(Retry.DelaysSeconds, d => d.ToString())), "0,5,10,30,60");

        List<Entry> one = Sessions.Update(new List<Entry>(), "0000000a", "api", "work");
        List<Entry> two = Sessions.Update(one, "0000000b", "site", "wait");
        Check("la liste des sessions part en une ligne, la plus récente d'abord",
            Contract.Line(two),
            "{\"sessions\":[{\"id\":\"0000000b\",\"name\":\"site\",\"state\":\"wait\"}," +
            "{\"id\":\"0000000a\",\"name\":\"api\",\"state\":\"work\"}]}");
        Check("aucune session : une liste vide", Contract.Line(new List<Entry>()), "{\"sessions\":[]}");
        Check("une session qui change passe en tête",
            Names(Sessions.Update(two, "0000000a", "api", "done")), "api done,site wait");
        Check("« off » retire la session de la liste", Names(Sessions.Update(two, "0000000b", "site", "off")), "api work");
        List<Entry> many = new List<Entry>();
        for (int i = 1; i <= 8; i++) many = Sessions.Update(many, "0000000" + i, "s" + i, "work");
        Check("six sessions au plus, les plus anciennes partent", Names(many),
            "s8 work,s7 work,s6 work,s5 work,s4 work,s3 work");
        Check("la liste se garde dans un fichier et se relit à l'identique",
            Names(Sessions.Read(Sessions.Write(two))), "site wait,api work");
        Check("une ligne abîmée du fichier est sautée",
            Names(Sessions.Read("0000000a\tapi\twork\npas une ligne\n0000000b\tsite\tsleep\n")), "api work");
        Check("la démo montre une session, puis plusieurs, puis recommence",
            string.Join(" | ", new[] { 0, 3, 4, 6, 8 }.Select(i => Names(Demo.At(i))).ToArray()),
            "bercail work | bercail fail | bercail work,site work | bercail wait,site wait,api work | bercail work");
        Check("session verrouillée : le téléphone passe au noir", Presence.Shown(two, true).Count.ToString(), "0");
        Check("session déverrouillée : la liste revient", Names(Presence.Shown(two, false)), "site wait,api work");

        DateTime noon = new DateTime(2026, 12, 18, 12, 0, 0, DateTimeKind.Utc);
        Unstick.Memory never = new Unstick.Memory();
        Unstick.Memory justNow = new Unstick.Memory { LastReset = noon.AddMinutes(-5), ConnectedSince = true };
        Unstick.Memory longAgo = new Unstick.Memory { LastReset = noon.AddMinutes(-31), ConnectedSince = true };
        Unstick.Memory stillAway = new Unstick.Memory { LastReset = noon.AddHours(-3), ConnectedSince = false };
        Check("un seul TimedOut ne relance pas le Bluetooth", Unstick.ShouldReset(1, never, noon).ToString(), "False");
        Check("deux TimedOut de suite relancent le Bluetooth", Unstick.ShouldReset(2, never, noon).ToString(), "True");
        Check("pas deux relances en moins de 30 min", Unstick.ShouldReset(2, justNow, noon).ToString(), "False");
        Check("une relance de plus après 30 min et une connexion réussie",
            Unstick.ShouldReset(2, longAgo, noon).ToString(), "True");
        Check("téléphone toujours injoignable depuis la dernière relance : pas de nouvelle relance",
            Unstick.ShouldReset(5, stillAway, noon).ToString(), "False");
        Unstick.Memory back = Unstick.Read(Unstick.Write(stillAway));
        Check("le dernier réveil se garde dans un fichier et se relit à l'identique",
            back.LastReset.Value.ToUniversalTime().ToString("o") + " " + back.ConnectedSince,
            noon.AddHours(-3).ToString("o") + " False");
        Check("un fichier de réveil abîmé vaut « jamais relancé »",
            (Unstick.Read("n'importe quoi").LastReset == null).ToString(), "True");
        Check("le script de PowerShell vérifie d'abord qu'il s'arrête à la première erreur",
            Radio.Script[1], "if ($ErrorActionPreference -ne 'Stop') { exit 7 }");
        Check("le script de PowerShell tient en une instruction par ligne et finit par exit 0",
            Radio.Script[Radio.Script.Length - 1], "exit 0");

        Console.WriteLine(failures == 0 ? "Tous les tests passent." : failures + " test(s) en échec.");
        return failures == 0 ? 0 : 1;
    }

    static string Names(IList<Entry> sessions)
    {
        return string.Join(",", sessions.Select(e => e.Name + " " + e.State).ToArray());
    }

    static void Check(string name, string actual, string expected)
    {
        if (actual == expected) { Console.WriteLine("ok   " + name); return; }
        failures++;
        Console.WriteLine("ÉCHEC " + name + "\n     attendu : " + expected + "\n     obtenu  : " + actual);
    }

    static void CheckThrows(string name, Action action)
    {
        try { action(); }
        catch (FormatException) { Console.WriteLine("ok   " + name); return; }
        failures++;
        Console.WriteLine("ÉCHEC " + name + " : aucune erreur");
    }
}
