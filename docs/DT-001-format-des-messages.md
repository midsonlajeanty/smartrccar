# DT-001 — Format des messages échangés

Statut : **remplacée par DT-003**
Date : septembre 2026
Concerne : `contract/`, `daemon/`, `gateway/`, `controller/`

---

## Le problème

Trois logiciels écrits dans trois langages doivent échanger les mêmes
messages. Le canal de pilotage envoie 30 messages par seconde et commande un
moteur ; un message mal interprété fait partir la voiture dans un mur.

Il faut donc choisir comment ces messages sont écrits sur le réseau.

## Ce qui a été envisagé

**1. JSON**
Lisible, supporté partout sans rien installer.
Écarté pour le pilotage : trois à quatre fois plus volumineux, coûteux à
analyser 30 fois par seconde, et surtout aucune garantie sur les types — un
champ manquant devient silencieusement `null`.

**2. Protocol Buffers**
Un seul fichier `.proto`, du code généré pour les trois langages, aucune
recopie manuelle. C'est la solution la plus séduisante sur le papier.

Écartée pour trois raisons :

- *Tolérance au bruit.* Un décodeur protobuf accepte volontiers un contenu
  abîmé et rend des valeurs plausibles mais fausses. Sur le canal qui commande
  l'accélération, une valeur fausse acceptée en silence est plus dangereuse
  qu'un paquet perdu.
- *Coût de mise en place.* Le Kotlin Multiplatform impose Square Wire ou
  `kotlinx.serialization`, donc une configuration Gradle supplémentaire dans
  un projet qui compte déjà trois systèmes de construction.
- *Champs absents.* En proto3, un champ non transmis vaut zéro sans qu'on
  puisse distinguer les deux cas. Pour une consigne de direction, l'ambiguïté
  n'est pas souhaitable.

La taille n'entre pas dans la décision : un message protobuf équivalent ferait
entre 12 et 18 octets, contre 13 pour la solution retenue.

**3. Trame binaire à taille fixe, écrite à la main** — retenue.

## La décision

Une trame binaire de taille fixe, décrite dans `CONTRAT.md` et implémentée de
référence dans `contract/protocol.py`. 13 octets pour une commande,
17 pour une télémétrie, en ordre réseau, terminées par un CRC-16.

Le fichier `contract/vectors.json` contient des messages déjà encodés. Chaque
langage doit produire exactement les mêmes octets, ce qui remplace la
génération de code par une vérification automatique.

Pour l'API du serveur d'appairage, qui n'est ni fréquente ni critique : JSON
sur HTTP, testable au `curl`.

## Ce qu'on y gagne

- Une taille fixe : un paquet de la mauvaise longueur est rejeté sans analyse.
- Un CRC qui attrape aussi bien un octet abîmé qu'une divergence entre deux
  implémentations pendant le développement.
- Aucune dépendance ajoutée aux trois projets.
- Un sujet d'explication concret en soutenance.

## Ce qu'on y perd, et ce qu'on fait pour le limiter

Le format est écrit trois fois, donc il peut diverger. C'est le vrai risque,
et il est réel : une divergence se manifeste par des paquets rejetés en
silence, ce qui est pénible à diagnostiquer.

Trois garde-fous :

1. `vectors.json` est vérifié par un test dans chacun des trois langages.
2. Toute modification du format est une décision d'équipe, répercutée partout
   le jour même.
3. Le compteur de paquets rejetés est affiché dans la télémétrie et sur
   l'écran du pilote. Une divergence se voit en trois secondes.

## Quand il faudra rouvrir cette décision

Si le nombre de types de messages dépasse quatre ou cinq — mode autonome,
configuration à distance, journaux de course — écrire les encodeurs à la main
dans trois langages devient déraisonnable. À ce moment-là, passer à Protocol
Buffers, en gardant l'enveloppe actuelle : version, type, longueur, contenu
protobuf, CRC.

C'est d'ailleurs pour cela que l'octet `version` existe dès maintenant. Le
changement de format sera possible sans casser les anciens équipements.


---

## Révision — septembre 2026

Cette décision a été renversée. Voir `DT-003-protobuf.md`.

Ce qui l'a fait changer : la proposition initiale confondait Protocol Buffers
et gRPC. Sans gRPC, deux des trois objections tombent, et il ne restait que le
coût de génération de code côté Kotlin Multiplatform — réel, mais acceptable
pour un projet destiné à être réutilisé.

L'enveloppe conserve les deux garanties auxquelles ce document tenait : le
CRC-16 et l'octet de version. Ce qui est perdu, c'est la taille fixe.
