# :feature:companion

Le compagnon de bureau : l'écran de veille qui montre ce que fait le PC, reçu en Bluetooth.

- **Expose** : `CompanionRoute` (toujours en portrait ; écoute le PC tant que le téléphone est couché sur un bord, dit par l'accéléromètre (`PhoneSide`), et seulement si le compagnon est allumé dans les réglages ; éteint, il demande à fermer l'écran de veille ; le visage tourné d'un quart vers ce bord (`lyingOn`), ses points arrivent un à un depuis la matrice (1 s) et repartent quand on le relève (0,5 s), à 20 images/s), `CompanionView` (noir pur, ou le visage `BcFace` des sessions reçues, sans aucun mot : celle qui attend une réponse passe devant, sinon la plus récente ; plusieurs qui attendent, leur nombre dans l'œil droit ; un témoin par session à partir de deux ; somnolent quand « travaille » reste sans nouvelles 10 minutes ; endormi, à 40 % de luminosité, dès l'entrée en veille et quand plus rien ne se passe sur le PC, puis noir au bout de 30 minutes ; seul « Bluetooth non autorisé » est écrit, puisqu'il demande un geste). Les couleurs suivent le moment de la journée.
- **Ne doit pas** : savoir comment le PC est joint (il ne voit que `CompanionLink`), ni renvoyer quoi que ce soit au PC.
- **Batterie** : l'accéléromètre n'est lu que pendant le rêve ; l'écoute ne s'ouvre que pendant l'écran de veille et sur le côté ; remis debout, écran de veille arrêté ou fermé, elle se ferme. Le visage s'anime à 20 images/s au plus, et rien ne bouge sur l'écran noir.
- **Écran OLED** : tout le contenu se décale d'un cran par minute sur un chemin de 9 positions (`burnInStep`), pour ne pas marquer l'écran.
- **Tests** : `CompanionUiTest`, `BurnInTest`.
