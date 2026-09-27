# Appairage par QR, temps 1 : gateway, voiture, console

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** la gateway fabrique un lien d'appairage, la voiture le publie avec son QR code, et la console montre tout le système dans une seule page.

**Architecture:** la gateway est la seule à connaître son adresse publique, elle rend donc le lien dans la réponse à `/cars/register`. La voiture stocke ce qu'on lui donne et le sert sur le serveur HTTP qu'elle a déjà, port 8081. La console relaie ces routes comme elle relaie déjà la vidéo et la position, et fusionne ses deux pages en une.

**Tech Stack:** Kotlin et Spring Boot 4.1 côté gateway, Python 3.13 côté voiture, TypeScript et Vite côté console. `segno` pour encoder le QR.

**Spec:** `docs/superpowers/specs/2026-09-26-appairage-par-qr-design.md`

## Global Constraints

- `contract/smartrccar/v1/rc.proto` n'est pas touché. Aucun message ne change.
- Tout ce qui survit dans le dépôt s'écrit en anglais : identifiants, messages de log, messages de commit, noms de tests. Les documents de `docs/` et les textes affichés restent en français.
- Aucun commentaire dans les fichiers de build, de CI ou d'infrastructure.
- Pas de tiret cadratin, nulle part.
- Toute dépendance ajoutée a une raison écrite. Ce plan en ajoute une seule, `segno`, MIT, Python pur, aucune dépendance transitive.
- `make check` passe avant chaque commit : contrat, ruff, mypy strict, selftest, tests Kotlin.
- Les valeurs contraintes sont vérifiées à la construction. Un objet qui existe est un objet valide.

## Review Focus

- **Adresse publique avec une barre oblique finale** (`https://rc-api.example.com/`) : le lien ne doit pas contenir `//pair`. Testé en tâche 1.
- **Adresse publique contenant `&` ou `?`** : elle voyage dans un paramètre de requête et doit être encodée, sinon le téléphone lit une URL tronquée. Testé en tâche 1.
- **Gateway injoignable au moment de l'enregistrement** : la voiture doit afficher « détachée » et aucun QR, plutôt qu'un code périmé qui enverra le pilote dans le mur. Testé en tâche 3.
- **`/pairing.svg` demandé avant le premier enregistrement réussi** : doit rendre 404, jamais une pile d'exception. Testé en tâche 4.
- **`gateway.pairing-scheme` inconnu** : doit faire échouer le démarrage avec un message lisible, plutôt que produire un lien que personne ne pourra ouvrir. Testé en tâche 1.

---

### Task 1: Le lien d'appairage, fonction pure

**Files:**
- Create: `gateway/src/main/kotlin/mbds/smartrccar/gateway/domain/PairingLink.kt`
- Test: `gateway/src/test/kotlin/mbds/smartrccar/gateway/domain/PairingLinkTest.kt`

**Interfaces:**
- Consumes: `PairingCode` de `domain/Identifiers.kt`.
- Produces: `PairingScheme` (enum : `SMARTRCCAR`, `HTTPS`), `PairingLink.forCode(publicUrl: String, scheme: PairingScheme, code: PairingCode): String`, `PairingScheme.of(raw: String): PairingScheme`.

- [ ] **Step 1: Write the failing test**

```kotlin
package mbds.smartrccar.gateway.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PairingLinkTest {

    private val code = PairingCode("471908")

    @Test
    fun `the private scheme carries the gateway and the code`() {
        val link = PairingLink.forCode("https://rc-api.example.com", PairingScheme.SMARTRCCAR, code)
        assertEquals(
            "smartrccar://pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `the https scheme hangs the link off the gateway itself`() {
        val link = PairingLink.forCode("https://rc-api.example.com", PairingScheme.HTTPS, code)
        assertEquals(
            "https://rc-api.example.com/pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `a trailing slash never becomes a double slash`() {
        val link = PairingLink.forCode("https://rc-api.example.com/", PairingScheme.HTTPS, code)
        assertEquals(
            "https://rc-api.example.com/pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `an address with its own query is encoded rather than truncated`() {
        val link = PairingLink.forCode("https://host/api?a=1&b=2", PairingScheme.SMARTRCCAR, code)
        assertEquals(
            "smartrccar://pair?gateway=https%3A%2F%2Fhost%2Fapi%3Fa%3D1%26b%3D2&code=471908",
            link,
        )
    }

    @Test
    fun `an unknown scheme is refused by name`() {
        val failure = assertFailsWith<IllegalArgumentException> { PairingScheme.of("ftp") }
        assertEquals("unknown pairing scheme: ftp", failure.message)
    }

    @Test
    fun `the scheme is read whatever its case`() {
        assertEquals(PairingScheme.HTTPS, PairingScheme.of("HTTPS"))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd gateway && ./gradlew test --tests '*PairingLinkTest*'`
Expected: FAIL, `Unresolved reference: PairingLink`.

- [ ] **Step 3: Write minimal implementation**

```kotlin
package mbds.smartrccar.gateway.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class PairingScheme {
    SMARTRCCAR,
    HTTPS,
    ;

    companion object {
        fun of(raw: String): PairingScheme =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: throw IllegalArgumentException("unknown pairing scheme: $raw")
    }
}

object PairingLink {

    fun forCode(publicUrl: String, scheme: PairingScheme, code: PairingCode): String {
        val gateway = publicUrl.trimEnd('/')
        val query = "gateway=${encode(gateway)}&code=${code.value}"
        return when (scheme) {
            PairingScheme.SMARTRCCAR -> "smartrccar://pair?$query"
            PairingScheme.HTTPS -> "$gateway/pair?$query"
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8)
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `cd gateway && ./gradlew test --tests '*PairingLinkTest*'`
Expected: PASS, 6 tests.

- [ ] **Step 5: Commit**

```bash
git add gateway/src/main/kotlin/mbds/smartrccar/gateway/domain/PairingLink.kt \
        gateway/src/test/kotlin/mbds/smartrccar/gateway/domain/PairingLinkTest.kt
git commit -m "feat(gateway): build the pairing link a phone can scan"
```

---

### Task 2: La gateway rend le lien à l'enregistrement

**Files:**
- Modify: `gateway/src/main/kotlin/mbds/smartrccar/gateway/adapters/rest/Payloads.kt:18-22`
- Modify: `gateway/src/main/kotlin/mbds/smartrccar/gateway/adapters/rest/PairingApi.kt:31-41`
- Modify: `gateway/src/main/resources/application.properties`
- Test: `gateway/src/test/kotlin/mbds/smartrccar/gateway/adapters/PairingApiTest.kt`

**Interfaces:**
- Consumes: `PairingLink.forCode`, `PairingScheme.of` de la tâche 1.
- Produces: `RegisterResponse.pairingUrl: String` dans la réponse JSON de `POST /api/v1/cars/register`.

- [ ] **Step 1: Write the failing test**

Ajouter à `PairingApiTest` :

```kotlin
    @Test
    fun `registering hands the car a link a phone can scan`() {
        val body =
            """{"carId":"car-link-1","host":"10.0.0.5","controlPort":9000,"telemetryPort":9001}"""
        val response = mvc.perform(
            post("/api/v1/cars/register").contentType(MediaType.APPLICATION_JSON).content(body)
        ).andExpect(status().isOk).andReturn().response.contentAsString

        val tree = json.readTree(response)
        val code = tree.get("pairingCode").asText()
        val link = tree.get("pairingUrl").asText()

        assertTrue(link.startsWith("smartrccar://pair?gateway="), "unexpected link: $link")
        assertTrue(link.endsWith("&code=$code"), "the link must carry the code it was issued with")
    }
```

Imports à ajouter en tête du fichier :

```kotlin
import kotlin.test.assertTrue
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd gateway && ./gradlew test --tests '*PairingApiTest*'`
Expected: FAIL, `pairingUrl` absent de la réponse, `NullPointerException` sur `tree.get("pairingUrl")`.

- [ ] **Step 3: Write minimal implementation**

`Payloads.kt`, remplacer `RegisterResponse` :

```kotlin
data class RegisterResponse(
    val carId: String,
    val pairingCode: String,
    val expiresAt: Instant,
    val pairingUrl: String,
)
```

`PairingApi.kt`, remplacer la classe et sa méthode `register` :

```kotlin
@RestController
@RequestMapping("/api/v1")
class PairingApi(
    private val pairing: Pairing,
    @Value("\${gateway.public-url:}") private val configuredPublicUrl: String,
    @Value("\${gateway.pairing-scheme}") rawScheme: String,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scheme = PairingScheme.of(rawScheme)

    @PostMapping("/cars/register")
    fun register(@RequestBody request: RegisterRequest): RegisterResponse {
        val registration = pairing.register(
            CarId(request.carId),
            CarAddress(request.host, request.controlPort, request.telemetryPort),
        )
        return RegisterResponse(
            carId = registration.car.id.value,
            pairingCode = registration.code.value,
            expiresAt = registration.expiresAt,
            pairingUrl = PairingLink.forCode(publicUrl(), scheme, registration.code),
        )
    }

    private fun publicUrl(): String =
        configuredPublicUrl.ifBlank {
            ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
        }
```

Imports à ajouter :

```kotlin
import mbds.smartrccar.gateway.domain.PairingLink
import mbds.smartrccar.gateway.domain.PairingScheme
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
```

`application.properties`, ajouter :

```properties
gateway.public-url=${RC_PUBLIC_URL:}
gateway.pairing-scheme=${RC_PAIRING_SCHEME:smartrccar}
server.forward-headers-strategy=framework
```

- [ ] **Step 4: Run test to verify it passes**

Run: `cd gateway && ./gradlew test`
Expected: PASS, toute la suite, y compris les tests existants de `PairingApiTest` qui ne connaissent pas `pairingUrl`.

- [ ] **Step 5: Commit**

```bash
git add gateway/src/main/kotlin/mbds/smartrccar/gateway/adapters/rest/Payloads.kt \
        gateway/src/main/kotlin/mbds/smartrccar/gateway/adapters/rest/PairingApi.kt \
        gateway/src/main/resources/application.properties \
        gateway/src/test/kotlin/mbds/smartrccar/gateway/adapters/PairingApiTest.kt
git commit -m "feat(gateway): hand the car a scannable link with its pairing code"
```

---

### Task 3: La voiture retient ce qu'on lui donne

**Files:**
- Modify: `daemon/adapters/gateway_client.py`
- Test: `tests/selftest.py`

**Interfaces:**
- Consumes: la réponse JSON de `/cars/register`, qui contient désormais `pairingUrl`.
- Produces: `PairingScreen` (dataclass gelée : `code: str`, `expires_at: str`, `pairing_url: str`, `attached: bool`), `PairingScreen.DETACHED`, `PairingScreen.as_snapshot() -> dict[str, object]`, et `GatewayClient.screen -> PairingScreen`.

- [ ] **Step 1: Write the failing test**

Ajouter à `tests/selftest.py`, avant la liste `TESTS` :

```python
def test_a_car_that_never_reached_the_gateway_shows_nothing() -> None:
    screen = PairingScreen.DETACHED
    check(not screen.attached, "a car that never registered is not attached")
    check(screen.code == "", "it must not invent a code")
    check(screen.pairing_url == "", "and it must not invent a link")


def test_the_screen_keeps_what_the_gateway_answered() -> None:
    screen = PairingScreen.of(
        {
            "pairingCode": "471908",
            "expiresAt": "2026-09-27T12:00:00Z",
            "pairingUrl": "smartrccar://pair?gateway=https%3A%2F%2Fg&code=471908",
        }
    )
    check(screen.attached, "an answered registration is an attachment")
    check(screen.code == "471908", f"wrong code: {screen.code}")
    check(screen.pairing_url.endswith("code=471908"), "the link must be the one it was given")


def test_an_answer_without_a_link_is_not_an_attachment() -> None:
    screen = PairingScreen.of({"pairingCode": "471908", "expiresAt": "2026-09-27T12:00:00Z"})
    check(not screen.attached, "a gateway too old to send a link cannot be shown as attached")


def test_a_detached_screen_offers_nothing_to_draw() -> None:
    snapshot = PairingScreen.DETACHED.as_snapshot()
    check(snapshot["attached"] is False, "a detached car says so")
    check(snapshot["pairingUrl"] == "", "and there is nothing to turn into a QR code")
```

Ajouter à la liste `TESTS` :

```python
    test_a_car_that_never_reached_the_gateway_shows_nothing,
    test_the_screen_keeps_what_the_gateway_answered,
    test_an_answer_without_a_link_is_not_an_attachment,
    test_a_detached_screen_offers_nothing_to_draw,
```

Ajouter l'import en tête :

```python
from daemon.adapters.gateway_client import PairingScreen
```

- [ ] **Step 2: Run test to verify it fails**

Run: `make selftest`
Expected: FAIL, `ImportError: cannot import name 'PairingScreen'`.

- [ ] **Step 3: Write minimal implementation**

Dans `daemon/adapters/gateway_client.py`, ajouter après les imports :

```python
@dataclass(frozen=True)
class PairingScreen:
    """What the car shows: nothing at all until the gateway has answered."""

    code: str = ""
    expires_at: str = ""
    pairing_url: str = ""
    attached: bool = False

    def as_snapshot(self) -> dict[str, object]:
        return {
            "code": self.code,
            "expiresAt": self.expires_at,
            "pairingUrl": self.pairing_url,
            "attached": self.attached,
        }

    @staticmethod
    def of(answer: dict[str, object]) -> PairingScreen:
        code = answer.get("pairingCode")
        url = answer.get("pairingUrl")
        expires = answer.get("expiresAt")
        if not isinstance(code, str) or not isinstance(url, str) or not url:
            return PairingScreen.DETACHED
        return PairingScreen(
            code=code,
            expires_at=expires if isinstance(expires, str) else "",
            pairing_url=url,
            attached=True,
        )

    DETACHED: ClassVar[PairingScreen]


PairingScreen.DETACHED = PairingScreen()
```

Ajouter les imports manquants en tête du fichier :

```python
from dataclasses import dataclass
from typing import ClassVar
```

Dans `GatewayClient.__init__`, ajouter après `self._complained = False` :

```python
        self._screen = PairingScreen.DETACHED
```

Ajouter la propriété juste après `__init__` :

```python
    @property
    def screen(self) -> PairingScreen:
        return self._screen
```

Remplacer le corps de `_register` :

```python
    def _register(self) -> bool:
        answer = self._post(
            "/cars/register",
            {
                "carId": self._car.car_id,
                "host": self._car.host,
                "controlPort": self._car.control_port,
                "telemetryPort": self._car.telemetry_port,
            },
        )
        if answer is None:
            self._screen = PairingScreen.DETACHED
            return False
        self._screen = PairingScreen.of(answer)
        logger.info("=" * 34)
        logger.info("  pairing code   %s", self._screen.code or "??????")
        logger.info("  reachable at   %s", self._car.host)
        logger.info("=" * 34)
        return True
```

- [ ] **Step 4: Run test to verify it passes**

Run: `make lint typecheck selftest`
Expected: PASS, 26 contrôles.

- [ ] **Step 5: Commit**

```bash
git add daemon/adapters/gateway_client.py tests/selftest.py
git commit -m "feat(daemon): keep the pairing link the gateway issued"
```

---

### Task 4: La voiture publie son écran

**Files:**
- Create: `daemon/adapters/pairing_qr.py`
- Modify: `daemon/adapters/mjpeg_server.py`
- Modify: `daemon/app.py`
- Modify: `pyproject.toml`
- Test: `tests/selftest.py`

**Interfaces:**
- Consumes: `PairingScreen` de la tâche 3.
- Produces: `pairing_qr.svg(url: str) -> bytes`, `MjpegServer(..., pairing: PairingSnapshot | None)` où `PairingSnapshot = Callable[[], dict[str, object]]`, les routes `GET /pairing` et `GET /pairing.svg`.

Le serveur vidéo ne connaît pas `PairingScreen` : il reçoit un dictionnaire, exactement comme il reçoit déjà `WorldSnapshot`. Deux adaptateurs ne se connaissent pas.

- [ ] **Step 1: Write the failing test**

Ajouter à `tests/selftest.py` :

```python
def test_the_qr_carries_the_link_it_was_given() -> None:
    drawing = pairing_qr.svg("smartrccar://pair?gateway=https%3A%2F%2Fg&code=471908")
    check(drawing.startswith(b"<?xml"), "a QR code is served as an SVG document")
    check(len(drawing) > 200, f"suspiciously small drawing: {len(drawing)} bytes")
```

Ajouter à la liste `TESTS` :

```python
    test_the_qr_carries_the_link_it_was_given,
```

Ajouter l'import en tête :

```python
from daemon.adapters import pairing_qr
```

- [ ] **Step 2: Run test to verify it fails**

Run: `make selftest`
Expected: FAIL, `ImportError: cannot import name 'pairing_qr'`.

- [ ] **Step 3: Write minimal implementation**

Ajouter `segno>=1.6` à `dependencies` dans `pyproject.toml`, puis :

```bash
uv sync
```

Créer `daemon/adapters/pairing_qr.py` :

```python
"""The pairing link, drawn as a QR code.

Vector rather than pixels: the same drawing goes to a browser and to the
small screen the car will carry, at whatever size each of them has.
"""

from __future__ import annotations

import io

import segno

SCALE = 6
BORDER = 2


def svg(url: str) -> bytes:
    buffer = io.BytesIO()
    segno.make(url, error="m").save(
        buffer, kind="svg", scale=SCALE, border=BORDER, dark="#ffffff", light=None
    )
    return buffer.getvalue()
```

Dans `daemon/adapters/mjpeg_server.py`, remplacer les constantes de chemin :

```python
STREAM_PATH = "/stream"
WORLD_PATH = "/world"
PAIRING_PATH = "/pairing"
PAIRING_IMAGE_PATH = "/pairing.svg"
WORLD_PERIOD_S = 0.1
DETACHED: dict[str, object] = {
    "code": "",
    "expiresAt": "",
    "pairingUrl": "",
    "attached": False,
}

WorldSnapshot = Callable[[], dict[str, object]]
PairingSnapshot = Callable[[], dict[str, object]]
```

Remplacer la signature de `make_handler` et l'aiguillage de `do_GET` :

```python
def make_handler(
    video: VideoSource,
    fps: int,
    world: WorldSnapshot | None,
    pairing: PairingSnapshot | None,
) -> type[BaseHTTPRequestHandler]:
```

```python
        def do_GET(self) -> None:
            if self.path.startswith(PAIRING_IMAGE_PATH):
                self._serve_pairing_image()
            elif self.path.startswith(PAIRING_PATH):
                self._serve_pairing()
            elif self.path.startswith(WORLD_PATH):
                self._stream_world()
            elif not self.path.startswith(STREAM_PATH):
                self.send_response(404)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            else:
                self._stream_video()
```

Le corps actuel de `do_GET` qui diffuse la vidéo devient une méthode `_stream_video`, inchangé.

Ajouter les deux méthodes :

```python
        def _serve_pairing(self) -> None:
            self._send_json(pairing() if pairing is not None else DETACHED)

        def _serve_pairing_image(self) -> None:
            screen = pairing() if pairing is not None else DETACHED
            url = screen.get("pairingUrl")
            if not screen.get("attached") or not isinstance(url, str) or not url:
                self.send_response(404)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            drawing = pairing_qr.svg(url)
            self.send_response(200)
            self.send_header("Content-Type", "image/svg+xml")
            self.send_header("Content-Length", str(len(drawing)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(drawing)

        def _send_json(self, payload: dict[str, object]) -> None:
            body = json.dumps(payload).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(body)
```

Ajouter l'import `from daemon.adapters import pairing_qr`.

Dans `MjpegServer.__init__`, ajouter le paramètre `pairing: PairingSnapshot | None = None` et le passer à `make_handler`.

Dans `daemon/app.py`, la construction du serveur devient :

```python
        stream = MjpegServer(
            config.bind_host,
            config.video_port,
            video,
            config.video_fps,
            build_world_snapshot(driver),
            (lambda: gateway.screen.as_snapshot()) if gateway is not None else None,
        )
```

`gateway` est construit plus bas dans `run`. Déplacer l'appel à `build_gateway_client` **avant** la construction du serveur vidéo, en gardant `gateway.start(...)` là où il est.

- [ ] **Step 4: Run test to verify it passes**

Run: `make lint typecheck selftest`
Expected: PASS, 26 contrôles.

- [ ] **Step 5: Vérifier les deux routes en vrai**

```bash
uv run python -m daemon &
sleep 3
curl -s http://127.0.0.1:8081/pairing
curl -s -o /dev/null -w "%{http_code} %{content_type}\n" http://127.0.0.1:8081/pairing.svg
kill %1
```

Expected: sans gateway, `{"code":"","expiresAt":"","pairingUrl":"","attached":false}` et `404`. Avec la gateway démarrée, un code à six chiffres et `200 image/svg+xml`.

- [ ] **Step 6: Commit**

```bash
git add daemon/adapters/pairing_qr.py daemon/adapters/mjpeg_server.py daemon/app.py \
        pyproject.toml uv.lock tests/selftest.py
git commit -m "feat(daemon): publish the pairing screen and its QR code"
```

---

### Task 5: La console relaie les deux routes

**Files:**
- Modify: `simulator/console.py:33`

**Interfaces:**
- Consumes: `/pairing` et `/pairing.svg` de la tâche 4.
- Produces: les mêmes routes servies depuis l'origine de la console.

- [ ] **Step 1: Étendre la liste des routes relayées**

```python
RELAYED = ("/world", "/stream", "/pairing")
```

`/pairing.svg` commence par `/pairing`, donc le préfixe couvre les deux.

- [ ] **Step 2: Vérifier**

```bash
make devstack &
sleep 8
curl -s http://127.0.0.1:8000/pairing
curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1:8000/pairing.svg
kill %1
```

Expected: le même JSON que la voiture, et `200`.

- [ ] **Step 3: Commit**

```bash
git add simulator/console.py
git commit -m "feat(simulator): relay the pairing screen through the console"
```

---

### Task 6: Une seule page

**Files:**
- Modify: `simulator/web/index.html`
- Create: `simulator/web/src/pairing.ts`
- Modify: `simulator/web/src/track.ts`
- Modify: `simulator/web/src/main.ts`
- Modify: `simulator/web/src/console.css`
- Modify: `simulator/web/vite.config.ts`
- Delete: `simulator/web/piste.html`

**Interfaces:**
- Consumes: `/pairing`, `/pairing.svg`, `/world`, `/stream`, `/events`, `/input`.
- Produces: `watchPairing(onScreen: (screen: Pairing) => void): void` dans `pairing.ts`, et `mountTrack(canvas: HTMLCanvasElement, readouts: TrackReadouts): void` dans `track.ts`.

- [ ] **Step 1: Extraire la piste en module montable**

Dans `track.ts`, remplacer l'appel `start()` en fin de fichier par une fonction exportée :

```ts
export interface TrackReadouts {
  pose: HTMLElement;
  speed: HTMLElement;
  distance: HTMLElement;
}

export function mountTrack(canvas: HTMLCanvasElement, readouts: TrackReadouts): void {
  const source = new EventSource("/world");
  source.onmessage = (event) => {
    const world = JSON.parse(event.data) as World;
    render(canvas, world);
    readouts.pose.textContent =
      `${world.x.toFixed(2)} m · ${world.y.toFixed(2)} m · ${world.heading.toFixed(0)}°`;
    readouts.speed.textContent = `${Math.round(world.speedCms * 0.036)} km/h`;
    readouts.distance.textContent = `${travelled(world).toFixed(1)} m`;
  };
}
```

Supprimer `poseUrl`, `start`, et l'import `"./console.css"` qui vient désormais de `main.ts`.

- [ ] **Step 2: Écrire le module d'appairage**

Créer `simulator/web/src/pairing.ts` :

```ts
export interface Pairing {
  code: string;
  expiresAt: string;
  pairingUrl: string;
  attached: boolean;
}

const POLL_MS = 3000;

export function watchPairing(onScreen: (screen: Pairing) => void): void {
  const read = async () => {
    try {
      const answer = await fetch("/pairing", { cache: "no-store" });
      onScreen((await answer.json()) as Pairing);
    } catch {
      onScreen({ code: "", expiresAt: "", pairingUrl: "", attached: false });
    }
  };
  void read();
  setInterval(() => void read(), POLL_MS);
}

export function secondsLeft(expiresAt: string, now: number = Date.now()): number {
  const deadline = Date.parse(expiresAt);
  if (Number.isNaN(deadline)) {
    return 0;
  }
  return Math.max(0, Math.round((deadline - now) / 1000));
}
```

- [ ] **Step 3: Fusionner les deux pages**

Dans `index.html`, remplacer le `<main>` par :

```html
    <main class="board">
      <section class="panel">
        <h2>Appairage</h2>
        <div class="pairing">
          <img id="pairing-qr" class="qr" alt="QR code d'appairage" hidden />
          <div>
            <p id="pairing-code" class="code">– – – – – –</p>
            <p id="pairing-expiry" class="hint">en attente du serveur</p>
          </div>
        </div>
      </section>

      <section class="panel wide">
        <h2>Piste</h2>
        <canvas id="track" class="circuit"></canvas>
        <p class="hint">
          <span id="pose">–</span> · <span id="speed">–</span> · <span id="distance">–</span>
        </p>
      </section>

      <section class="panel">
        <h2>Caméra</h2>
        <img id="camera" class="camera" src="/stream" alt="vue de la voiture" />
      </section>

      <section class="panel wide">
        <h2>Télémétrie</h2>
        <div class="grid" id="readouts"></div>
      </section>

      <section class="panel wide">
        <h2>Manette</h2>
        <div class="sticks">
          <div class="stick">
            <span class="label">direction</span>
            <div class="track"><div class="fill" id="steering-fill"></div></div>
            <span class="number" id="steering-value">0</span>
          </div>
          <div class="stick">
            <span class="label">accélération</span>
            <div class="track"><div class="fill" id="throttle-fill"></div></div>
            <span class="number" id="throttle-value">0</span>
          </div>
        </div>
        <div class="flags">
          <span class="flag" id="flag-headlights">phares</span>
          <span class="flag" id="flag-horn">klaxon</span>
          <span class="flag" id="flag-estop">arrêt d'urgence</span>
        </div>
      </section>
    </main>
```

Supprimer la ligne `<p class="hint"><a href="./piste.html">Voir la piste</a></p>` de l'en-tête.

- [ ] **Step 4: Brancher les deux modules dans main.ts**

Ajouter en tête de `main.ts` :

```ts
import { mountTrack } from "./track";
import { secondsLeft, watchPairing, type Pairing } from "./pairing";
```

Ajouter dans la fonction de démarrage de `main.ts`, à côté du reste du câblage :

```ts
  mountTrack(element<HTMLCanvasElement>("track"), {
    pose: element("pose"),
    speed: element("speed"),
    distance: element("distance"),
  });

  const qr = element<HTMLImageElement>("pairing-qr");
  const code = element("pairing-code");
  const expiry = element("pairing-expiry");
  let screen: Pairing = { code: "", expiresAt: "", pairingUrl: "", attached: false };

  watchPairing((next) => {
    screen = next;
    qr.hidden = !next.attached;
    if (next.attached) {
      qr.src = `/pairing.svg?at=${Date.now()}`;
    }
    code.textContent = next.attached ? next.code : "– – – – – –";
  });

  setInterval(() => {
    expiry.textContent = screen.attached
      ? `expire dans ${secondsLeft(screen.expiresAt)} s`
      : "voiture détachée du serveur";
  }, 500);
```

- [ ] **Step 5: Habiller la page**

Ajouter à `console.css` :

```css
.board {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 12px;
}

.panel {
  border: 1px solid var(--line);
  border-radius: 6px;
  padding: 12px;
}

.panel.wide {
  grid-column: 1 / -1;
}

.panel h2 {
  margin: 0 0 8px;
  font-size: 13px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--dim);
}

.pairing {
  display: flex;
  align-items: center;
  gap: 12px;
}

.qr {
  width: 132px;
  height: 132px;
}

.code {
  margin: 0;
  font-size: 30px;
  letter-spacing: 0.18em;
}

.camera {
  width: 100%;
  border-radius: 4px;
}
```

- [ ] **Step 6: Retirer la seconde page du build**

Dans `vite.config.ts`, remplacer le bloc `rollupOptions` par rien : une seule entrée redevient le défaut.

```ts
  build: { outDir: "dist", emptyOutDir: true, target: "es2022" },
```

Puis :

```bash
rm simulator/web/piste.html
```

- [ ] **Step 7: Construire et vérifier**

```bash
cd simulator/web && bun run build
```

Expected: la construction passe, `dist/piste.html` n'existe plus.

Puis, avec `make devstack` et la gateway démarrée, ouvrir `http://127.0.0.1:8000` : le QR, le code qui défile, la piste, la caméra, la télémétrie et la manette sur une seule page.

- [ ] **Step 8: Commit**

```bash
git add simulator/web README.md
git commit -m "feat(simulator): show the whole system on one page"
```

---

### Task 7: Documenter et vérifier l'ensemble

**Files:**
- Modify: `README.md`
- Modify: `compose.yml`

- [ ] **Step 1: Donner son adresse publique à la gateway hébergée**

Dans `compose.yml`, service `gateway`, ajouter :

```yaml
    environment:
      RC_PUBLIC_URL: ${RC_PUBLIC_URL:-}
```

- [ ] **Step 2: Remplacer la section du README**

Dans `README.md`, remplacer le bloc de la section « Le monde virtuel » qui va
de « La console du banc d'essai a donc une deuxième page » jusqu'à la ligne
`piste.html?car=192.168.1.20` par :

```markdown
La console montre tout le système sur une seule page : la voiture qui se
publie avec son code et son QR code, la piste vue de dessus avec la ligne
parcourue, l'image de sa caméra, la télémétrie et la manette.

```bash
make devstack
open http://127.0.0.1:8000
```

Le QR code porte l'adresse du serveur d'appairage **et** le code courant. Le
scanner, c'est dire au téléphone où chercher et avec quel code, en un geste :
plus besoin de reconstruire l'application pour changer de serveur.

Deux réglages côté serveur d'appairage, par variables d'environnement :

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `RC_PUBLIC_URL` | déduite de la requête | l'adresse que le téléphone doit appeler |
| `RC_PAIRING_SCHEME` | `smartrccar` | `smartrccar` pour un lien qui marche hors ligne, `https` pour un lien qu'un scanner générique ouvre sans broncher |

Derrière un proxy, `RC_PUBLIC_URL` n'est pas facultative : sans elle le
serveur se croit sur `http://localhost:8080` et le QR envoie le téléphone
nulle part.
```

- [ ] **Step 3: Tout vérifier**

Run: `make check`
Expected: contrat, ruff, mypy strict, 26 contrôles du selftest, tests gateway et controller, actionlint.

- [ ] **Step 4: Commit**

```bash
git add README.md compose.yml
git commit -m "docs: describe the pairing screen and its two settings"
```
