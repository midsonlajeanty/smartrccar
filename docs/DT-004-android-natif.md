# DT-004 — Application Android native, sans Kotlin Multiplatform

Statut : **retenue**
Date : septembre 2026
Concerne : `controller/`

---

## La décision

`controller/` devient un projet Android classique : un module `app`, Kotlin,
Jetpack Compose. Le module `shared`, le module `iosApp` et les greffons
multiplateformes sont retirés.

## Pourquoi

Le KMP avait été pris pour deux raisons. La première était iOS, qui n'a jamais
été promis et ne sera pas livré. La seconde était de tester la logique du
protocole sans émulateur — mais un projet Android ordinaire fait exactement la
même chose avec des tests unitaires JVM, sans aucune configuration
particulière.

Il restait donc un surcoût de structure pour un bénéfice devenu nul.

Le budget ainsi libéré va au banc d'essai et au rejeu de sessions (DT-005),
qui améliorent le quotidien de toute l'équipe plutôt qu'une plateforme que
personne n'utilisera.

## Ce que ça simplifie

Les bibliothèques Java redeviennent disponibles partout : `java.net` pour les
sockets, Wire en version JVM pour protobuf, sans passer par des interfaces
`expect`/`actual`. Un seul jeu de sources, une configuration Gradle standard,
et tous les exemples Android trouvés en ligne s'appliquent directement.

## Ce que ça ne change pas

La séparation `domain` / `ports` / `adapters` reste, mais sa justification
change. Ce n'est plus « pour pouvoir porter sur iOS », c'est « pour pouvoir
tester sans émulateur et rejouer des sessions enregistrées ». Chaque port
conserve donc bien deux implémentations réelles, conformément à la règle de
DT-002.

Un port a même été ajouté : `InputSource`, avec deux implémentations
concrètes — l'écran tactile et la manette Bluetooth.

## Comment procéder

Ne pas démonter le projet KMP existant morceau par morceau : les greffons
Gradle multiplateformes s'enlèvent mal. Régénérer un projet Android vide
depuis Android Studio, en conservant le même nom de paquet
(`mbds.smartrccar.controller`), et supprimer l'ancien dossier.

Aucun code utile n'est perdu : le gabarit KMP ne contenait que des fichiers
d'exemple.
