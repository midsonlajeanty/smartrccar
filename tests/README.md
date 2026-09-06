# tests/

- `selftest.py` — les règles de sécurité et de réception du contrat. Tourne
  avec une horloge factice : un délai de 300 ms se vérifie en quelques
  microsecondes, sans réseau, sans matériel et sans attendre.
- `check_layers.py` — échoue si `daemon/domain/` importe quoi que ce soit du
  monde extérieur. Ce test est bête, et c'est le seul qui empêche
  l'architecture de se dissoudre en fin de projet.

```bash
make selftest     # les deux
```
