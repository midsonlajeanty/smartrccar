# DT-002 — Architecture en cœur pur et adaptateurs

Statut : **retenue**
Date : septembre 2026
Concerne : les trois projets

---

## L'objectif

Le projet doit rester exploitable au-delà du rendu : servir de base à une
vraie flotte, changer de châssis, changer de transport, changer de stockage,
sans être réécrit.

## Le principe

Chaque projet est coupé en trois cercles.

**Le cœur** contient les règles : le format des messages, la machine à états
du pilotage, les règles de sécurité, les règles de session. Il ne connaît ni
socket, ni GPIO, ni Spring, ni Android. Il ne fait aucune entrée-sortie.

**Les ports** sont les interfaces par lesquelles le cœur parle au monde. Ils
sont écrits en termes métier : « fournir une commande », « appliquer des
consignes », « donner l'heure ». Jamais en termes techniques.

**Les adaptateurs** implémentent les ports avec la technologie du moment :
UDP, pigpio, Spring, une carte mémoire, Ktor.

La dépendance va toujours de l'extérieur vers l'intérieur. Le cœur ne connaît
personne.

## Ce que ça donne concrètement

Le bénéfice le plus immédiat n'est pas la réutilisation lointaine, c'est le
test. Les règles de sécurité deviennent une fonction pure : on lui donne un
état, une dernière commande reçue et une heure, elle rend des consignes. Le
test de sécurité s'exécute avec une horloge factice, en quelques
millisecondes, sans attendre 300 ms réelles et sans matériel.

Le bénéfice lointain suit tout seul : changer de moteur, c'est un nouvel
adaptateur ; passer du stockage mémoire à une base, c'est un nouvel
adaptateur ; porter le pilote sur iOS, c'est un nouvel adaptateur.

## Les ports, liste fermée

**`daemon/` — le logiciel de la voiture**

| Port | Rôle | Implémentations |
|---|---|---|
| `HardwareDriver` | applique direction et accélération, lit vitesse et batterie | simulé, pigpio |
| `CommandSource` | fournit les commandes reçues | UDP, rejeu de fichier (tests) |
| `TelemetrySink` | publie la télémétrie | UDP, journal |
| `VideoSource` | fournit le flux d'images | mire, caméra |
| `Clock` | donne l'heure | système, factice |

**`gateway/` — le serveur**

| Port | Rôle | Implémentations |
|---|---|---|
| `CarRegistry` | enregistre et retrouve les voitures | mémoire, plus tard une base |
| `SessionStore` | conserve les sessions | mémoire, plus tard une base |
| `SignalingChannel` | transmet les messages entre les deux pairs | WebSocket |
| `Clock` | expiration des codes et des sessions | système, factice |

**`controller/` — l'application du pilote**

| Port | Rôle | Implémentations |
|---|---|---|
| `ControlTransport` | envoie les commandes | UDP, factice (tests) |
| `TelemetrySource` | reçoit la télémétrie | UDP, rejeu de session, factice |
| `PairingApi` | parle au serveur | HTTP, factice |
| `InputSource` | fournit les consignes du pilote | écran tactile, manette |
| `Clock` | détecte la perte de télémétrie | système, factice |

L'abandon du Kotlin Multiplatform (voir DT-004) n'a supprimé aucun port : la
deuxième implémentation n'est plus iOS, c'est le rejeu de session et les
doubles de test. Les ports servent maintenant surtout à tester l'application
sans émulateur ni voiture.

## La règle qui empêche les dérives

**Une interface n'est créée que si l'une de ces deux conditions est vraie :**

1. elle a déjà **deux implémentations réelles** aujourd'hui ;
2. la deuxième implémentation est **nommée et datée** dans un jalon du projet.

Tout ce qui ne remplit ni l'une ni l'autre s'écrit droit, en dur, dans le
cœur. Ajouter un port à cette liste est une décision d'équipe, notée ici.

Aucune usine à objets, aucun système de greffons, aucun mécanisme de
découverte automatique. Le câblage se fait à un seul endroit par projet, et il
se lit de haut en bas.

### Amendement de septembre 2026 — Hilt dans `controller/`

La version d'origine de ce paragraphe disait « à la main » et écartait donc
Hilt. `controller/` l'utilise désormais. Ce qui a changé la décision :

- **C'est un projet noté.** Un jury Android attend Dagger Hilt, et savoir s'en
  servir fait partie de ce qui est évalué. L'élégance d'un conteneur écrit à
  la main ne rapporte rien à la soutenance.
- **Le coût s'est révélé faible** : quatre lignes de configuration Gradle, un
  module de liaisons, et `hiltViewModel()` dans les écrans.
- **La règle de fond survit.** Ce que ce document voulait éviter, c'est un
  câblage dispersé et impossible à suivre. `di/AdapterModule.kt` reste
  l'unique endroit où un port est relié à un adaptateur, une ligne par port,
  lisible d'un bout à l'autre. Hilt transporte ce câblage jusqu'aux écrans, il
  ne le remplace pas.

Ce qui reste interdit, et qui était la vraie cible de la règle : découvrir des
implémentations automatiquement, empiler des modules par convention de nom, ou
disperser des `@Provides` dans dix fichiers. Un port, une ligne, un fichier.

`daemon/` et `gateway/` gardent leur câblage manuel : `app.py` et
`GatewayWiring.kt` font quinze lignes chacun et n'ont rien à y gagner.

## Arborescence

```
daemon/
  domain/        protocole, machine à états, règles de sécurité — sans I/O
  ports.py       les cinq interfaces
  adapters/      sim_driver, pigpio_driver, udp_source, udp_sink, mjpeg, clock
  app.py         le câblage
  __main__.py

gateway/src/main/kotlin/.../gateway/
  domain/        Session, PairingCode, règles — sans aucun import Spring
  ports/         les quatre interfaces
  adapters/      rest/, ws/, memory/
  config/        le câblage Spring

controller/app/src/main/kotlin/.../controller/
  domain/        protocole, état du pilotage, santé de la liaison
  ports/         les cinq interfaces
  adapters/      transport UDP, télémétrie, appairage HTTP, manette, vidéo
  ui/            theme/ components/ driving/ pairing/ — Compose et ViewModels
  di/            AdapterModule, le câblage Hilt
```

**Sur `PairingApi`.** Ce document nommait Ktor, choix fait quand le module
`shared` visait aussi iOS. DT-004 ayant retiré cette cible, l'adaptateur est
écrit avec `HttpURLConnection` et `org.json`, tous deux fournis par Android :
deux points d'API ne justifiaient pas quatre artefacts de plus. Le port n'a pas
bougé, donc y revenir reste une deuxième implémentation à écrire, rien de plus.

**Sur les ViewModels.** Ce sont des adaptateurs comme les autres : ils
dépendent des ports et ne connaissent aucun socket. Ce qu'ils apportent est
une durée de vie qui survit à une rotation et meurt avec l'écran.

## La vérification qui tient tout

Un test qui échoue si le cœur importe quelque chose du monde extérieur.

- `daemon/` : aucun `import socket`, `import pigpio` ou `import time` dans
  `domain/`.
- `gateway/` : aucun import `org.springframework` dans `domain/`.
- `controller/` : aucun import Android ou Ktor dans `domain/`.

Ce test est bête à écrire et c'est le seul qui empêche l'architecture de se
dissoudre au bout de trois semaines de pression.
