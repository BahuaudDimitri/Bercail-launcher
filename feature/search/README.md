# :feature:search

La recherche de Bercail : la liste qui remplit le tiroir quand on touche la barre « Chercher ».

- **Expose** : `SearchRoute` et `SearchList` (la liste : toutes les apps de A à Z avec l'alphabet, ou les résultats par famille), `SearchViewModel`, `AppIcons` (les vraies icônes des apps, en couleurs, demandées pour les lignes affichées, dessinées une fois et gardées).
- **Ne doit pas** : connaître l'accueil (c'est l'app qui glisse cette liste dans le tiroir), ni une vraie source : il ne voit que les interfaces du domaine. Les règles de recherche sont dans `:core:domain`.
- **Ouverture des apps** : une app touchée dans la liste s'ouvre depuis sa ligne, qui s'agrandit jusqu'à remplir l'écran (sa place sur l'écran est demandée au design system au toucher, `opensFrom`) ; Entrée ouvre la meilleure app sans rien toucher, donc comme Android l'ouvre.
- **Batterie** : apps, gens, maison et agenda ne sont écoutés que lorsque la recherche est ouverte ; la dernière liste connue est gardée pour s'afficher tout de suite la fois suivante.
- **Fermer en tirant** : dans le verre du bandeau (`BcBand`, qui porte le geste), la liste tirée vers le bas une fois en haut, ou quand rien ne défile, ferme la recherche comme sa flèche (champ vidé) ; plus bas, elle défile d'abord.
- **Tests** : `SearchViewModelTest`, `SearchListUiTest`, `SearchPullUiTest` (tirer la recherche vers le bas), `SearchScreenshotTest`, `SearchScreenSizesUiTest` (la liste et l'alphabet sur cinq tailles d'écran, du Pixel 9 au 320 × 640).
- **Messages** : à partir de trois lettres, et une fois la frappe en pause, la messagerie est interrogée sur les messages qui contiennent ce qui est tapé ; les cinq plus récents s'affichent sous « Messages », chacun sous le nom de sa conversation, et l'ouvrent d'un toucher.
