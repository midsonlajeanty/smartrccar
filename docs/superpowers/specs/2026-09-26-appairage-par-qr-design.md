# Appairage par QR code, et découplage des trois composants

Décidé le 26 septembre 2026, avec Louis.

## Le problème

Les trois projets sont écrits pour fonctionner ensemble, pas pour se trouver.
La preuve tient en une ligne, `controller/.../di/AdapterModule.kt` :

```kotlin
private val GATEWAY_URL = BuildConfig.GATEWAY_URL + "/api/v1"
```

`BuildConfig.GATEWAY_URL` est figé à la compilation par `-Prc.gatewayUrl`.
**Changer de serveur d'appairage oblige à reconstruire l'APK.** Le jour de la
soutenance, passer du serveur hébergé au portable de quelqu'un demande un
Gradle et un câble.

La voiture, elle, est déjà configurable par `RC_GATEWAY_URL`. C'est donc
l'application qui est verrouillée, et le pilote n'a aucun moyen de lui dire où
regarder.

## L'idée retenue

Le QR code affiché par la voiture ne porte pas que le code d'appairage : il
porte **l'adresse du serveur avec le code**. Scanner, c'est dire à
l'application où chercher et avec quel code, en un geste.

C'est le motif des QR `otpauth://` des applications d'authentification : un
QR qui transporte une URL contenant tout le nécessaire. On emprunte la forme,
pas l'algorithme.

## Décisions et raisons

**Le QR porte `smartrccar://` par défaut, et l'application accepte aussi
`https://`.** Le schéma privé ne dépend ni du DNS ni d'internet, donc la
démonstration tient même quand le Wi-Fi de l'école tombe. La forme https, plus
propre devant un jury, demande d'héberger `/.well-known/assetlinks.json` avec
l'empreinte de signature : on la branchera quand le DNS sera en place, sans
rien changer au reste.

**La gateway reste la seule autorité sur les codes.** Six chiffres tirés au
hasard, une minute, usage unique, section 7 du contrat inchangée. Un vrai TOTP
a été écarté : son unique gain, afficher un code sans joindre le serveur,
suppose une horloge juste, et le Raspberry Pi n'a pas d'horloge sauvegardée.
Le seul cas où TOTP servirait est celui où il ne marcherait pas. Et il ne
touche pas au problème, qui est que le téléphone ignore à quel serveur parler.

**L'adresse du serveur est mémorisée sur le téléphone**, modifiable depuis
l'écran d'appairage. Celle de la compilation devient un défaut au premier
lancement au lieu d'une fatalité. Un scan la remplace.

## 1. La gateway fabrique le lien

Elle est la seule à connaître sa propre adresse publique. La voiture n'invente
rien : elle affiche ce qu'on lui donne, ce qui la garde remplaçable.

`RegisterResponse` gagne un champ, en ajout pur :

```kotlin
data class RegisterResponse(
    val carId: String,
    val pairingCode: String,
    val expiresAt: Instant,
    val pairingUrl: String,
)
```

```
smartrccar://pair?gateway=https%3A%2F%2Frc-api.karakosystems.com&code=471908
```

Deux réglages dans `application.properties`, surchargeables par
l'environnement :

| Propriété | Variable | Défaut | Rôle |
|---|---|---|---|
| `gateway.public-url` | `RC_PUBLIC_URL` | déduite de la requête | l'adresse que le téléphone doit appeler |
| `gateway.pairing-scheme` | `RC_PAIRING_SCHEME` | `smartrccar` | `smartrccar` ou `https` |

Le repli sur l'adresse déduite de la requête impose
`server.forward-headers-strategy=framework`, sans quoi la gateway derrière le
proxy de Coolify se croirait sur `http://localhost:8080`.

La construction du lien est une fonction pure du domaine,
`PairingLink.forCode(publicUrl, scheme, code)`, testée sur la JVM. L'encodage
de l'URL du serveur dans un paramètre de requête est le seul endroit où une
erreur est invisible à la lecture et fatale à l'usage.

## 2. La voiture publie son écran

Deux routes de plus sur le serveur HTTP qu'elle a déjà, port 8081, à côté de
`/stream` et `/world` :

```
GET /pairing       {"code":"471908","expiresAt":"…","pairingUrl":"smartrccar://…","attached":true}
GET /pairing.svg   le QR code, image SVG
```

`attached` dit si la gateway répond. Quand elle ne répond pas, la voiture roule
quand même, et la page doit le montrer au lieu d'afficher un QR périmé.

La console relaie ces deux routes comme elle relaie déjà `/world` et
`/stream` : une seule adresse à publier.

Le vrai écran du lot 5 affichera le même SVG. Une implémentation, deux
supports.

## 3. La console devient une page unique

`piste.html` disparaît, son canevas remonte dans `index.html`. Une fenêtre, le
système entier.

```
┌──────────────────────────────────────────────────────────┐
│ BANC D'ESSAI                      ● liaison   ● voiture   │
├────────────────────────┬─────────────────────────────────┤
│ APPAIRAGE              │  PISTE, vue de dessus            │
│  ▓▓▓▓  471908          │    la voiture et sa trace        │
│  ▓▓▓▓  expire dans 42s │                                  │
│  rattachée à rc-api…   │                                  │
├────────────────────────┤                                  │
│ CAMÉRA                 │                                  │
├────────────────────────┴─────────────────────────────────┤
│ TÉLÉMÉTRIE   état · vitesse · batterie · latence · perdus │
├───────────────────────────────────────────────────────────┤
│ MANETTE   direction ▓▓▓░░   accél. ▓▓░░░   flèches / WASD │
└───────────────────────────────────────────────────────────┘
```

Le compte à rebours se déduit de `expiresAt` côté navigateur : aucune horloge
nouvelle, aucun état à synchroniser.

## 4. L'application se détache

Second temps, indépendant des trois premiers points.

- Le manifeste déclare `smartrccar://pair`, et la forme https pour plus tard.
- L'adresse du serveur vit dans les préférences du téléphone.
  `HttpPairingApi` cesse d'être construit avec une URL figée et lit une adresse
  qui peut changer entre deux appels.
- `PairingLink` côté application est un analyseur **pur**, dans `domain/`,
  testé sur la JVM : il décide ce qu'est un lien valide et rejette le reste.
  C'est la pièce qui mérite des tests, pas l'écran.
- L'écran d'appairage montre l'adresse rattachée, touchable pour la changer, et
  un bouton qui ouvre le scanner.

## Ce qui ne change pas

**`rc.proto` n'est pas touché.** L'appairage est du HTTP et du JSON ; aucun
message du contrat ne bouge, et la règle 1 du projet tient.

La section 7 du contrat garde ses règles. Seule la forme de la réponse HTTP
gagne un champ, ce que la section 5 autorise explicitement : un champ ajouté
doit rester correct quand il est absent, et une voiture ancienne qui ignore
`pairingUrl` continue de fonctionner avec son code.

## Dépendances ajoutées

La règle 7 demande une raison par dépendance.

| Dépendance | Où | Licence | Raison |
|---|---|---|---|
| `segno` | voiture | MIT | encoder un QR à la main n'est pas raisonnable ; Python pur, aucune dépendance transitive |
| `zxing-android-embedded` | application | Apache 2.0 | décoder un QR depuis la caméra ne s'écrit pas à la main ; marche **sans Google Play services**, donc sur le téléphone de n'importe quel membre du jury |

## Tests

| Quoi | Où | Pourquoi celui-là |
|---|---|---|
| construction du lien, encodage, schéma configurable | gateway, JVM | une URL mal encodée se lit comme juste et casse à l'usage |
| `pairingUrl` présent dans la réponse à `register` | gateway, JVM | c'est le contrat de la route |
| `/pairing` rend un JSON juste, `/pairing.svg` rend un SVG non vide | voiture, selftest | deux routes neuves sur un serveur existant |
| la voiture détachée le dit au lieu d'afficher un QR périmé | voiture, selftest | c'est le cas qui trompe l'utilisateur |
| analyse d'un lien valide, des deux schémas, rejet des malformés | application, JVM | la seule logique pure du second temps |

## Découpage

**Temps 1 : gateway, voiture, console.** Démontrable seul : on ouvre l'URL de
la simulation, la voiture est publiée, le code défile, le QR s'affiche.

**Temps 2 : l'application.** Lien profond, adresse mémorisée, scanner.

## Limites connues

Le téléphone ne pourra toujours pas piloter une voiture **hébergée** : ses
commandes sont en UDP et le proxy ne transporte que du HTTP. Le QR résout le
fait de trouver le serveur, pas celui de joindre la voiture. Le montage qui
marche reste : serveur hébergé, voiture et téléphone sur le même réseau.
