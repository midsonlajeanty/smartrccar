# tools/

Outillage transverse. Rien ici ne fait partie du produit livré.

- `generate_proto.sh` — régénère les classes Python depuis `contract/rc.proto`.
  Le Kotlin est généré par le greffon Wire au moment du build, sans script.
- `selftest.py` — les règles de sécurité et de réception du contrat, vérifiées
  avec une horloge factice : pas d'attente réelle, pas de réseau, pas de GPIO.
- `check_layers.py` — échoue si `daemon/domain/` importe quoi que ce soit du
  monde extérieur.
- `pilot.py` — pilote clavier, qui parle exactement le même protocole que
  l'application Android.

À venir : `devstack.py` (banc d'essai), l'enregistrement et le rejeu.
