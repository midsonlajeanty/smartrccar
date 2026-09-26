# Smart RC Car — Cadre du projet

Document de référence. À lire avant d'écrire une ligne de code.
Tout le reste (contrat, lots de travail, règles) découle de ce fichier.

---

## 1. Ce qu'on construit

Une voiture radiocommandée pilotée depuis un téléphone Android, avec la vidéo
de la caméra embarquée affichée en direct sur l'écran du pilote.

Trois logiciels séparés :

| Projet | Rôle | Langage |
|---|---|---|
| `daemon/` | Tourne sur le Raspberry Pi dans la voiture | Python + uv |
| `gateway/` | Petit serveur qui met en relation téléphone et voiture | Kotlin / Spring Boot |
| `controller/` | L'application du pilote | Kotlin / Android natif |

Le serveur ne sert qu'au **début** : il présente le téléphone et la voiture
l'un à l'autre. Ensuite les deux se parlent directement, sans passer par lui.
C'est ce que le sujet appelle le mode pair-à-pair.

---

## 2. La règle qui tient tout

**Les trois projets ne se connaissent pas. Ils ne connaissent que le contrat.**

Le contrat, c'est le dossier `contract/` : le format exact des messages
échangés, plus des fichiers de test qui prouvent que chacun l'implémente
pareil. Il est décrit dans `../contract/CONTRAT.md`.

Conséquence pratique : les trois personnes de l'équipe peuvent travailler en
même temps sans se bloquer. Personne n'attend le matériel, personne n'attend
l'app, personne n'attend le serveur.

Si quelqu'un veut changer le contrat, c'est une décision d'équipe, et les
trois projets sont mis à jour dans la même journée. Sinon la voiture rejette
les paquets en silence et on perd deux jours à chercher pourquoi.

---

## 3. Décision importante : tout doit tourner sans matériel

Le Raspberry Pi, l'ESC, les servomoteurs et la caméra arriveront tard, et
quand ils arriveront ils tomberont en panne. Le logiciel de la voiture est
donc écrit avec deux pilotes matériels interchangeables :

- **simulé** : par défaut. Fait varier vitesse et batterie de façon crédible.
  Tourne sur n'importe quel portable.
- **réel** : parle au vrai matériel du Pi.

On bascule de l'un à l'autre avec une seule variable d'environnement
(`RC_DRIVER=sim` ou `RC_DRIVER=pigpio`). Aucune autre ligne ne change.

Même logique pour la vidéo : une mire animée en mode simulé, la vraie caméra
en mode réel.

Résultat : la démo de soutenance fonctionne même si la voiture casse la veille.

---

## 4. Ce qui est dans le périmètre, et ce qui n'y est pas

**Dedans**
- Pilotage direction + vitesse depuis le téléphone, avec réponse immédiate
- Vidéo en direct de la caméra vers le téléphone
- Affichage vitesse, batterie, qualité du signal sur l'écran du pilote
- Sécurité : la voiture s'arrête toute seule si elle perd le contact
- Appairage téléphone/voiture via un code court

**Dehors** (à citer en soutenance comme « suite possible », pas à coder)
- Pilotage autonome, détection de lignes ou d'obstacles
- Casque VR
- Comptes utilisateurs, historique de courses, base de données lourde

Sur l'authentification : le sujet la marque optionnelle. On fait le minimum —
un code d'appairage à 6 chiffres qui expire. Pas de mots de passe, pas
d'inscription.

---

## 5. Les exigences chiffrées

Ce sont les seuls chiffres à respecter. Ils servent aussi de critères de
réussite en soutenance.

| Quoi | Objectif |
|---|---|
| Fréquence d'envoi des commandes | 30 par seconde |
| Délai entre le doigt et la roue | moins de 100 ms sur le même Wi-Fi |
| Fréquence de la télémétrie | 10 par seconde |
| Délai de la vidéo | moins de 500 ms |
| Début de la décroissance du failsafe | 150 ms sans commande valide |
| Arrêt complet | 300 ms sans commande valide |
| Direction bridée à pleine vitesse | 40 % du débattement |
| Temps d'appairage | moins de 10 secondes |

---

## 6. Les jalons

Six étapes. Chacune se termine par quelque chose de démontrable — pas par
« le code est écrit ».

**J1 — Le contrat.** Le dossier `contract/` existe, avec les vecteurs de test.
Fini quand : les trois projets peuvent lire le même fichier de référence.

**J2 — La voiture en simulation.** Le programme du Pi tourne sur un portable,
reçoit des commandes, renvoie de la télémétrie, s'arrête tout seul quand on
coupe l'émetteur. Un petit pilote clavier en Python sert à le tester.
Fini quand : les tests de sécurité passent tous.

**J2 bis — Le banc d'essai.** Une console web locale qui affiche la
télémétrie, l'état, les débits et la latence, et qui permet de conduire au
clavier. Plus l'enregistrement et le rejeu des sessions.
Fini quand : on pilote la voiture simulée depuis un navigateur, et on rejoue
une session enregistrée.

**J3 — Le serveur Gateway.** Spring Boot. La voiture s'annonce, le téléphone
récupère un code, les deux obtiennent l'adresse de l'autre.
Fini quand : deux clients de test s'appairent et échangent leurs adresses.

**J4 — L'application Android.** Manette à l'écran, envoi 30 fois par seconde,
affichage des indicateurs. Elle pilote la voiture simulée qui tourne sur un
portable du même réseau.
Fini quand : on conduit la voiture simulée depuis le téléphone.

**J5 — La vidéo.** Flux de la caméra jusqu'à l'écran du téléphone.
Fini quand : la mire animée s'affiche dans l'app, puis la vraie caméra.

**J6 — Le matériel.** `RC_DRIVER=pigpio`, réglage des servomoteurs et de
l'ESC, essais dans un couloir.
Fini quand : la voiture roule pour de vrai.

J2, J3 et J4 peuvent avancer en parallèle dès que J1 est fini.

---

## 7. Répartition suggérée

- **Personne A — embarqué** : `daemon/`, pilote clavier, réglage matériel
- **Personne B — serveur** : `gateway/`, plus le pipeline vidéo côté Pi
- **Personne C — mobile** : `controller/`, plus les indicateurs à l'écran

Le contrat (J1) se fait à trois, ensemble, en une session. C'est le seul
moment où tout le monde doit être d'accord au même moment.

---

## 8. Ce qu'on montre en soutenance

1. La voiture qui roule, pilotée au téléphone, vidéo à l'écran
2. Le test de sécurité : on coupe le Wi-Fi, la voiture s'arrête seule
3. Le script de vérification qui passe en direct devant le jury

Le point 3 est ce qui distingue « on avait prévu une sécurité » de « voici la
preuve qu'elle marche ». C'est peu de travail et ça pèse lourd.
