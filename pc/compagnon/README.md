# Compagnon : le programme du PC

Envoie au Pixel, en Bluetooth, ce que font les sessions ouvertes : à chaque envoi, toute la liste en une ligne JSON,
la plus récente d'abord, six au plus, selon le contrat
`{ "sessions": [{ "id": "8 caractères hexadécimaux", "name": "nom du dossier", "state": "work|wait|done|fail", "work": "read|think|code", "subs": "1..9" }, …] }`.
Les champs `work` et `subs` (chaînes JSON optionnelles, émises uniquement en état `work`) décrivent l'attitude réelle
du visage et le nombre de sous-agents actifs.
C'est le PC qui tient la liste, dans `compagnon.sessions.txt` à côté du `.exe` (chaque appel est un nouveau
processus) ; une session « off » en sort. Le téléphone l'affiche telle quelle : celle qui attend devant, un témoin
par session à partir de deux. Il écoute seulement pendant l'écran de veille du compagnon, sur le côté, et ne
répond jamais.

## Construire (Windows, sans rien installer)

Double-cliquer `installer.bat` sur un nouveau PC : il compile `envoyer.exe` avec le `csc.exe` de .NET Framework 4
(déjà présent sur Windows), joue les tests, puis lance l'assistant d'installation (sélection du Pixel appairé et
branchement automatique d'Antigravity / Claude Code).

Ou simplement `construire.bat` pour compiler et lancer les tests (« Tous les tests passent. »).

Puis créer `compagnon.local.txt` à côté du `.exe`, avec l'adresse Bluetooth du Pixel sur une ligne
(`AA:BB:CC:DD:EE:FF`, dans Réglages > À propos du téléphone). Ce fichier reste sur le PC (ignoré par git).

## Utiliser

| Commande | Effet |
|---|---|
| `envoyer.exe work` (ou `wait`, `done`, `fail`, `off`) | Change l'état de la session du dossier courant (`off` la retire), puis envoie toute la liste et ferme la connexion. Sans réponse, nouvel essai après 5, 10, 30 et 60 s, puis abandon |
| `envoyer.exe wait api` | La même chose pour la session nommée `api` : plusieurs noms, plusieurs sessions |
| `envoyer.exe wait api <session_id>` | Pour les hooks, plus tard : l'id vient de la vraie session (son SHA-256), le nom reste celui du dossier |
| `envoyer.exe vider` | Oublie toutes les sessions : le téléphone passe au noir. Si le relais tourne, `vider` comme `work`, `wait`… passent par lui, qui tient déjà la connexion |
| `envoyer.exe` | Connexion gardée ouverte : `1`, `2`, `3` choisissent une session, puis `w` travaille, `a` t'attend, `f` a fini, `e` a échoué, `o` fermée, `q` quitter |
| `envoyer.exe demo` (ou `demo 5`) | Une session et ses quatre visages, puis deux et trois sessions (témoins, celle qui attend devant, leur nombre), 8 s par étape, 3 tours, puis noir. Comme `envoyer.exe` seul, réessaie la première connexion après 5, 10, 30 et 60 s |
| `envoyer.exe essai 20` | 20 envois alternés work / wait, un toutes les 3 s, connexion ouverte, avec le temps de chacun |
| `envoyer.exe reveil` | Rappelle comment couper et rallumer le Bluetooth à la main (sans script caché) |
| `envoyer.exe installer` | Copie `envoyer.exe` dans `%LOCALAPPDATA%\Bercail`, choisit le Pixel appairé et branche Antigravity / Claude Code |
| `envoyer.exe desinstaller` | Retire les hooks Bercail d'Antigravity / Claude Code et supprime l'exécutable installé |
| `envoyer.exe appareils` | Liste les appareils Bluetooth déjà appairés sur Windows (sans scan radio) |
| `envoyer.exe relais [--stop]` | Garde la connexion ouverte pour les hooks via un tube nommé local multi-instances (démarré automatiquement) |
| `envoyer.exe status` (ou `statut`) | Affiche l'état du relais, du Bluetooth, les sessions actives (activité, sous-agents, âge) et les derniers inconnus |
| `envoyer.exe hook` | Lit un événement de hook (Antigravity ou Claude Code) sur `stdin`, le transmet au relais et répond `{}` |
| `node hook.mjs` | Même traduction de hook en Node.js (utilisée par défaut par `installer` si Node est présent : zéro lancement d'`envoyer.exe` à chaque hook ; démarre automatiquement le relais une fois s'il est absent, délai de 5 min entre essais, sans registre ni dossier Démarrage) |
| `envoyer.exe trace [on|off]` | Active ou coupe la trace locale `compagnon.trace.txt` (métadonnées uniquement, aucun prompt ni chemin) |
| `envoyer.exe --test` | Les tests du contrat, du réveil Bluetooth, des hooks et de l'installation |

Avec la connexion gardée ouverte (`envoyer.exe` seul, `demo` ou `relais`), verrouiller la session Windows (Win + L) met le
téléphone au noir ; la déverrouiller renvoie la liste. Côté téléphone, « travaille » en tête sans nouvelles pendant
10 minutes rend le visage somnolent.

En mode manuel (`work`, `demo`…), le nom envoyé est celui du dossier courant ou celui donné (coupé à 12 caractères),
l'id le début du SHA-256 de la session ou du nom. En mode `hook`, `envoyer.exe` lit l'identifiant de session et le
dossier directement depuis l'événement Antigravity (`~/.gemini/config/hooks.json`) ou Claude Code
(`~/.claude/settings.json`), sans jamais envoyer de prompt, de code ni de chemin complet.

## Hooks : ce que Bercail comprend de chaque outil

Le téléphone ne connaît que le contrat ci-dessus. Tout ce qui est propre à un outil (Claude Code, Antigravity…)
reste ici, dans `Hook.cs` : un adaptateur par outil, avec sa table événement → état.

| Outil | work | wait | done | fail | off |
|---|---|---|---|---|---|
| Claude Code | `UserPromptSubmit`, `PreToolUse` (tous outils : `read`/`think`/`code`), `PostToolUse`, `PostToolUseFailure`, `SubagentStart` | `PreToolUse` AskUserQuestion, `PermissionRequest`, `Notification` elicitation | `Stop`, `Interrupt` (Échap) | `StopFailure` | `SessionEnd` |
| Antigravity | `PreInvocation`, `PreToolUse` (tous outils : `read`/`think`/`code`), `PostToolUse` ask_question, `Stop` avec `fullyIdle: false` | `PreToolUse` ask_question | `Stop` avec `fullyIdle: true` (annulé compris) | `Stop` parent en erreur ou à court de budget | |

Antigravity n'a pas d'événement de permission : quand il attend ton feu vert, le visage reste « travaille ». Les
sous-agents comptent pour la session de leur parent (`rootConversationId` pour Antigravity, `agent_id` pour Claude
Code) : leur démarrage/activité rafraîchit « travaille » et incrémente le compteur `subs` sans jamais écraser « t'attend »,
« a fini » ou « a échoué », et leur arrêt retire uniquement leur satellite (`subend`). Les sessions expirent
automatiquement dans le relais (25 min pour `work`, 30 min pour `wait`, 15 min pour `fail`, 5 min pour `done`,
10 min pour un sous-agent muet), et un nom générique (`antigravity` / `claude`) n'écrase jamais un vrai nom de dossier déjà connu.

Un événement qu'aucune table ne connaît ne change rien et s'écrit dans `compagnon.inconnus.txt`, à côté du `.exe` :
l'outil et le nom de l'événement, ou les seules clés du JSON pour un outil inconnu, jamais une valeur. C'est le
premier endroit où regarder après une mise à jour d'un outil.

Ajouter un outil : une classe `AgentAdapter` dans `Hook.cs` et sa ligne dans `Hook.Adapters`, des tests qui rejouent
ses vrais événements (copiés de sa doc ou de `compagnon.inconnus.txt`), et son branchement dans `Install.cs`.

L'installeur sauvegarde `settings.json` / `hooks.json` (`.bercail-AAAAMMJJ-HHMMSS.bak`) avant chaque changement.
Pour Claude Code, il écrit la forme exec (`command` + `args`), sans shell : elle marche avec ou sans Git Bash.

## Pourquoi du C#

Le Bluetooth de Python sous Windows demande le numéro de canal RFCOMM, qu'Android tire au hasard. Winsock le
trouve lui-même à partir de l'UUID du service quand on lui donne le canal 0 : c'est ce que fait `envoyer.cs`.
L'UUID est le même que `COMPANION_SERVICE` dans `:data:companion`.

## En cas de souci

| Symptôme | Remède |
|---|---|
| `TimedOut` au bout de ~5 s, même téléphone en veille avec le point gris (debug) | L'adaptateur Bluetooth (ex. Intel) peut rester bloqué pour le Bluetooth classique : coupe et rallume le Bluetooth dans les paramètres rapides de Windows (`envoyer.exe` ne lance plus de script PowerShell caché) |
| Pas de point gris sur l'écran de veille (debug) | Le téléphone n'écoute pas : compagnon activé dans les réglages Bercail, en charge, sur le côté, rotation auto |
