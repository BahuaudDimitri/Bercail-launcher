# Compagnon : le programme du PC

Envoie au Pixel, en Bluetooth, ce que fait une session : une ligne JSON par message, selon le contrat
`{ "id": "8 caractères hexadécimaux", "name": "nom du dossier", "state": "work|wait|done|fail|off" }`.
Le téléphone écoute seulement pendant l'écran de veille du compagnon, sur le côté, et ne répond jamais.

## Construire (Windows, sans rien installer)

Double-cliquer `construire.bat` : il compile `envoyer.exe` avec le `csc.exe` de .NET Framework 4, déjà présent
sur Windows, puis joue les tests du contrat (« Tous les tests passent. »).

Puis créer `compagnon.local.txt` à côté du `.exe`, avec l'adresse Bluetooth du Pixel sur une ligne
(`AA:BB:CC:DD:EE:FF`, dans Réglages > À propos du téléphone). Ce fichier reste sur le PC (ignoré par git).

## Utiliser

| Commande | Effet |
|---|---|
| `envoyer.exe work` (ou `wait`, `done`, `fail`, `off`) | Un envoi, puis la connexion se ferme. Sans réponse, nouvel essai après 5, 10, 30 et 60 s, puis abandon |
| `envoyer.exe` | Connexion gardée ouverte : `w` travaille, `a` t'attend, `f` a fini, `e` a échoué, `o` éteint, `q` quitter |
| `envoyer.exe demo` (ou `demo 5`) | Fait défiler les quatre visages (travaille, t'attend, a fini, a échoué), 8 s chacun, 3 tours, puis éteint. Comme `envoyer.exe` seul, réessaie la première connexion après 5, 10, 30 et 60 s |
| `envoyer.exe essai 20` | 20 envois alternés work / wait, un toutes les 3 s, connexion ouverte, avec le temps de chacun |
| `envoyer.exe --test` | Les tests du contrat |

Avec la connexion gardée ouverte (`envoyer.exe` seul ou `demo`), verrouiller la session Windows (Win + L) met le
téléphone au noir ; la déverrouiller renvoie le dernier état. Côté téléphone, « travaille » sans nouvelles pendant
10 minutes devient « ? ».

Le nom envoyé est celui du dossier courant (coupé à 12 caractères), l'id celui d'une session d'essai : jamais
de prompt, de code ni de chemin complet. Les vraies sessions Claude Code viendront par les hooks, plus tard.

## Pourquoi du C#

Le Bluetooth de Python sous Windows demande le numéro de canal RFCOMM, qu'Android tire au hasard. Winsock le
trouve lui-même à partir de l'UUID du service quand on lui donne le canal 0 : c'est ce que fait `envoyer.cs`.
L'UUID est le même que `COMPANION_SERVICE` dans `:data:companion`.

## En cas de souci

| Symptôme | Remède |
|---|---|
| `TimedOut` au bout de ~5 s, même téléphone en veille avec le point gris (debug) | Couper puis rallumer le Bluetooth du PC (paramètres rapides). Vu le 18 déc. : l'adaptateur Intel restait bloqué pour le Bluetooth classique, la souris et le clavier (basse consommation) marchaient encore |
| Pas de point gris sur l'écran de veille (debug) | Le téléphone n'écoute pas : compagnon activé dans les réglages Bercail, en charge, sur le côté, rotation auto |
