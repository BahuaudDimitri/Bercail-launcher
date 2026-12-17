# :feature:companion

Le compagnon de bureau : l'écran de veille qui montre ce que fait le PC, reçu en Bluetooth.

- **Expose** : `CompanionRoute` (écoute le PC tant que le téléphone est sur le côté, c'est-à-dire l'écran en paysage, rotation automatique activée, et seulement si le compagnon est allumé dans les réglages ; éteint, il demande à fermer l'écran de veille), `CompanionView` (noir pur, ou le visage `BcFace` de l'état reçu au-dessus d'un mot : « travaille », « t'attend », « a fini », « a échoué » ; « Bluetooth non autorisé » reste en texte seul). Les couleurs suivent le moment de la journée.
- **Ne doit pas** : savoir comment le PC est joint (il ne voit que `CompanionLink`), ni renvoyer quoi que ce soit au PC.
- **Batterie** : l'écoute ne s'ouvre que pendant l'écran de veille et sur le côté ; remis debout, écran de veille arrêté ou fermé, elle se ferme. Le visage s'anime à 20 images/s au plus, et rien ne bouge sur l'écran noir.
- **Écran OLED** : tout le contenu se décale d'un cran par minute sur un chemin de 9 positions (`burnInStep`), pour ne pas marquer l'écran.
- **Tests** : `CompanionUiTest`, `BurnInTest`.
