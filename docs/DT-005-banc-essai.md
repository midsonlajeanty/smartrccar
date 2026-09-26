# DT-005 — Banc d'essai, rejeu, et confort de pilotage

Statut : **retenue**
Date : septembre 2026
Concerne : `tools/`, `daemon/`, `controller/`

---

## Le problème

Le coût dominant du projet n'est pas d'écrire du code, c'est la boucle de
mise au point : modifier, déployer sur le Pi, appairer le téléphone, rouler,
constater que rien ne se passe, deviner pourquoi. Cette boucle dure une
dizaine de minutes et sera parcourue des centaines de fois.

Trois décisions attaquent ce coût.

## 1. Le banc d'essai — `tools/devstack.py`

Une seule commande lance le serveur, le daemon simulé, et une console web sur
`localhost`. La console affiche en direct :

- la télémétrie complète et l'état courant de la machine à états ;
- les paquets par seconde dans les deux sens, et le compteur de rejets ;
- la latence mesurée entre l'envoi d'une commande et l'écho en télémétrie ;
- une manette clavier pour conduire.

Autrement dit, la console fait tout ce que fait le téléphone. Pendant le
développement, le téléphone devient optionnel, et le défaut se voit à l'écran
au lieu de se deviner.

Coût estimé : une journée. Rentabilisé dans la semaine.

**Conséquence à tenir :** tout ajout au protocole ou à la télémétrie doit
rester visible dans le banc d'essai. Un canal qu'on ne peut pas observer est
un canal qu'on ne peut pas déboguer.

## 2. L'enregistrement et le rejeu — `tools/replay.py`

Chaque session écrit tous les paquets horodatés dans un fichier. Le rejeu les
réinjecte dans le daemon ou dans l'application, à la vitesse d'origine.

Trois usages :

- un défaut qui n'apparaît qu'en roulant devient reproductible au bureau ;
- une vraie session de conduite devient un test de non-régression ;
- le jour de la soutenance, une course réelle peut être rejouée si la voiture
  refuse de démarrer.

C'est aussi ce qui donne sa deuxième implémentation au port
`TelemetrySource`, conformément à la règle de DT-002.

Coût estimé : une demi-journée.

## 3. Le confort de pilotage

Trois changements qui touchent l'expérience réelle de conduite.

**Décroissance du failsafe.** Entre 150 et 300 ms sans commande, l'accélération
décroît progressivement au lieu de tomber d'un coup. Une liaison Wi-Fi se
dégrade, elle ne s'arrête pas net ; le pilote sent la dégradation et peut
lever le pied.

**Bridage de la direction selon la vitesse**, jusqu'à 40 % du débattement à
pleine vitesse. Sans ce bridage, le moindre coup de volant à vitesse élevée
met la voiture en toupie. C'est ce que font les voitures RC de compétition.

**Manette Bluetooth.** Piloter avec deux pouces sur du verre restera mauvais
quel que soit le soin apporté à l'interface. Android reçoit les événements
d'une manette sans rien installer. Peu de code, saut de qualité immédiat, et
visible en soutenance.

Les deux premiers vivent dans `daemon/domain/safety.py` et sont couverts par
`tools/selftest.py`. Le troisième est un adaptateur du port `InputSource`.

## Ce qui est sacrifié pour payer

La cible iOS, abandonnée (DT-004). Et WebRTC si, au bout d'une journée, le
flux n'est pas debout : on reste sur MJPEG et on l'assume en soutenance.
