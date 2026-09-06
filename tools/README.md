# tools/

Outillage transverse. Rien ici ne fait partie du produit livré.

- `devstack.py` — le banc d'essai : une commande lance la voiture simulée, le
  serveur d'appairage et une console web sur `localhost:8000`. La console
  affiche la télémétrie complète, l'état, les paquets par seconde dans les
  deux sens, les rejets et la latence commande → écho, et permet de conduire
  au clavier.
- `record.py` — écrit tous les paquets horodatés d'une session, dans les deux
  sens, en JSON Lines.
- `replay.py` — rejoue un enregistrement vers la voiture ou vers l'application,
  à la vitesse d'origine ou plus vite.
- `pilot.py` — pilote clavier en terminal, même protocole que l'application.
- `selftest.py` — les règles de sécurité et de réception du contrat, vérifiées
  avec une horloge factice : pas d'attente réelle, pas de réseau, pas de GPIO.
- `check_layers.py` — échoue si `daemon/domain/` importe quelque chose du
  monde extérieur.
- `generate_proto.sh` — régénère les classes Python depuis `contract/smartrccar/v1/rc.proto`.
  Le Kotlin est généré par le greffon Wire au moment du build.
