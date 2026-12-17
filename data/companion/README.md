# :data:companion

Le lien Bluetooth avec le PC, pour le compagnon de bureau.

- **Expose** : `BluetoothCompanion` (le `CompanionLink` réel : une prise RFCOMM annoncée sous `COMPANION_SERVICE`, que le programme du PC retrouve par cet UUID ; chaque ligne reçue passe telle quelle au domaine, qui la lit), `DeviceRotation` (la rotation automatique d'Android, lue dans ses réglages : le compagnon en a besoin pour savoir que le téléphone est couché).
- **Ne doit pas** : chercher des appareils, se connecter à quoi que ce soit, ni rien envoyer au PC. Seul ce module touche au Bluetooth (`BatteryRulesTest`).
- **Autorisation** : « Appareils à proximité » (`BLUETOOTH_CONNECT`). Sans elle, l'écoute le dit et n'ouvre rien ; Bluetooth éteint, elle se tait.
- **Batterie** : la prise s'ouvre quand l'écoute commence et se ferme quand elle s'arrête, c'est-à-dire avec l'écran de veille du compagnon, sur le côté. Aucune recherche, aucune boucle : Android réveille la prise quand le PC se connecte. La rotation n'est suivie que pendant qu'on l'écoute (les réglages, affichés).
- **Tests** : `BluetoothCompanionUiTest` (le Bluetooth simulé de Robolectric), `DeviceRotationUiTest`.
