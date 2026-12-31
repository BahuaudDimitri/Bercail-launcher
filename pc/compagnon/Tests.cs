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

        RunJsonTests();
        RunHookTests();
        RunRelayTests();
        RunInstallTests();

        Console.WriteLine(failures == 0 ? "Tous les tests passent." : failures + " test(s) en échec.");
        return failures == 0 ? 0 : 1;
    }

    static string Names(IList<Entry> sessions)
    {
        return string.Join(",", sessions.Select(e => e.Name + " " + e.State).ToArray());
    }

    static void RunJsonTests()
    {
        JsonObject parsed = Json.ParseObject("{\"a\":1,\"b\":true,\"c\":\"x\\\"y\",\"d\":[1,null,{\"e\":\"ok\"}]}");
        Check("le JSON lit une chaîne échappée", parsed.GetString("c"), "x\"y");
        Check("le JSON lit un booléen", (parsed.GetBool("b") == true).ToString(), "True");
        JsonObject nested = parsed.GetArray("d")[2] as JsonObject;
        Check("le JSON lit un objet dans un tableau", nested != null ? nested.GetString("e") : null, "ok");

        JsonObject obj = new JsonObject();
        obj.Set("premier", "un");
        obj.Set("second", 2);
        Check("le JSON formaté garde l'ordre des clés",
            Json.Format(obj).Replace("\r", ""),
            "{\n  \"premier\": \"un\",\n  \"second\": 2\n}");
    }

    static void RunHookTests()
    {
        HookMessage agWork = Hook.Translate(
            "{\"hookEventName\":\"PreInvocation\",\"conversationId\":\"conv-1\",\"cwd\":\"C:\\\\projets\\\\Bercail-launcher\"}");
        Check("Antigravity PreInvocation donne work avec le nom du dossier",
            agWork.ToContractLine(),
            Contract.Line(Contract.IdOf("conv-1"), "Bercail-launcher", "work", "think", 0));

        HookMessage agAsk = Hook.Translate(
            "{\"hookEventName\":\"PreToolUse\",\"conversationId\":\"conv-1\",\"cwd\":\"C:\\\\projets\\\\bercail\",\"toolCall\":{\"name\":\"ask_question\"}}");
        Check("Antigravity ask_question donne wait",
            agAsk.State, "wait");

        HookMessage agTool = Hook.Translate(
            "{\"hookEventName\":\"PreToolUse\",\"conversationId\":\"conv-1\",\"cwd\":\"C:\\\\projets\\\\bercail\",\"toolCall\":{\"name\":\"run_command\"}}");
        Check("Antigravity autre outil donne work",
            agTool.State, "work");

        HookMessage agAfterAsk = Hook.Translate(
            "{\"hookEventName\":\"PostToolUse\",\"conversationId\":\"conv-1\",\"cwd\":\"C:\\\\projets\\\\bercail\",\"toolCall\":{\"name\":\"ask_question\"}}");
        Check("Antigravity après ask_question repasse à work",
            agAfterAsk.State, "work");

        Check("Antigravity après un outil ordinaire est ignoré",
            (Hook.Translate("{\"hookEventName\":\"PostToolUse\",\"conversationId\":\"conv-1\",\"toolCall\":{\"name\":\"run_command\"}}") == null).ToString(),
            "True");

        HookMessage agDone = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"conv-1\",\"workspacePaths\":[\"C:\\\\ws\\\\mon-app\"],\"terminationReason\":\"NO_TOOL_CALL\"}");
        Check("Antigravity Stop normal donne done et lit workspacePaths",
            agDone.ToContractLine(),
            Contract.Line(Contract.IdOf("conv-1"), "mon-app", "done"));

        HookMessage agFail = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"conv-1\",\"terminationReason\":\"ERROR\",\"error\":\"boom\"}");
        Check("Antigravity Stop en erreur donne fail avec repli sur antigravity",
            agFail.ToContractLine(),
            Contract.Line(Contract.IdOf("conv-1"), "antigravity", "fail"));

        HookMessage agCanceled = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"conv-1\",\"terminationReason\":\"USER_CANCELED\"}");
        Check("Antigravity Stop annulé par l'utilisateur donne done : la session reste visible",
            agCanceled.State, "done");

        // Exemple réel de la doc Antigravity : un sous-agent a son conversationId, mais le rootConversationId du parent.
        HookMessage agChild = Hook.Translate(
            "{\"hookEventName\":\"PreInvocation\",\"conversationId\":\"enfant-7\",\"rootConversationId\":\"conv-1\"," +
            "\"workspacePaths\":[\"C:\\\\ws\\\\mon-app\"],\"cwd\":\"C:\\\\ws\\\\mon-app\",\"modelName\":\"gemini\"," +
            "\"lastUserInput\":\"secret\",\"invocationNum\":2,\"initialNumSteps\":0}");
        Check("Antigravity : un sous-agent compte pour la session de son parent",
            agChild.Id + " " + agChild.State + " " + agChild.Work + " " + agChild.IsSubagent + " " +
            agChild.ToPipeLine().Contains("\tsub=" + Contract.IdOf("enfant-7")),
            Contract.IdOf("conv-1") + " work think True True");

        HookMessage agNotIdle = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"conv-1\",\"rootConversationId\":\"conv-1\"," +
            "\"terminationReason\":\"NO_TOOL_CALL\",\"fullyIdle\":false}");
        Check("Antigravity Stop avec fullyIdle=false reste work",
            agNotIdle.State + " " + agNotIdle.Work, "work think");

        HookMessage agCanceledNotIdle = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"conv-1\",\"rootConversationId\":\"conv-1\"," +
            "\"terminationReason\":\"USER_CANCELED\",\"fullyIdle\":false}");
        Check("Antigravity Stop annulé avec fullyIdle=false donne done",
            agCanceledNotIdle.State, "done");

        HookMessage agSubStop = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"enfant-7\",\"rootConversationId\":\"conv-1\"," +
            "\"terminationReason\":\"NO_TOOL_CALL\",\"fullyIdle\":true}");
        Check("Antigravity Stop d'un sous-agent émet subend sans fermer le parent",
            agSubStop.Id + " " + agSubStop.IsSubagentStop + " " +
            agSubStop.ToPipeLine().EndsWith("\tsubend=" + Contract.IdOf("enfant-7")),
            Contract.IdOf("conv-1") + " True True");

        HookMessage agSubErr = Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"enfant-7\",\"rootConversationId\":\"conv-1\"," +
            "\"terminationReason\":\"ERROR\",\"error\":\"boom\"}");
        Check("Antigravity Stop d'un sous-agent en erreur émet aussi subend",
            agSubErr.IsSubagentStop + " " +
            agSubErr.ToPipeLine().EndsWith("\tsubend=" + Contract.IdOf("enfant-7")),
            "True True");

        Check("Antigravity read_file donne work=read",
            Hook.Translate("{\"hookEventName\":\"PreToolUse\",\"conversationId\":\"conv-1\",\"toolCall\":{\"name\":\"read_file\"}}").Work,
            "read");
        Check("Antigravity invoke_subagent donne work=think",
            Hook.Translate("{\"hookEventName\":\"PreToolUse\",\"conversationId\":\"conv-1\",\"toolCall\":{\"name\":\"invoke_subagent\"}}").Work,
            "think");
        Check("Antigravity edit_file donne work=code",
            Hook.Translate("{\"hookEventName\":\"PreToolUse\",\"conversationId\":\"conv-1\",\"toolCall\":{\"name\":\"edit_file\"}}").Work,
            "code");

        List<string> traceLines = new List<string>();
        Hook.Translate(
            "{\"hookEventName\":\"Stop\",\"conversationId\":\"enfant-7\",\"rootConversationId\":\"conv-1\"," +
            "\"cwd\":\"C:\\\\secret-path\\\\proj\",\"lastUserInput\":\"TOP_SECRET_PROMPT\"," +
            "\"terminationReason\":\"NO_TOOL_CALL\",\"fullyIdle\":false}", null, traceLines.Add);
        string traceLine = traceLines.Count > 0 ? traceLines[0] : "";
        Check("la trace contient les métadonnées sans valeur sensible ni chemin",
            (traceLine.Contains("event=Stop") && traceLine.Contains("sub=1") && traceLine.Contains("idle=false") &&
                traceLine.Contains("keys=") && !traceLine.Contains("TOP_SECRET_PROMPT") &&
                !traceLine.Contains("secret-path")).ToString(),
            "True");

        Check("Claude UserPromptSubmit donne work",
            Hook.Translate("{\"hook_event_name\":\"UserPromptSubmit\",\"session_id\":\"s1\",\"cwd\":\"D:\\\\code\\\\bercail\"}").ToContractLine(),
            Contract.Line(Contract.IdOf("s1"), "bercail", "work", "think", 0));
        Check("Claude Read donne work=read",
            Hook.Translate("{\"hook_event_name\":\"PreToolUse\",\"session_id\":\"s1\",\"tool_name\":\"Read\"}").Work,
            "read");
        Check("Claude Agent donne work=think",
            Hook.Translate("{\"hook_event_name\":\"PreToolUse\",\"session_id\":\"s1\",\"tool_name\":\"Agent\"}").Work,
            "think");
        Check("Claude Bash donne work=code",
            Hook.Translate("{\"hook_event_name\":\"PreToolUse\",\"session_id\":\"s1\",\"tool_name\":\"Bash\"}").Work,
            "code");
        HookMessage clSubStart = Hook.Translate("{\"hook_event_name\":\"SubagentStart\",\"session_id\":\"s1\",\"agent_id\":\"sub-9\"}");
        Check("Claude SubagentStart émet sub=<id>",
            clSubStart.IsSubagent + " " + clSubStart.ToPipeLine().Contains("\tsub=" + Contract.IdOf("sub-9")),
            "True True");
        HookMessage clSubStop = Hook.Translate("{\"hook_event_name\":\"SubagentStop\",\"session_id\":\"s1\",\"agent_id\":\"sub-9\"}");
        Check("Claude SubagentStop émet subend=<id>",
            clSubStop.IsSubagentStop + " " + clSubStop.ToPipeLine().EndsWith("\tsubend=" + Contract.IdOf("sub-9")),
            "True True");
        HookMessage clAgentStop = Hook.Translate("{\"hook_event_name\":\"Stop\",\"session_id\":\"s1\",\"agent_id\":\"sub-9\"}");
        Check("Claude Stop d'un sous-agent émet subend sans fermer le parent",
            clAgentStop.IsSubagentStop.ToString(),
            "True");
        Check("Claude AskUserQuestion donne wait",
            Hook.Translate("{\"hook_event_name\":\"PreToolUse\",\"session_id\":\"s1\",\"tool_name\":\"AskUserQuestion\"}").State,
            "wait");
        Check("Claude PermissionRequest donne wait",
            Hook.Translate("{\"hook_event_name\":\"PermissionRequest\",\"session_id\":\"s1\"}").State,
            "wait");
        Check("Claude Notification d'une question (elicitation) donne wait",
            Hook.Translate("{\"hook_event_name\":\"Notification\",\"session_id\":\"s1\",\"notification_type\":\"elicitation_dialog\"}").State,
            "wait");
        Check("Claude Notification idle_prompt, 60 s après la fin, ne change rien",
            (Hook.Translate("{\"hook_event_name\":\"Notification\",\"session_id\":\"s1\",\"notification_type\":\"idle_prompt\"}") == null).ToString(),
            "True");
        Check("Claude après un outil ordinaire (permission accordée) repasse à work",
            Hook.Translate("{\"hook_event_name\":\"PostToolUse\",\"session_id\":\"s1\",\"tool_name\":\"Bash\"}").State,
            "work");
        Check("Claude après un outil en échec repasse à work",
            Hook.Translate("{\"hook_event_name\":\"PostToolUseFailure\",\"session_id\":\"s1\",\"tool_name\":\"Bash\"}").State,
            "work");
        Check("Claude Interrupt (Échap) donne done",
            Hook.Translate("{\"hook_event_name\":\"Interrupt\",\"session_id\":\"s1\"}").State,
            "done");
        Check("Claude Stop donne done",
            Hook.Translate("{\"hook_event_name\":\"Stop\",\"session_id\":\"s1\"}").State,
            "done");
        Check("Claude StopFailure donne fail",
            Hook.Translate("{\"hook_event_name\":\"StopFailure\",\"session_id\":\"s1\"}").State,
            "fail");
        Check("Claude SessionEnd donne off",
            Hook.Translate("{\"hook_event_name\":\"SessionEnd\",\"session_id\":\"s1\"}").State,
            "off");
        Check("un JSON invalide est ignoré sans erreur",
            (Hook.Translate("{pas du json") == null).ToString(),
            "True");

        // Journal des inconnus : l'outil et l'événement, ou les seules clés ; jamais une valeur.
        List<string> log = new List<string>();
        HookMessage future = Hook.Translate(
            "{\"hook_event_name\":\"BrandNewEvent\",\"session_id\":\"s1\",\"prompt\":\"secret\"}", log.Add);
        Check("Claude : un événement inconnu ne change rien et part au journal",
            (future == null) + " " + string.Join("|", log.ToArray()), "True claude\tBrandNewEvent");
        log.Clear();
        Hook.Translate("{\"event\":\"start\",\"thread\":\"secret\",\"dir\":\"C:\\\\x\"}", log.Add);
        Check("un outil inconnu : seules ses clés partent au journal",
            string.Join("|", log.ToArray()), "?\tclés : dir,event,thread");
        log.Clear();
        Hook.Translate("{\"hook_event_name\":\"Stop\",\"session_id\":\"s1\"}", log.Add);
        Check("un événement connu n'écrit rien au journal", log.Count.ToString(), "0");
    }

    static void RunRelayTests()
    {
        DateTime t0 = new DateTime(2026, 12, 18, 10, 0, 0, DateTimeKind.Utc);
        string work = "{\"sessions\":[{\"id\":\"00000000\",\"name\":\"bercail\",\"state\":\"work\"}]}";
        string done = "{\"sessions\":[{\"id\":\"00000000\",\"name\":\"bercail\",\"state\":\"done\"}]}";

        Check("le relais ignore une seconde ligne identique avant 20 s",
            Relay.ShouldSend(work, work, t0, t0.AddSeconds(19)).ToString(), "False");
        Check("le relais renvoie une ligne identique après 20 s pour rafraîchir le téléphone",
            Relay.ShouldSend(work, work, t0, t0.AddSeconds(20)).ToString(), "True");
        Check("le relais envoie tout de suite un changement d'état",
            Relay.ShouldSend(done, work, t0, t0.AddSeconds(1)).ToString(), "True");

        // Contrat enrichi (work + subs en chaînes JSON).
        Check("le contrat ajoute work et subs (chaîne) pour work",
            Contract.Line("0000000a", "bercail", "work", "read", 2),
            "{\"id\":\"0000000a\",\"name\":\"bercail\",\"state\":\"work\",\"work\":\"read\",\"subs\":\"2\"}");
        Check("le contrat borne subs à 9 et omet work/subs hors de work",
            Contract.Line("0000000a", "bercail", "work", "code", 25) + "|" + Contract.Line("0000000a", "bercail", "done", "read", 3),
            "{\"id\":\"0000000a\",\"name\":\"bercail\",\"state\":\"work\",\"work\":\"code\",\"subs\":\"9\"}|{\"id\":\"0000000a\",\"name\":\"bercail\",\"state\":\"done\"}");

        // Activité de sous-agent : crée ou rafraîchit work, sans jamais écraser wait/done/fail du parent.
        List<Entry> subCreated = Sessions.Update(new List<Entry>(), "0000000a", "antigravity", "work", t0, true);
        Check("un sous-agent ouvre work si la session est absente",
            Names(subCreated), "antigravity work");
        List<Entry> subRefreshed = Sessions.Update(subCreated, "0000000a", "antigravity", "work", t0.AddMinutes(5), true);
        Check("un sous-agent rafraîchit work et son horodatage",
            subRefreshed[0].State + " " + (subRefreshed[0].UpdatedUtc == t0.AddMinutes(5)), "work True");
        foreach (string protectedState in new[] { "wait", "done", "fail" })
        {
            List<Entry> parent = Sessions.Update(new List<Entry>(), "0000000a", "Bercail-launcher", protectedState, t0, false);
            List<Entry> afterSub = Sessions.Update(parent, "0000000a", "antigravity", "work", t0.AddMinutes(1), true);
            Check("un sous-agent n'écrase pas l'état parent " + protectedState,
                Names(afterSub), "Bercail-launcher " + protectedState);
        }

        // Suivi des sous-agents distincts, retrait par subend, expiration et remise à zéro à done/fail/off.
        List<Entry> withSubs = Sessions.Update(new List<Entry>(), "0000000a", "proj", "work", t0, false, "code", null, false);
        withSubs = Sessions.Update(withSubs, "0000000a", "proj", "work", t0.AddSeconds(1), true, "read", "sub-a", false);
        withSubs = Sessions.Update(withSubs, "0000000a", "proj", "work", t0.AddSeconds(2), true, "think", "sub-b", false);
        Check("deux sous-agents distincts comptent pour 2 et gardent l'activité",
            withSubs[0].Subagents + " " + withSubs[0].Work, "2 think");
        List<Entry> oneRemoved = Sessions.Update(withSubs, "0000000a", "proj", "work", t0.AddSeconds(3), false, null, "sub-a", true);
        Check("subend retire uniquement le sous-agent concerné",
            oneRemoved[0].Subagents.ToString(), "1");
        List<Entry> subExpired = Sessions.Prune(withSubs, t0.AddMinutes(10).AddSeconds(1));
        Check("un sous-agent inactif expire après 10 min sans fermer la session",
            subExpired.Count + " " + subExpired[0].Subagents, "1 1");
        List<Entry> parentDone = Sessions.Update(withSubs, "0000000a", "proj", "done", t0.AddSeconds(5), false, null, null, false);
        Check("done remet les sous-agents et work à zéro",
            parentDone[0].Subagents + " " + (parentDone[0].Work == null), "0 True");

        // Conservation de deux sessions de LLM différents (Claude + Antigravity) sans conflit.
        List<Entry> multi = Sessions.Update(new List<Entry>(), "000000aa", "Bercail", "work", t0, false, "code", null, false);
        multi = Sessions.Update(multi, "000000bb", "Bercail", "work", t0.AddSeconds(1), false, "read", null, false);
        multi = Sessions.Update(multi, "000000aa", "claude", "wait", t0.AddSeconds(2), false, null, null, false);
        Check("Claude et Antigravity coexistent sans écraser leurs états ni leurs noms",
            Names(multi), "Bercail wait,Bercail work");

        // Conservation du vrai nom de projet face à un repli générique.
        List<Entry> named = Sessions.Update(new List<Entry>(), "0000000a", "Bercail-launcher", "work", t0, false);
        List<Entry> keptName = Sessions.Update(named, "0000000a", "antigravity", "done", t0.AddMinutes(1), false);
        Check("un nom générique antigravity ne remplace pas le nom du dossier",
            Names(keptName), "Bercail-launcher done");
        List<Entry> claudeNamed = Sessions.Update(new List<Entry>(), "0000000b", "mon-api", "work", t0, false);
        List<Entry> claudeKept = Sessions.Update(claudeNamed, "0000000b", "claude", "wait", t0.AddMinutes(1), false);
        Check("un nom générique claude ne remplace pas le nom du dossier",
            Names(claudeKept), "mon-api wait");

        // Expiration (TTL) différenciée par état et persistance des horodatages + work + subs.
        List<Entry> ttlList = new List<Entry>
        {
            new Entry("00000001", "w24", "work", t0.AddMinutes(-24)),
            new Entry("00000002", "w25", "work", t0.AddMinutes(-25)),
            new Entry("00000003", "a29", "wait", t0.AddMinutes(-29)),
            new Entry("00000004", "a30", "wait", t0.AddMinutes(-30)),
            new Entry("00000005", "d4", "done", t0.AddMinutes(-4)),
            new Entry("00000006", "d5", "done", t0.AddMinutes(-5)),
            new Entry("00000007", "f14", "fail", t0.AddMinutes(-14)),
            new Entry("00000008", "f15", "fail", t0.AddMinutes(-15))
        };
        Check("Prune applique les TTL différenciés (work 25m, wait 30m, done 5m, fail 15m)",
            Names(Sessions.Prune(ttlList, t0)), "w24 work,a29 wait,d4 done,f14 fail");

        List<Entry> savedWithMeta = new List<Entry> { new Entry("0000000a", "site", "work", t0, "read", 2, null) };
        List<Entry> loadedWithMeta = Sessions.Read(Sessions.Write(savedWithMeta));
        Check("Write/Read conserve l'horodatage Unix, work et subs",
            loadedWithMeta[0].Name + " " + loadedWithMeta[0].State + " " + loadedWithMeta[0].Work + " " +
            loadedWithMeta[0].Subagents + " " + (loadedWithMeta[0].UpdatedUtc == t0),
            "site work read 2 True");
        List<Entry> loadedFourCol = Sessions.Read("0000000a\tquatre\twait\t1797588000\n");
        Check("Read lit encore l'ancien format à 4 colonnes",
            Names(loadedFourCol), "quatre wait");
        List<Entry> loadedLegacy = Sessions.Read("0000000a\tlegacy\tdone\n");
        Check("Read lit encore l'ancien format à 3 colonnes",
            Names(loadedLegacy), "legacy done");
    }

    static void RunInstallTests()
    {
        Check("une adresse Bluetooth s'affiche en paires hexadécimales",
            PairedBluetooth.FormatAddress(0xAABBCCDDEE01UL), "AA:BB:CC:DD:EE:01");

        string exe = @"C:\Users\moi\AppData\Local\Bercail\envoyer.exe";

        string agBefore = "{\n  \"autre-hook\": {\n    \"Stop\": []\n  }\n}";
        string agMerged = HookConfig.MergeAntigravity(agBefore, exe);
        JsonObject agObj = Json.ParseObject(agMerged);
        Check("MergeAntigravity garde les autres hooks",
            agObj.ContainsKey("autre-hook").ToString(), "True");
        Check("MergeAntigravity ajoute bercail-compagnon",
            (agObj.GetObject("bercail-compagnon") != null).ToString(), "True");
        JsonObject agPreTool = agObj.GetObject("bercail-compagnon").GetArray("PreToolUse")[0] as JsonObject;
        Check("MergeAntigravity écoute tous les PreToolUse (sans matcher)",
            (agPreTool.ContainsKey("type") && !agPreTool.ContainsKey("matcher")).ToString(), "True");
        Check("MergeAntigravity est idempotent",
            HookConfig.MergeAntigravity(agMerged, exe), agMerged);

        string agRemoved = HookConfig.RemoveAntigravity(agMerged);
        JsonObject agAfter = Json.ParseObject(agRemoved);
        Check("RemoveAntigravity retire bercail-compagnon et garde le reste",
            (agAfter.ContainsKey("autre-hook") && !agAfter.ContainsKey("bercail-compagnon")).ToString(), "True");

        string claudeBefore = "{\n  \"model\": \"opus\",\n  \"hooks\": {\n    \"Stop\": [\n      {\n        \"hooks\": [\n          {\n            \"type\": \"command\",\n            \"command\": \"echo autre\"\n          }\n        ]\n      }\n    ]\n  }\n}";
        string claudeMerged = HookConfig.MergeClaude(claudeBefore, exe);
        JsonObject claudeObj = Json.ParseObject(claudeMerged);
        Check("MergeClaude garde les autres réglages",
            claudeObj.GetString("model"), "opus");
        Check("MergeClaude garde les autres hooks Stop",
            claudeObj.GetObject("hooks").GetArray("Stop").Count.ToString(), "2");
        JsonObject stopHandler = ((claudeObj.GetObject("hooks").GetArray("Stop")[1] as JsonObject)
            .GetArray("hooks")[0] as JsonObject);
        Check("MergeClaude écrit la forme exec, sans shell (marche aussi sans Git Bash)",
            stopHandler.GetString("command") + " " + string.Join(" ", stopHandler.GetArray("args").Select(a => (string)a).ToArray()),
            exe + " hook");
        Check("MergeClaude écoute tous les PreToolUse, PostToolUse, SubagentStart, SubagentStop et Interrupt",
            (!(claudeObj.GetObject("hooks").GetArray("PreToolUse")[0] as JsonObject).ContainsKey("matcher")) + " " +
            (!(claudeObj.GetObject("hooks").GetArray("PostToolUse")[0] as JsonObject).ContainsKey("matcher")) + " " +
            (claudeObj.GetObject("hooks").GetArray("SubagentStart") != null) + " " +
            (claudeObj.GetObject("hooks").GetArray("SubagentStop") != null) + " " +
            (claudeObj.GetObject("hooks").GetArray("Interrupt") != null),
            "True True True True True");
        Check("MergeClaude limite Notification aux vraies questions",
            (claudeObj.GetObject("hooks").GetArray("Notification")[0] as JsonObject).GetString("matcher"),
            "elicitation_dialog|elicitation_url_dialog");

        string oldInstall = "{\"hooks\":{\"Stop\":[{\"hooks\":[{\"type\":\"command\",\"command\":\"\\\"C:/x/envoyer.exe\\\" hook\"}]}]," +
            "\"Notification\":[{\"hooks\":[{\"type\":\"command\",\"command\":\"\\\"C:/x/envoyer.exe\\\" hook\"}]}]}}";
        JsonObject upgraded = Json.ParseObject(HookConfig.MergeClaude(oldInstall, exe));
        Check("MergeClaude remplace l'ancienne forme texte au lieu de la doubler",
            upgraded.GetObject("hooks").GetArray("Stop").Count + " " +
            (upgraded.GetObject("hooks").GetArray("Notification")[0] as JsonObject).GetString("matcher"),
            "1 elicitation_dialog|elicitation_url_dialog");
        Check("MergeClaude est idempotent",
            HookConfig.MergeClaude(claudeMerged, exe), claudeMerged);

        string claudeRemoved = HookConfig.RemoveClaude(claudeMerged);
        JsonObject claudeAfter = Json.ParseObject(claudeRemoved);
        Check("RemoveClaude retire uniquement Bercail et garde l'autre hook Stop",
            claudeAfter.GetObject("hooks").GetArray("Stop").Count.ToString(), "1");

        string script = @"C:\Users\moi\AppData\Local\Bercail\hook.mjs";
        JsonObject agNode = Json.ParseObject(HookConfig.MergeAntigravity(agMerged, exe, script));
        string agNodeCmd = (agNode.GetObject("bercail-compagnon").GetArray("PreInvocation")[0] as JsonObject).GetString("command");
        Check("MergeAntigravity configure node hook.mjs quand le script est fourni",
            agNodeCmd, "node \"" + script + "\"");
        JsonObject agNodeRemoved = Json.ParseObject(HookConfig.RemoveAntigravity(Json.Format(agNode)));
        Check("RemoveAntigravity retire aussi la variante hook.mjs",
            (agNodeRemoved.ContainsKey("autre-hook") && !agNodeRemoved.ContainsKey("bercail-compagnon")).ToString(), "True");

        string claudeNodeJson = HookConfig.MergeClaude(claudeMerged, exe, script);
        JsonObject claudeNodeObj = Json.ParseObject(claudeNodeJson);
        Check("MergeClaude remplace envoyer.exe par node hook.mjs sans doubler",
            claudeNodeObj.GetObject("hooks").GetArray("Stop").Count.ToString(), "2");
        JsonObject stopNodeHandler = ((claudeNodeObj.GetObject("hooks").GetArray("Stop")[1] as JsonObject)
            .GetArray("hooks")[0] as JsonObject);
        Check("MergeClaude écrit la forme exec node + hook.mjs",
            stopNodeHandler.GetString("command") + " " + string.Join(" ", stopNodeHandler.GetArray("args").Select(a => (string)a).ToArray()),
            "node " + script);
        Check("MergeClaude avec hook.mjs est idempotent",
            HookConfig.MergeClaude(claudeNodeJson, exe, script), claudeNodeJson);
        JsonObject claudeNodeRemoved = Json.ParseObject(HookConfig.RemoveClaude(claudeNodeJson));
        Check("RemoveClaude retire aussi node hook.mjs et garde l'autre hook Stop",
            claudeNodeRemoved.GetObject("hooks").GetArray("Stop").Count.ToString(), "1");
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
