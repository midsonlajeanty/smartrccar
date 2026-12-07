# Smart RC Car

Voiture radiocommandée pilotée depuis un téléphone Android, avec vidéo en
direct. Les commandes et la télémétrie passent en UDP entre le téléphone et
la voiture ; un serveur d'appairage met les deux en relation puis se tait.

Projet étudiant MBDS, trois personnes.

## Les dossiers

- **`contract/`** — la définition des messages (`rc.proto`), l'enveloppe de
  transport et les règles que protobuf ne sait pas exprimer (`CONTRAT.md`,
  `protocol.py`, `vectors.json`). Source de vérité des trois projets.
- **`daemon/`** — le logiciel embarqué de la voiture, Python + uv, qui tourne
  sur le Raspberry Pi et sait fonctionner sans matériel (`RC_DRIVER=sim`).
- **`gateway/`** — le serveur d'appairage, Kotlin + Spring Boot : il donne un
  code à la voiture, l'adresse au téléphone, relaie la négociation vidéo, et
  ne voit passer ni commande de pilotage ni image.
- **`controller/`** — l'application du pilote, Android natif, Kotlin + Compose.
- **`simulator/`** — le banc d'essai : le rôle du téléphone, la console web
  (projet Vite en TypeScript) et le rejeu de sessions.
- **`scripts/`** — un fichier par commande, sans logique métier.
- **`tests/`** — les règles de sécurité et la vérification des couches.

Le Python du projet tient dans un seul `pyproject.toml`, à la racine.
`contract/` et `daemon/` sont deux paquets posés là où ils sont : pas de
niveau `src/`, pas de dossier qui répète le nom du projet. `make setup` crée
un unique `.venv` à la racine et installe le tout en mode éditable, donc
`contract.protocol`, le `rc_pb2` généré et `daemon` se résolvent partout,
y compris dans l'éditeur. Il suffit de lui désigner `.venv/bin/python` comme
interpréteur.

## Le code généré

Les classes de messages sont **générées** depuis `contract/smartrccar/v1/rc.proto` et ne
sont jamais écrites ni modifiées à la main. Elles sont ignorées par git.

```bash
make proto        # Python -> contract/rc_pb2.py + .pyi
```

Côté Kotlin, le greffon Square Wire lit `contract/smartrccar/v1/rc.proto` et génère les
classes à chaque build de `gateway/` et de `controller/` : rien à lancer.

## Lancer chaque partie

`make` seul liste toutes les cibles.

```bash
make contract     # vérifie l'enveloppe et les bornes, réécrit vectors.json
make daemon       # la voiture, en mode simulé, sans aucun matériel
make pilot        # pilote clavier, dans un second terminal
make gateway      # le serveur d'appairage, sur le port 8080
make controller   # l'application du pilote, sur un appareil branché
```

Le plus simple pour travailler est le banc d'essai :

```bash
make devstack                             # voiture + serveur + console web
make devstack ARGS="--record s.jsonl"     # en enregistrant la session
make replay ARGS="s.jsonl --speed 4"      # rejouer, quatre fois plus vite
```

La console est un projet Vite en TypeScript, dans `simulator/web`. Son
`dist/` est versionné pour que le banc démarre sans bun ; `make console` le
reconstruit après une modification de la page.

`make devstack` ouvre `http://localhost:8000` : télémétrie complète, état,
paquets par seconde dans les deux sens, rejets, latence, et conduite au
clavier. Flèches ou ZQSD pour rouler, espace pour l'arrêt d'urgence, `n` pour
revenir au neutre. Couper les commandes fait passer la voiture en sécurité au
bout de 300 ms.

`make daemon` d'un côté et `make pilot` de l'autre font la même chose dans
deux terminaux, sans navigateur.

## Vérifications

```bash
make check        # tout : contrat, lint, typage, sécurité, tests Kotlin
```

Les cibles séparées : `make selftest` (les règles de sécurité, avec une
horloge factice, donc instantané), `make layers` (le cœur n'importe rien du
dehors), `make lint`, `make format`, `make typecheck`, `make test-gateway`,
`make test-controller`. `make clean` retire le code généré et les dossiers de
build.

`controller/local.properties` est propre à chaque machine : Android Studio le
recrée, il n'est pas suivi par git.

## L'intégration continue

Chaque poussée et chaque pull request déclenchent quatre chantiers en
parallèle : le contrat et le daemon (ruff, `mypy --strict`, les quinze
contrôles de sécurité), les tests du serveur d'appairage, les tests JVM de
l'application, et la console du banc d'essai. Ce dernier chantier reconstruit
`simulator/web/dist` et échoue si le résultat diffère de ce qui est versionné,
puisque c'est ce `dist` qui permet de démarrer le banc sans bun.

`security.yml` fait tourner CodeQL sur les quatre langages du dépôt et relit
les dépendances des pull requests. Il repasse tout seul le lundi matin, pour
attraper les alertes publiées entre deux séances.

Les versions viennent de release-please, qui lit les messages de commit : il
ouvre une pull request de version, et à sa fusion il pose le tag, écrit le
`CHANGELOG.md` et attache le jar du serveur et l'APK de l'application. Sa
configuration est dans `release/`.

Les crochets git sont gérés par lefthook :

```bash
make hooks        # une fois par machine, après avoir installé lefthook
```

Avant un commit ils passent ruff sur les fichiers Python indexés et actionlint
sur les workflows, ils refusent un message de commit qui ne suit pas la
convention, et avant une poussée ils rejouent `make selftest`.

## Le monde virtuel

La voiture simulée n'a pas qu'une vitesse : elle a une position. Un modèle
bicyclette lui donne un cap et une trajectoire, et deux choses en découlent :

- **Sa caméra filme ce monde.** Un sol quadrillé, un couloir de portes, une
  ligne de départ. Ce n'est pas une décoration : c'est ce qui permet de voir,
  sur le téléphone, que le braquage demandé est bien celui que la voiture a
  pris. La mire reste disponible avec `RC_TEST_PATTERN=1` quand c'est l'image
  elle-même qu'on soupçonne.
- **Elle publie sa position** sur `http://<voiture>:8081/world`, un flux SSE.
  La position n'est pas dans `rc.proto` et n'y sera pas : une voiture réelle
  ne sait pas où elle est, et le contrat est partagé par les trois projets.

La console montre tout le système sur une seule page : la voiture qui se
publie avec son code et son QR code, la piste vue de dessus avec la ligne
parcourue, l'image de sa caméra, la télémétrie et la manette.

```bash
make devstack
open http://127.0.0.1:8000
```

Le QR code porte l'adresse du serveur d'appairage **et** le code courant. Le
scanner, c'est dire au téléphone où chercher et avec quel code, en un geste :
plus besoin de reconstruire l'application pour changer de serveur.

Deux réglages côté serveur d'appairage, par variables d'environnement :

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `RC_PUBLIC_URL` | déduite de la requête | l'adresse que le téléphone doit appeler |
| `RC_PAIRING_SCHEME` | `smartrccar` | `smartrccar` pour un lien qui marche hors ligne, `https` pour un lien qu'un scanner générique ouvre sans broncher |

Derrière un proxy, `RC_PUBLIC_URL` n'est pas facultative : sans elle le serveur
se croit sur `http://localhost:8080` et le QR envoie le téléphone nulle part.

## La vidéo

La voiture diffuse en MJPEG sur `http://<voiture>:8081/stream`, le chemin de
repli de la section 8 du contrat. En mode simulé c'est une mire animée qui
porte un compteur de trames, une horloge et la position de la direction : une
image fixe ne dit pas si le flux est vivant, figé ou en boucle, et ce sont
exactement les trois pannes qu'on veut voir d'un coup d'œil.

```bash
open http://localhost:8081/stream     # dans un navigateur, sans l'application
```

Le chemin principal est **WebRTC** : la négociation passe par le WebSocket du
serveur, puis l'image va directement de la voiture au téléphone. Si aucune
image n'arrive en 5 secondes, l'application bascule seule sur MJPEG, sans
rien demander au pilote.

Réglages côté voiture : `RC_VIDEO_PORT` (zéro coupe la vidéo), `RC_VIDEO_FPS`,
`RC_SIGNALING_URL` (vide désactive WebRTC et ne laisse que le repli). Côté
application, `-Prc.video=mjpeg` à l'installation force le repli d'emblée.

## Piloter depuis un vrai téléphone

Le téléphone, la machine et la voiture doivent être sur le même réseau. Sur
un Wi-Fi d'école, l'isolation des clients bloque souvent tout : un partage de
connexion depuis le téléphone marche mieux.

```bash
cd gateway && ./gradlew bootRun       # le serveur d'appairage
make daemon                            # la voiture : elle s'annonce toute seule
```

La voiture s'enregistre auprès du serveur au démarrage, redemande un code
toutes les 60 secondes, et envoie un battement de cœur toutes les 5 secondes.
Elle **affiche son code dans son journal**, à la place de l'écran qu'elle
n'a pas encore :

```
rc.gateway ==================================
rc.gateway   pairing code   475912
rc.gateway   reachable at   192.168.1.165
rc.gateway ==================================
```

Reste à installer l'application en lui donnant l'adresse du serveur, puis à
taper ce code :

```bash
cd controller && ./gradlew installDebug -Prc.gatewayUrl=http://$(ipconfig getifaddr en0):8080
```

`SCANNER LE QR CODE` fait la même chose en un geste : le QR affiché par la
voiture donne à l'application l'adresse du serveur et le code. L'adresse est
mémorisée sur le téléphone, et se change aussi à la main en la touchant.
`-Prc.gatewayUrl` ne fixe que celle du premier lancement.

Si le serveur n'est pas là, la voiture le dit une fois et roule quand même :
l'appairage sert à se trouver, pas à conduire.

Réglages, par variables d'environnement : `RC_GATEWAY_URL` (vide pour ne pas
s'annoncer du tout), `RC_CAR_ID`, `RC_ADVERTISED_HOST` si la détection
automatique d'adresse se trompe.

## Piloter à la manette

L'application accepte n'importe quelle manette qu'Android reconnaît, sans
rien installer. Apparie-la en Bluetooth dans les réglages du téléphone, puis
lance l'application : dès qu'elle est détectée, l'écran devient un tableau de
bord et la pastille passe à `MANETTE`. Débranche-la, le tactile revient.

| Commande | Effet |
| --- | --- |
| Stick gauche | direction |
| Gâchettes L2 et R2 | marche arrière et accélération |
| L1 + R1 ensemble | arrêt d'urgence |
| Options | réarmer, gâchettes relâchées |
| Carré | klaxon |
| Triangle | phares |

Le code d'appairage se saisit aussi à la manette : la croix directionnelle ou
le stick gauche déplacent un anneau ambre sur le clavier que le pouce utilise,
Croix valide la touche visée, Rond efface la saisie. L'anneau n'apparaît qu'à
la première pression, pour ne pas encombrer l'écran d'un pilote qui tape au
doigt.

Les deux boutons d'épaule ensemble, c'est voulu : aucun des deux n'est
atteignable par accident quand les pouces sont sur les sticks.

Aucune manette ne place ses gâchettes sur les mêmes axes. Une DualSense les
donne sur `LTRIGGER` et `RTRIGGER` quand Android a son pilote, et sur `RX` et
`RY` quand il retombe sur du HID générique. L'application lit donc les axes
que la manette déclare et choisit la paire disponible, plutôt que d'en
supposer une. Si les gaz ne répondent pas, le journal dit ce qu'elle a trouvé :

```bash
adb logcat -s Gamepad
# Gamepad: adopted Wireless Controller, axes [LeftStickX, LeftStickY, ...],
#          throttle on ThrottleAxes(forward=RightTrigger, reverse=LeftTrigger)
```

## Héberger le banc

Deux conteneurs, un `compose.yml` à la racine, et deux fenêtres de
navigateur suffisent pour montrer le projet sans téléphone et sans matériel.

```bash
docker compose up --build
```

- `gateway` : le serveur d'appairage.
- `bench` : la voiture simulée, le rôle du téléphone et la console, ensemble.

Ils partagent un conteneur **exprès**. Les commandes de pilotage sont en UDP,
qu'aucun proxy HTTP ne transporte : garder la voiture et le banc côte à côte
fait que les datagrammes ne sortent jamais du conteneur, et le navigateur ne
parle que HTTP. La console relaie aussi l'image et la position de la voiture,
donc une seule adresse est à publier.

Le téléphone peut aussi piloter la voiture hébergée, à trois conditions :

- le port UDP 9000 du serveur est ouvert (pare-feu de l'hébergeur compris),
  et `compose.yml` le publie ;
- `RC_ADVERTISED_HOST` donne l'adresse IP publique du serveur. Un nom de
  domaine derrière le proxy Cloudflare ne convient pas : Cloudflare ne
  transporte pas l'UDP ;
- la voiture répond au port d'où viennent les commandes, ce qui laisse passer
  la télémétrie à travers la box du téléphone.

Le banc se tait tant que personne n'appuie sur une touche, pour laisser la
voiture au téléphone, et continue d'afficher la télémétrie grâce à
`RC_TELEMETRY_MIRROR`. La vidéo WebRTC n'a pas de serveur STUN : hors du réseau
local, l'application passe à l'image MJPEG, qui ne traverse pas non plus le
proxy. Le pilotage marche, l'image reste celle du navigateur.

## Une limite de l'émulateur, à connaître

L'application pilote la voiture depuis un émulateur, mais **la télémétrie ne
lui revient pas** : le NAT de l'émulateur ne sait pas router un datagramme UDP
entrant vers l'invité, et le port 9001 redirigé entre en conflit avec celui
que l'application veut ouvrir. L'écran affiche donc « liaison perdue » alors
que la voiture reçoit bien les ordres, ce qui est exactement ce qu'il doit
afficher. Sur un vrai téléphone sur le même Wi-Fi, les deux sens fonctionnent.

Sur émulateur, viser la vraie adresse de la machine plutôt que `10.0.2.2` :

```bash
cd controller && ./gradlew installDebug -Prc.gatewayUrl=http://$(ipconfig getifaddr en0):8080
```
