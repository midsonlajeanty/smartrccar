# simulator/

Le banc d'essai : tout ce qui permet de faire rouler la voiture, de l'observer
et de rejouer une session, sans matériel et sans téléphone.

C'est un paquet Python importable, pas une collection de scripts. Les points
d'entrée vivent dans `scripts/`, les vérifications dans `tests/`.

La voiture, elle, est simulée par `daemon/` avec `RC_DRIVER=sim` : ce dossier
ne simule que le côté pilote.

- `bench.py` — joue le rôle du téléphone : envoie les commandes à 30 Hz,
  écoute la télémétrie, compte les paquets par seconde et mesure la latence
  entre une commande et son écho. Ne connaît ni serveur HTTP ni sous-processus.
- `console.py` — sert la console et pousse la télémétrie en Server-Sent
  Events. La télémétrie ne circule que dans un sens : SSE suffit, sans
  poignée de main ni trame à écrire, donc sans dépendance.
- `recording.py` — `Recorder` et `read`, le format JSON Lines d'une session.
- `replay.py` — rejoue un enregistrement vers la voiture ou vers la console.
- `web/` — la console, projet Vite en TypeScript.

## La console web

```bash
make console      # reconstruit web/dist avec bun
cd simulator/web && bun run dev   # rechargement à chaud sur le port 5173
```

`web/dist` **est versionné**. Le banc d'essai doit démarrer sur les trois
machines de l'équipe et le jour de la soutenance sans que personne n'ait
installé bun. C'est la seule exception à la règle « pas de code généré dans
le dépôt », et elle est assumée : entre élégant et démontrable, on prend
démontrable.

En développement, `bun run dev` sert la page sur le port 5173 et renvoie
`/events` et `/input` vers le banc sur le port 8000.

## Ajouter un champ de télémétrie

DT-005 demande qu'un canal reste observable. Concrètement, un champ ajouté à
`Telemetry` se retrouve dans la console en trois endroits :
`Bench.snapshot()`, l'interface `Telemetry` de `web/src/bench.ts`, et une
ligne dans `web/src/readouts.ts`.
