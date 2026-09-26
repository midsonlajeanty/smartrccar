# DT-003 — Protocol Buffers avec enveloppe

Statut : **retenue**, remplace DT-001
Date : septembre 2026
Concerne : `contract/`, et les trois projets

---

## La décision

La forme des messages est définie une seule fois, dans `contract/rc.proto`.
Le code d'encodage est **généré** : Square Wire pour le Kotlin, `protoc` pour
le Python. Plus aucun encodeur écrit à la main.

Ces messages voyagent dans une enveloppe écrite à la main :

```
[version:1][type:1][length:2][contenu protobuf][crc16:2]
```

## Pourquoi une enveloppe autour de protobuf

Protobuf sérialise un message, il ne fait rien d'autre. Il ne dit pas quel
type de message vous venez de recevoir, il ne vérifie pas que le contenu est
intact, et il ne gère pas les versions incompatibles. Sur un canal UDP qui
commande un moteur, ces trois manques comptent.

L'enveloppe les comble en six octets :

- `version` : un récepteur jette ce qu'il ne sait pas lire, au lieu de
  l'interpréter de travers ;
- `type` : distinguer une commande d'une télémétrie sans deviner ;
- `length` : détecter une troncature, que protobuf accepterait volontiers ;
- `crc` : détecter une corruption, que protobuf accepterait aussi — c'était
  l'objection principale de DT-001, et elle est levée.

## Pourquoi Square Wire côté Kotlin

Deux candidats existaient.

`kotlinx.serialization` en mode protobuf part de classes Kotlin annotées. Le
fichier `.proto` deviendrait alors un document tenu à la main à côté du code,
donc voué à diverger. Une spécification qui ment est pire que pas de
spécification.

Square Wire lit le `.proto` et génère les classes, y compris pour les cibles
iOS du module `shared`. Le contrat reste la source, le code en découle. C'est
le seul des deux qui tient la promesse de départ.

## Ce qui est perdu

**La taille fixe.** Une commande faisait 13 octets, elle en fait maintenant
entre 6 et 19. On ne peut plus rejeter un paquet sur sa seule longueur ; c'est
le champ `length` et le CRC qui font ce travail.

**L'égalité octet par octet entre implémentations.** Protobuf ne garantit pas
que deux bibliothèques produisent exactement les mêmes octets pour le même
message. Les vecteurs de test changent donc de nature : ce qui fait foi, c'est
qu'un décodage rende les bonnes valeurs, pas qu'un encodage rende les mêmes
octets. En pratique, sur des messages aussi simples, Wire et `protoc`
concordent.

**Une soirée de configuration Gradle**, à passer une fois.

## Ce qui est gagné

Une seule définition pour trois langages, et le risque de divergence
supprimé à la racine plutôt que surveillé par des tests.

Surtout : ajouter un champ devient gratuit. C'est ce qui rend le projet
réellement réutilisable — la télémétrie va grossir (température, position,
état du mode autonome), et chaque ajout aurait coûté trois modifications
coordonnées dans trois langages.

## Une propriété à connaître

En protobuf, un champ à zéro n'est pas transmis. Une commande neutre produit
donc un contenu vide, et le paquet ne fait que 6 octets.

C'est voulu et c'est sûr : les valeurs par défaut sont exactement l'état
neutre — direction au centre, accélération nulle, aucun drapeau. Un contenu
vide se décode en commande inoffensive.

La contrepartie est qu'on ne distingue pas « champ absent » de « champ à
zéro ». Aucun champ actuel n'a besoin de cette distinction. Un futur champ qui
en aurait besoin devra être déclaré `optional`.
