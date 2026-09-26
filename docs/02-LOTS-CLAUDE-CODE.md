# Les demandes à faire à Claude Code

Un lot = une session. On ne lance pas le suivant tant que le précédent n'est
pas vérifié. Copier le texte tel quel.

Les trois projets sont déjà initialisés : `daemon/` (Python + uv),
`gateway/` (Kotlin + Spring Boot), `controller/` (Android natif, Kotlin +
Compose).

---

## Lot 0 — Le contrat et le ménage

> Le dépôt contient déjà `daemon/`, `gateway/` et `controller/`, tous les
> trois générés depuis leur gabarit.
>
> 1. Crée `contract/` et déplaces-y `rc.proto`, `protocol.py`,
>    `vectors.json` et la spécification `CONTRAT.md`. Vérifie que
>    `PYTHONPATH=contract python contract/protocol.py` passe.
> 1 bis. Branche la génération de code : `protoc` côté Python (dépendance
>    `grpcio-tools` dans `daemon/`), et le greffon Gradle Square Wire dans
>    `gateway/` et dans le module `shared` de `controller/`, tous deux
>    pointant vers `contract/rc.proto`. Le code généré est ignoré par git.
> 2. Crée `tools/` et `docs/` (vides pour l'instant, avec un `.gitkeep`).
>    Déplace les documents de cadrage dans `docs/`.
> 3. `controller/` doit être un projet Android classique, pas du Kotlin
>    Multiplatform (voir `docs/DT-004-android-natif.md`). Si le dossier
>    contient encore les modules `shared` et `iosApp`, dis-le-moi : il vaut
>    mieux régénérer un projet Android vide depuis Android Studio, en gardant
>    le paquet `mbds.smartrccar.controller`, que démonter les greffons
>    multiplateformes un par un. Aucun code utile n'est perdu.
> 4. Écris un `.gitignore` racine couvrant Python/uv, Gradle, Android et les
>    fichiers d'IDE. `local.properties` et `gateway.iml` doivent en faire
>    partie — retire-les du suivi git s'ils y sont déjà.
> 5. Réécris le `README.md` racine : ce qu'est le projet, les trois dossiers
>    en une phrase chacun, et les commandes pour lancer chaque partie.

**Fini quand** : `git status` est propre, le script du protocole passe, et
les trois projets compilent encore.

---

## Lot 1 — Le programme de la voiture, en simulation

> Écris le programme embarqué dans `daemon/`, Python 3.11, géré par uv, en
> respectant l'architecture de `docs/DT-002-architecture.md`.
>
> **`daemon/domain/` — aucune entrée-sortie, aucun import de `socket`, `time`
> ou `pigpio` :**
> - le protocole n'est pas recopié : `contract` est un paquet installé, le
>   domaine fait `from contract.protocol import ...`. Les classes de messages
>   viennent de `rc.proto` par génération, jamais réécrites.
> - `state.py` : l'état de conduite et les consignes, en types figés.
> - `safety.py` : **une fonction pure** qui reçoit l'état courant, la dernière
>   commande valide, l'instant présent et la tension batterie, et rend les
>   consignes à appliquer. Toutes les règles de la section 6 du contrat sont
>   ici, et nulle part ailleurs.
> - `controller.py` : la machine à états qui enchaîne ces décisions.
>
> **`daemon/ports.py`** : les cinq interfaces `HardwareDriver`,
> `CommandSource`, `TelemetrySink`, `VideoSource`, `Clock`. Pas une de plus.
>
> **`daemon/adapters/`** :
> - `sim_driver.py` : fait varier vitesse et batterie de façon crédible, la
>   batterie descend plus vite quand on accélère.
> - `pigpio_driver.py` : squelette, erreur claire si `pigpio` est absent.
> - `udp_command_source.py`, `udp_telemetry_sink.py` : sockets, ports 9000
>   et 9001.
> - `system_clock.py` et `fake_clock.py` : la seconde sert aux tests.
>
> **`daemon/app.py`** : le câblage, en clair, à un seul endroit. Choix du
> pilote par `RC_DRIVER`. `__main__.py` appelle `app.py`.
>
> **`daemon/config.py`** : les réglages, typés, surchargeables par variables
> d'environnement.
>
> **Dans `tools/`** :
> - `pilot.py` : pilote clavier parlant le même protocole que l'application.
> - `selftest.py` : teste `safety.py` avec l'horloge factice — donc sans
>   attendre 300 ms réelles et sans réseau — puis fait une passe de bout en
>   bout sur le pilote simulé.
> - `check_layers.py` : échoue si `domain/` importe quoi que ce soit du monde
>   extérieur.
>
> Déclare les dépendances dans `daemon/pyproject.toml`. Lance `selftest.py` et
> corrige jusqu'à ce que tout passe.

**Fini quand** : dans deux terminaux, le daemon et le pilote clavier
permettent de « conduire », `selftest.py` est tout vert, et couper le pilote
fait passer la voiture en sécurité.

---

## Lot 1 bis — Le banc d'essai et le rejeu

> Voir `docs/DT-005-banc-essai.md`. C'est l'outillage qui va servir tous les
> jours, il passe avant le serveur et l'application.
>
> **`tools/devstack.py`** : une seule commande qui lance le gateway, le daemon
> simulé, et une console web sur `localhost:8000`. La console affiche en
> direct la télémétrie complète, l'état de la machine à états, les paquets par
> seconde dans les deux sens, le compteur de rejets, et la latence entre une
> commande envoyée et son écho en télémétrie. Elle permet aussi de conduire au
> clavier. Pas de framework lourd : un serveur HTTP simple et une page qui
> reçoit les données par WebSocket suffisent.
>
> **`tools/record.py`** : écrit tous les paquets horodatés d'une session dans
> un fichier, dans les deux sens.
>
> **`tools/replay.py`** : rejoue un enregistrement à la vitesse d'origine,
> vers le daemon ou vers l'application. Une option permet de rejouer plus vite.
>
> Ajoute aussi les deux règles de conduite dans `daemon/domain/safety.py`,
> puisqu'elles sont maintenant au contrat : la décroissance du failsafe entre
> 150 et 300 ms, et le bridage de la direction selon la vitesse jusqu'à 40 %
> du débattement à pleine vitesse. Couvre les deux dans `tools/selftest.py`,
> avec l'horloge factice.

**Fini quand** : on conduit la voiture simulée depuis un navigateur, on
enregistre une session, et on la rejoue à l'identique. `selftest.py` couvre la
décroissance et le bridage.

---

## Lot 2 — Le serveur Gateway

> Complète le serveur dans `gateway/`, Kotlin sur Spring Boot 4.1, Java 21,
> Gradle.
>
> Attention : Spring Boot 4 n'est pas Spring Boot 3. Jackson 3 est la
> bibliothèque par défaut, le socle est JakartaEE 11. Ne reprends pas
> d'exemples écrits pour la 3.x.
>
> Structure imposée, voir `docs/DT-002-architecture.md` :
> - `domain/` : `Session`, `PairingCode`, `Car`, et les règles. **Aucun import
>   `org.springframework` ici.** Ce paquet doit se tester sans démarrer Spring.
> - `ports/` : `CarRegistry`, `SessionStore`, `SignalingChannel`, `Clock`.
> - `adapters/rest/`, `adapters/ws/`, `adapters/memory/`.
> - `config/` : le câblage Spring, à un seul endroit.
>
> Implémente exactement l'API de la section 7 du contrat. Le stockage mémoire
> est un adaptateur derrière `SessionStore`, pour qu'une base puisse le
> remplacer sans toucher aux règles. Sois particulièrement rigoureux sur les
> règles de session : un code d'appairage sert une seule fois, une voiture n'a
> qu'une session active, et un pilote qui revient récupère la sienne au lieu
> d'en créer une nouvelle.
>
> Les tests des règles utilisent une horloge factice et ne démarrent pas
> Spring. Seuls les tests des adaptateurs REST et WebSocket le font.
>
> WebSocket `/ws/signaling` : relaie les messages entre les deux membres d'une
> session sans les interpréter.
>
> Une tâche périodique marque hors ligne les voitures silencieuses depuis
> 15 secondes et ferme leurs sessions.
>
> Tests : appairage nominal, code expiré, code réutilisé, double appairage sur
> la même voiture, voiture hors ligne.

**Fini quand** : `./gradlew test` passe, et un scénario complet marche à la
main avec `curl`.

---

## Lot 3 — L'application du pilote

> Complète `controller/`, application **Android native** : Kotlin, Jetpack
> Compose, Android 8 minimum. Pas de Kotlin Multiplatform.
>
> Structure, voir `docs/DT-002-architecture.md` :
>
> **`domain/`** — Kotlin pur, aucun import Android, testable en tests
> unitaires JVM :
> - `Envelope.kt` : l'enveloppe (version, type, longueur, CRC-16) autour des
>   classes générées par Wire depuis `contract/rc.proto`. N'écris aucun
>   encodeur à la main.
> - `ControlState.kt` : l'état du pilotage et l'état reçu de la voiture.
> - `LinkHealth.kt` : la liaison est-elle vivante, combien de paquets rejetés.
>
> **`ports/`** : `ControlTransport`, `TelemetrySource`, `PairingApi`,
> `InputSource`, `Clock`. Pas une de plus.
>
> **`adapters/`** : transport UDP, réception de télémétrie, client d'appairage
> Ktor, entrée tactile, entrée manette, et des doubles de test pour chaque
> port.
>
> **`ui/`** : les écrans Compose. **`di/`** : le câblage, à un seul endroit.
>
> Points de comportement :
> - `ControlSender` émet 30 fois par seconde dans une coroutine **découplée**
>   des événements d'entrée. La boucle envoie toujours le dernier état connu,
>   même si rien ne bouge.
> - Écran de pilotage verrouillé en paysage : direction à gauche, accélération
>   à droite, zone vidéo au centre (un rectangle gris pour l'instant),
>   indicateurs par-dessus — vitesse, batterie, signal, état, paquets rejetés.
> - Un bouton d'arrêt d'urgence visible et atteignable au pouce.
> - **Support manette Bluetooth** : Android livre les événements de manette
>   sans rien installer. Gâchettes pour l'accélération, stick gauche pour la
>   direction, un bouton pour l'arrêt d'urgence. Une manette branchée prend le
>   dessus sur l'écran tactile, et l'interface l'indique.
> - Si la télémétrie s'arrête plus d'une seconde, l'écran doit le montrer
>   franchement. Le pilote doit savoir qu'il ne pilote plus rien.
>
> **`ProtocolTest.kt`** en premier : décode chaque `hex` de
> `contract/vectors.json` et compare aux `fields`, vérifie l'aller-retour,
> vérifie qu'un octet corrompu et qu'un paquet tronqué sont rejetés. Ne fais
> pas échouer le test sur une différence d'octets à l'encodage : protobuf ne
> garantit pas des sorties identiques entre bibliothèques.

**Fini quand** : `./gradlew testDebugUnitTest` passe sans émulateur, et
l'application pilote le daemon simulé lancé par le banc d'essai, à la manette
comme au doigt.

---

## Lot 4 — La vidéo

> Ajoute le flux vidéo, avec les deux chemins.
>
> D'abord le repli, parce qu'il marche vite : côté `daemon/`, un serveur MJPEG
> sur le port 8081 diffusant une mire animée en mode simulé, la caméra via
> `picamera2` en mode réel. Côté application, une WebView qui l'affiche.
>
> Ensuite WebRTC : côté Pi avec `aiortc`, côté Android avec la bibliothèque
> WebRTC, négociation par le WebSocket du serveur. Un réglage choisit le
> chemin, et si WebRTC n'aboutit pas en 5 secondes, bascule automatique sur
> MJPEG.

**Fini quand** : la mire s'affiche dans l'application, puis la vraie caméra
sur le Pi.

---

## Lot 5 — Le matériel

> Complète `PigpioDriver` : commande du servomoteur de direction et de l'ESC
> en PWM, lecture du capteur de vitesse par interruption, lecture de la
> tension batterie.
>
> Ajoute `tools/calibrate.py` : trouve les largeurs d'impulsion du centre et
> des butées de direction, et le point neutre de l'ESC, puis les écrit dans
> un fichier de configuration. Sans cet outil, le réglage se fait au
> tâtonnement et la direction reste de travers.
>
> Ajoute `docs/montage.md` : brochage, alimentation, ordre d'allumage, et le
> rappel de mettre la voiture sur cale avant tout essai.

**Fini quand** : la voiture roule, sur cale d'abord, au sol ensuite.

---

## Conseils d'usage

**Une session, un lot.** Claude Code travaille mieux sur un objectif net que
sur « code tout le projet ».

**Toujours demander la vérification.** Ajoute en fin de demande : « lance les
tests et montre-moi la sortie ». Du code non exécuté n'est pas du code fini.

**Quand ça part de travers, reviens en arrière.** `git reset --hard` et une
demande mieux formulée coûtent moins cher que trois corrections empilées.

**Un commit après chaque lot validé.** C'est aussi la trace du travail pour
le rapport.
