# Instructions pour Claude Code — Smart RC Car

Fichier à la racine du dépôt. Claude Code le lit à chaque session.

## Le projet

Voiture radiocommandée pilotée depuis un téléphone, avec vidéo en direct.
Projet étudiant, trois personnes, soutenance à la fin.

```
contract/     format des messages, commun aux trois — SOURCE DE VÉRITÉ
  smartrccar/v1/rc.proto  LA définition des messages, rien ne se réécrit à la main
  protocol.py     enveloppe, bornes, implémentation de référence
  vectors.json        messages encodés servant de test aux trois langages
  CONTRAT.md          la spécification écrite
daemon/       Python 3.11 + uv, tourne sur le Raspberry Pi dans la voiture
gateway/      Kotlin + Spring Boot 4.1, Java 21, Gradle — serveur d'appairage
controller/   Android natif, Kotlin + Compose — l'application du pilote
  app/src/main/kotlin/.../domain/    règles pures, testables sur la JVM
  app/src/main/kotlin/.../adapters/  sockets, manette, vidéo
simulator/    le banc d'essai : role du telephone, console web, rejeu
scripts/      les points d'entree, un fichier par commande
tests/        selftest et verification des couches
docs/         cadre, jalons, notes
```

## Règles à ne pas enfreindre

1. **Ne jamais modifier `rc.proto` sans le demander d'abord.** Il est partagé
   par les trois projets. Si un changement paraît nécessaire, s'arrêter et
   l'expliquer.

1 bis. **Le code généré ne se modifie jamais à la main.** Les classes de
   messages viennent de `rc.proto` — Wire côté Kotlin, `protoc` côté Python.
   Écrire un encodeur à la main est une erreur, même « juste pour tester ».

2. **Tout doit tourner sans matériel.** `daemon/` a deux pilotes matériels :
   simulé (par défaut) et réel, choisis par `RC_DRIVER=sim|pigpio`. Ne jamais
   écrire de code qui suppose la présence d'un GPIO.

3. **Les règles de sécurité sont vérifiées par des tests, pas par des
   commentaires.** Toute modification de `daemon/` doit laisser passer
   `tests/selftest.py`.

4. **Dans `controller/`, le `domain/` ne connaît pas Android.** Protocole,
   état du pilotage, santé de la liaison : du Kotlin pur, testé en tests
   unitaires JVM, sans émulateur. Sockets, manette et vidéo vivent dans
   `adapters/`. C'est la frontière à respecter.

5. **Le banc d'essai reste utilisable en permanence.** Toute évolution du
   protocole ou de la télémétrie doit rester visible dans la console du banc d'essai.
   Un canal qu'on ne peut pas observer est un canal qu'on ne peut pas
   déboguer.

6. **Le serveur ne voit passer ni commande de pilotage ni image.** Il fait
   l'appairage, sert de facteur pour la négociation vidéo, et se tait.

7. **Pas de dépendance ajoutée sans raison expliquée.** Trois personnes
   doivent pouvoir installer le projet sur trois machines.

## Style

- **Tout ce qui est dans un fichier de code s'écrit en anglais** : noms de
  variables, de fonctions, de classes, de fichiers, commentaires, docstrings,
  messages d'erreur, textes de log, messages de commit. Aucune exception.
- Les documents dans `docs/` et les `README.md` restent en français.
- Les textes affichés à l'utilisateur dans l'application sont en français,
  mais passent par les fichiers de ressources — jamais écrits en dur.
- Commentaires rares. Quand il y en a un, il explique **pourquoi**, pas quoi.
- Messages d'erreur lisibles par un étudiant fatigué à 23 h.

## Typage

Le typage n'est pas décoratif ici : une valeur qui sort de ses bornes fait
partir une voiture dans un mur.

- **Un décodage renvoie un objet typé, jamais un dictionnaire ni une `Map`.**
  Côté Python, des `@dataclass(frozen=True)`. Côté Kotlin, des `data class`.
- **Les valeurs contraintes sont vérifiées à la construction, pas à
  l'utilisation.** Un `ControlPacket` qui existe est un paquet valide. Le
  reste du code n'a plus à se demander si la direction tient dans ses bornes.
- **Les ensembles fermés sont des énumérations.** L'état de la voiture est un
  `CarState`, pas un entier. Les drapeaux sont des `IntFlag` / des `enum`, pas
  des masques bricolés à la main.
- **Aucun type nullable par confort.** En Kotlin, pas de `!!`, pas de
  `lateinit` en dehors des cas imposés par Android. Une valeur absente est un
  cas à traiter, pas un plantage à retarder.
- **Python entièrement annoté**, et `mypy --strict` doit passer.
- **Kotlin en mode API explicite** (`explicitApi()` dans le build du module
  `shared`) : la visibilité et les types de retour publics sont écrits.

## Architecture — cœur pur et adaptateurs

Détail complet dans `docs/DT-002-architecture.md`. En résumé :

Chaque projet a un **cœur** (`domain/`) qui contient les règles — format des
messages, machine à états du pilotage, sécurité, sessions — et qui ne fait
**aucune entrée-sortie**. Pas de socket, pas de GPIO, pas de Spring, pas
d'Android. Il communique par des **ports** (interfaces écrites en termes
métier), implémentés par des **adaptateurs** interchangeables.

La dépendance va toujours de l'extérieur vers l'intérieur. Le cœur ne connaît
personne.

**La liste des ports est fermée** et figure dans DT-002. Une interface n'est
créée que si elle a déjà deux implémentations réelles, ou si la deuxième est
nommée et datée dans un jalon. Tout le reste s'écrit droit. Le câblage se fait
à un seul endroit par projet et se lit de haut en bas : `app.py` pour le
daemon, `GatewayWiring.kt` pour le serveur, `di/AdapterModule.kt` pour
l'application. Aucune découverte automatique d'implémentations, aucun
`@Provides` dispersé : un port, une ligne.

Deux règles qui découlent de tout ça :

- **Les règles de sécurité sont une fonction pure** : un état, une dernière
  commande, une heure, et elle rend des consignes. C'est ce qui permet à
  `selftest.py` de tester un délai de 300 ms avec une horloge factice, en
  quelques millisecondes, sans attendre et sans matériel.
- **Un test vérifie que le cœur reste propre** : aucun import de `socket`,
  `pigpio`, `org.springframework`, Android ou Ktor dans un dossier `domain/`.
  Ce test est bête et c'est le seul qui empêche l'architecture de se dissoudre
  sous la pression de la fin de projet.

## Évolutivité du format des messages

Les messages sont définis dans `contract/smartrccar/v1/rc.proto`. Deux niveaux d'extension :

- **Ajouter un champ** : numéro libre suivant, et il doit rester correct quand
  il est absent, puisqu'un ancien équipement ne l'enverra pas. Les numéros de
  champ sont définitifs — jamais réutilisés, jamais renumérotés. Pour retirer
  un champ, le marquer `reserved`.
- **Casser la compatibilité** : incrémenter `version` dans l'enveloppe et
  garder le décodeur de l'ancienne. Un récepteur jette ce qu'il ne connaît pas.

Voir `docs/DT-003-protobuf.md`.

## Vérifications avant de rendre la main

Tout passe par le `Makefile` à la racine ; `make` seul liste les cibles.

```bash
make contract     # protocole + vecteurs
make daemon       # la voiture, mode simulé
make selftest     # règles de sécurité, et le cœur n'importe rien du dehors
make test         # gateway + controller
make typecheck    # mypy --strict daemon contract
make check        # tout ce qui précède
```

Si une de ces commandes échoue, le dire clairement plutôt que de continuer.

## Ménage encore à faire

- `controller/` doit être un projet Android classique. S'il contient encore
  les modules `shared` et `iosApp` du gabarit multiplateforme, le régénérer
  depuis Android Studio plutôt que le démonter (voir DT-004).
- `local.properties` et `gateway.iml` ne doivent pas être suivis par git.

## Ce qui compte pour la note

Une démonstration qui marche le jour J. Entre élégant et démontrable, prendre
démontrable et écrire une ligne dans `docs/` pour expliquer le compromis.
