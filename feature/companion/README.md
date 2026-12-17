# :feature:companion

Le compagnon de bureau : l'écran de veille qui montre ce que fait le PC, reçu en Bluetooth.

- **Expose** : `CompanionRoute` (écoute le PC tant que le téléphone est sur le côté, c'est-à-dire l'écran en paysage, rotation automatique activée, et seulement si le compagnon est allumé dans les réglages ; éteint, il demande à fermer l'écran de veille), `CompanionView` (noir pur, ou un mot et une ligne sous lui : « travaille », « t'attend », « Bluetooth non autorisé »).
- **Ne doit pas** : savoir comment le PC est joint (il ne voit que `CompanionLink`), ni renvoyer quoi que ce soit au PC.
- **Batterie** : l'écoute ne s'ouvre que pendant l'écran de veille et sur le côté ; remis debout, écran de veille arrêté ou fermé, elle se ferme. Rien ne bouge à l'écran.
- **Tests** : `CompanionUiTest`.
