# Le contrat partagé

Ce document décrit tout ce que les trois projets doivent connaître l'un de
l'autre. Rien de plus.

La **forme des messages** est définie dans `smartrccar/v1/rc.proto`, et uniquement là. Les
classes Kotlin en sont générées par Square Wire, les classes Python par
`protoc`. Personne n'écrit un encodeur à la main.

Ce document décrit ce que protobuf ne peut pas exprimer : l'enveloppe de
transport, les bornes des valeurs, les règles de réception et de sécurité.
`protocol.py` en est l'implémentation de référence, et `vectors.json`
contient des messages encodés servant de test aux trois langages.

**En cas de désaccord entre ce texte et `protocol.py`, c'est le code qui
gagne.**

---

## 1. Les canaux

| Canal | Qui parle | Transport | Cadence |
|---|---|---|---|
| Commandes | téléphone → voiture | UDP, port 9000 | 30/s |
| Télémétrie | voiture → téléphone | UDP, port d'origine des commandes, et 9001 | 10/s |
| Vidéo | voiture → téléphone | WebRTC (repli : MJPEG sur HTTP) | continu |
| Appairage | les deux → serveur | HTTP + WebSocket, port 8080 | ponctuel |

La voiture renvoie la télémétrie à l'adresse et au port d'où viennent les
commandes : derrière une box, c'est le seul port par lequel la réponse peut
entrer. Le téléphone écoute donc sur la socket qui envoie ses commandes. La
voiture envoie aussi une copie au port 9001, pour les pilotes qui n'écoutent
que là, et peut en envoyer une à un observateur qui ne pilote pas
(`RC_TELEMETRY_MIRROR`, le banc d'essai).

Pourquoi UDP pour le pilotage : si un paquet se perd, on ne veut surtout pas
le renvoyer. Une commande vieille de 200 ms est bonne à jeter — la suivante
arrive dans 33 ms. Renvoyer les paquets perdus, c'est ce qui rend une voiture
RC inconduisible.

---

## 2. L'enveloppe

Tout message voyage dans la même enveloppe. Elle apporte ce que protobuf ne
donne pas : la version, le type, et le contrôle d'intégrité.

| Position | Taille | Champ | Détail |
|---|---|---|---|
| 0 | 1 | `version` | vaut 1 |
| 1 | 1 | `type` | 0x01 commande, 0x02 télémétrie |
| 2 | 2 | `length` | taille du contenu protobuf, gros-boutien |
| 4 | `length` | `payload` | le message protobuf sérialisé |
| fin | 2 | `crc` | CRC-16/CCITT-FALSE sur tout ce qui précède |

Le contenu est plafonné à 512 octets. Un message qui annonce plus est jeté
sans être analysé.

Taille totale observée : de 6 octets (commande neutre) à 19 octets pour une
commande complète, environ 24 pour une télémétrie.

## 3. Les messages

Définis dans `rc.proto`. Résumé, avec les bornes que protobuf ne sait pas
exprimer et qui sont donc vérifiées à l'émission :

**`ControlCommand`** — téléphone vers voiture, 30 fois par seconde.

| Champ | Type | Bornes |
|---|---|---|
| `seq` | `uint32` | 0..65535, reboucle |
| `t_ms` | `uint32` | millisecondes depuis le début de la session |
| `steering` | `sint32` | −100 (gauche) à +100 (droite) |
| `throttle` | `sint32` | −100 (arrière) à +100 (avant) |
| `flags` | `uint32` | bit 0 phares, bit 1 klaxon, bit 2 arrêt d'urgence |

**`Telemetry`** — voiture vers téléphone, 10 fois par seconde.

| Champ | Type | Détail |
|---|---|---|
| `seq` | `uint32` | 0..65535 |
| `t_ms` | `uint32` | millisecondes depuis le début de la session |
| `speed_cms` | `uint32` | centimètres par seconde |
| `battery_mv` | `uint32` | millivolts |
| `rssi_dbm` | `sint32` | qualité du signal, négatif |
| `temp_c` | `sint32` | degrés |
| `state` | `CarState` | `UNSPECIFIED`, `READY`, `DRIVING`, `FAILSAFE`, `LOW_BATTERY`, `ERROR` |
| `rejected_packets` | `uint32` | compteur de paquets rejetés, affiché au pilote |

### Une propriété à connaître

En protobuf, un champ à zéro n'est pas transmis. Une commande neutre — tout à
zéro — produit donc un contenu **vide**, et l'enveloppe seule fait 6 octets.

Ce n'est pas un défaut, c'est voulu : les valeurs par défaut sont exactement
l'état sûr. Direction au centre, accélération nulle, aucun drapeau. Un contenu
vide se décode en commande neutre, ce qui est le comportement souhaitable
quand quelque chose se passe mal.

En revanche, cela veut dire qu'on ne peut pas distinguer « champ absent » de
« champ à zéro ». C'est acceptable ici parce qu'aucun champ n'a besoin de
cette distinction. Si un futur champ en avait besoin, il faudrait le déclarer
`optional`.

### Faire évoluer les messages

Les numéros de champ sont définitifs. On ne les réutilise pas, on ne les
renumérote pas. Pour retirer un champ, on le marque `reserved`. Un nouveau
champ prend le numéro libre suivant et doit rester correct quand il est absent,
puisqu'un ancien équipement ne l'enverra pas.

Pour un changement qui casserait la compatibilité, on incrémente `version`
dans l'enveloppe et on garde le décodeur de l'ancienne.

## 4. Le CRC

CRC-16/CCITT-FALSE : polynôme 0x1021, valeur initiale 0xFFFF, pas
d'inversion, pas de XOR final.

Test de contrôle : le CRC de la chaîne `123456789` vaut `0x29B1`. Toute
implémentation qui ne donne pas ce résultat est fausse.

## 5. Règles de réception

Elles s'appliquent des deux côtés.

1. Enveloppe incohérente — trop courte, longueur annoncée fausse, contenu
   au-delà de 512 octets → jeter, sans message d'erreur au réseau
2. CRC faux → jeter, incrémenter le compteur de rejets
3. Version ou type inconnus → jeter
3 bis. Contenu protobuf illisible → jeter, incrémenter le compteur
4. Numéro de séquence plus vieux que le dernier reçu → jeter (les paquets UDP
   arrivent parfois dans le désordre). La comparaison doit gérer le
   rebouclage : après 65535 vient 0, et 0 est plus récent.
   **Exception** : au-delà du délai de coupure (300 ms sans commande valide),
   le paquet suivant est accepté quel que soit son numéro. Un numéro de
   séquence n'ordonne les paquets qu'à l'intérieur d'un même flux ; passé la
   coupure il n'y a plus de flux, et un pilote dont l'application vient de
   redémarrer recompte à partir de zéro. Sans cette exception, la voiture
   reste sourde jusqu'à ce que le nouveau flux rattrape l'ancien.
5. Valeurs hors bornes → ramener dans les bornes plutôt que rejeter

## 6. Sécurité côté voiture

Non négociable. C'est la partie qui protège le matériel et les pieds des gens.

| Situation | Réaction |
|---|---|
| Entre 150 et 300 ms sans commande valide | l'accélération décroît linéairement jusqu'à 0, état = sécurité |
| Au-delà de 300 ms | accélération nulle, direction au centre |
| Drapeau arrêt d'urgence reçu | coupure immédiate, sans décroissance |
| Batterie sous 10,5 V | accélération limitée à 30 %, état = batterie basse |
| Batterie sous 9,9 V | moteur coupé |
| Sortie de l'état sécurité | seulement après une commande neutre (accélération à 0) |

**Pourquoi une décroissance et non une coupure sèche.** Une liaison Wi-Fi ne
tombe pas d'un coup, elle se dégrade. Une coupure brutale à 300 ms donne une
voiture qui s'arrête net sans prévenir. La décroissance donne au pilote une
seconde pour sentir que ça se dégrade et lever le pied — et si la liaison
revient, la reprise est douce.

**Bridage de la direction selon la vitesse.** Le débattement de direction est
réduit progressivement quand la vitesse monte, jusqu'à 40 % du maximum à
pleine vitesse. Sans ce bridage, le moindre coup de volant à vitesse élevée
met la voiture en toupie. C'est ce que font les voitures RC de compétition, et
c'est la différence entre pilotable et incontrôlable.

**Sortie de sécurité par commande neutre.** Sans cette règle, la voiture
repart à pleine vitesse dès que le Wi-Fi revient, alors que le pilote a encore
le doigt sur la manette.

## 7. API du serveur Gateway

Base : `http://<serveur>:8080/api/v1`

| Méthode | Chemin | Qui | Effet |
|---|---|---|---|
| POST | `/cars/register` | voiture | s'annonce, reçoit un code d'appairage à 6 chiffres |
| POST | `/cars/heartbeat` | voiture | signale qu'elle est toujours là (toutes les 5 s) |
| POST | `/pair` | téléphone | envoie le code, reçoit l'adresse de la voiture |
| GET | `/sessions/{id}` | les deux | état de la session |
| DELETE | `/sessions/{id}` | les deux | raccroche |
| WS | `/ws/signaling?session={id}` | les deux | échange des messages de négociation vidéo |

**Règles de session** (c'est là que le bug est facile) :

- Un code d'appairage vit 5 minutes et ne sert **qu'une fois**
- Une voiture n'a **qu'une** session active. Un nouvel appairage ferme
  l'ancienne et prévient l'ancien pilote par le WebSocket.
- Si le même pilote réutilise sa session, il récupère la même, pas une
  nouvelle. Sinon on empile les sessions fantômes.
- Une voiture sans battement de cœur depuis 15 s est marquée hors ligne et
  ses sessions sont fermées

Le serveur ne voit **jamais** passer une commande de pilotage ni une image.
Il donne les adresses, puis il se tait.

## 8. Vidéo

Choix principal : **WebRTC**. Le serveur sert de facteur pour l'échange
initial (les messages SDP et ICE passent par le WebSocket `/ws/signaling`),
puis l'image va directement de la voiture au téléphone.

Repli si WebRTC coince : **MJPEG sur HTTP**, la voiture expose
`http://<voiture>:8081/stream`, l'app l'affiche dans une WebView. C'est plus
lent et plus lourd, mais ça marche en une heure. Garder ce repli disponible
jusqu'à la soutenance.

### Les messages de négociation

Ils passent en texte par le WebSocket `/ws/signaling?session={id}`. Le serveur
les recopie d'un pair à l'autre **sans les lire**. Ce ne sont pas des messages
protobuf : ils ne touchent ni le pilotage ni la télémétrie, et ils sont donc
définis ici, en JSON.

| `type` | Qui l'envoie | Champs |
|---|---|---|
| `offer` | le téléphone | `sdp` |
| `answer` | la voiture | `sdp` |
| `ice` | les deux | `candidate`, `sdpMid`, `sdpMLineIndex` |
| `session-closed` | le serveur | `reason` |

C'est le téléphone qui propose, parce que c'est lui qui sait quand le pilote
regarde l'écran de pilotage. La voiture apprend l'identifiant de sa session
dans la réponse à son battement de cœur : `sessionId`, nul tant que personne
n'est appairé.

**Bascule.** Si aucune image WebRTC n'arrive dans les 5 secondes, l'application
passe au MJPEG sans rien demander au pilote. Une image en retard vaut mieux
qu'une image absente.

## 9. Vérifier une implémentation

`vectors.json` contient des messages encodés en hexadécimal avec les valeurs
correspondantes. Chaque projet doit avoir un test qui :

1. décode chaque `hex` et compare aux valeurs de `fields` — **ce test est
   contraignant** ;
2. ré-encode puis redécode et vérifie qu'on retrouve les mêmes valeurs ;
3. corrompt un octet et vérifie que le décodage échoue ;
4. tronque le paquet d'un octet et vérifie que le décodage échoue.

**Une nuance importante par rapport à une trame écrite à la main.** Protobuf
ne garantit pas que deux implémentations produisent des octets identiques pour
le même message. Comparer l'encodage octet par octet au `hex` de référence est
donc un indicateur utile, mais **ne doit pas faire échouer le test**. Ce qui
fait foi, c'est qu'un décodage donne les bonnes valeurs.

En pratique, sur des messages aussi simples, Wire et `protoc` produisent les
mêmes octets. Si un jour ce n'est plus le cas, ce n'est pas un bug.

## 10. Régénérer le code

Après toute modification de `rc.proto` :

```bash
# Python
make proto
# Kotlin : Wire régénère à la compilation
cd gateway && ./gradlew generateProtos
cd controller && ./gradlew generateProtos
```

Le code généré n'est pas modifié à la main, jamais.
