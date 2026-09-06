# scripts/

Un fichier par commande. Ces fichiers ne contiennent que de l'analyse
d'arguments et du câblage : la logique vit dans `simulator/` et dans
`daemon/`.

| Commande | Ce qu'elle fait |
|---|---|
| `devstack.py` | lance la voiture simulée, le serveur et la console web |
| `replay.py` | rejoue une session enregistrée, vers la voiture ou la console |
| `record.py` | enregistre la télémétrie reçue sur cette machine |
| `pilot.py` | pilote clavier en terminal, sans navigateur |
| `generate_proto.sh` | régénère les classes Python depuis le `.proto` |

Tout passe par le `Makefile` à la racine : `make devstack`, `make replay`,
`make pilot`, `make proto`.
