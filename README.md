# Smart RC Car

Voiture radiocommandée pilotée depuis un téléphone Android, avec vidéo en
direct. Les commandes et la télémétrie passent en UDP entre le téléphone et
la voiture ; un serveur d'appairage met les deux en relation puis se tait.

Projet étudiant MBDS, trois personnes.

## Les dossiers

- **`contract/`** — la définition des messages (`rc.proto`), l'enveloppe de
  transport et les règles que protobuf ne sait pas exprimer (`CONTRAT.md`,
  `protocol_ref.py`, `vectors.json`). Source de vérité des trois projets.
- **`daemon/`** — le logiciel embarqué de la voiture, Python + uv, qui tourne
  sur le Raspberry Pi et sait fonctionner sans matériel (`RC_DRIVER=sim`).
- **`gateway/`** — le serveur d'appairage, Kotlin + Spring Boot, qui ne voit
  passer ni commande de pilotage ni image.
- **`controller/`** — l'application du pilote, Android natif, Kotlin + Compose.
- **`tools/`** — banc d'essai, rejeu, tests de sécurité.
- **`docs/`** — cadre du projet, jalons et décisions techniques.

## Le code généré

Les classes de messages sont **générées** depuis `contract/rc.proto` et ne
sont jamais écrites ni modifiées à la main. Elles sont ignorées par git.

```bash
./tools/generate_proto.sh        # Python -> contract/rc_pb2.py + .pyi
```

Côté Kotlin, le greffon Square Wire lit `contract/rc.proto` et génère les
classes à chaque build de `gateway/` et de `controller/` : rien à lancer.

## Lancer chaque partie

```bash
# Le contrat : vérifie l'enveloppe, les bornes, et réécrit vectors.json
PYTHONPATH=contract uv run --project daemon python contract/protocol_ref.py

# La voiture, en mode simulé, sans aucun matériel
cd daemon && uv run python -m daemon

# Le serveur d'appairage, sur le port 8080
cd gateway && ./gradlew bootRun

# L'application du pilote (appareil ou émulateur branché)
cd controller && ./gradlew installDebug
```

## Vérifications

```bash
cd gateway && ./gradlew test                    # serveur
cd controller && ./gradlew testDebugUnitTest    # pilote, sans émulateur
cd daemon && uv run mypy --strict src ../contract/protocol_ref.py
```

`controller/local.properties` est propre à chaque machine : Android Studio le
recrée, il n'est pas suivi par git.
