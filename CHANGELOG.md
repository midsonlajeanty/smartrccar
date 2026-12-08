# Changelog

## [0.3.3](https://github.com/midsonlajeanty/smartrccar/compare/v0.3.2...v0.3.3) (2026-12-08)


### Fixes

* publish the hosted car's video port for the phone ([#56](https://github.com/midsonlajeanty/smartrccar/issues/56)) ([cbb2aa9](https://github.com/midsonlajeanty/smartrccar/commit/cbb2aa965122522a34785735138d6617d039ba13))

## [0.3.2](https://github.com/midsonlajeanty/smartrccar/compare/v0.3.1...v0.3.2) (2026-12-07)


### Features

* **controller:** hear the telemetry on the socket the commands leave from ([6f478f5](https://github.com/midsonlajeanty/smartrccar/commit/6f478f5e8e8b3d26c5700692e5bd80210b80559c))
* **daemon:** send telemetry back to the port the commands came from, and to the bench ([2abfc1d](https://github.com/midsonlajeanty/smartrccar/commit/2abfc1d3dc5bb705970ac06f9e984e9998e63d26))
* let a phone drive the hosted bench over its public address ([10ae1cc](https://github.com/midsonlajeanty/smartrccar/commit/10ae1cc15c6d5c2645bdcb3eafe0718fa63dd863))
* **simulator:** leave the car to the phone while nobody is at the keyboard ([32c956b](https://github.com/midsonlajeanty/smartrccar/commit/32c956bfc10d05c7a3d41c2dafa426816d66e318))


### Fixes

* **daemon:** send telemetry from the port the commands arrive on ([2a8faca](https://github.com/midsonlajeanty/smartrccar/commit/2a8faca04030ae8d0cf1f4675bddf1be89a922e4))
* line up uv.lock with the released version ([63faad4](https://github.com/midsonlajeanty/smartrccar/commit/63faad461bbb4de37256de8637e12bc811bdbae7))

## [0.3.1](https://github.com/midsonlajeanty/smartrccar/compare/v0.3.0...v0.3.1) (2026-12-05)


### Fixes

* **controller:** ask for local network access so Android 17 lets the car through ([9e16a5b](https://github.com/midsonlajeanty/smartrccar/commit/9e16a5b70cd6b7ee157e402a23ec206e03e7e138))

## [0.3.0](https://github.com/midsonlajeanty/smartrccar/compare/v0.2.1...v0.3.0) (2026-12-05)


### ⚠ BREAKING CHANGES

* **controller:** drive on a joystick and pedals, stop on a button

### Features

* **controller:** accelerate on the left stick too, and spell out the controls ([6e6c7d6](https://github.com/midsonlajeanty/smartrccar/commit/6e6c7d617fce71e410cb2293a560bc5b6449eda5))
* **controller:** accelerate on the right stick, the left one only steers ([b118162](https://github.com/midsonlajeanty/smartrccar/commit/b118162ed1c490250678097acb0ff8b58ddc5b2f))
* **controller:** drive on a joystick and pedals, stop on a button ([e32c18f](https://github.com/midsonlajeanty/smartrccar/commit/e32c18f4cd2424828d0e04feae472ac73ee3045b))
* **controller:** pair by scanning the code shown by the car ([2fb1fce](https://github.com/midsonlajeanty/smartrccar/commit/2fb1fcebc1c78a7ac3f5b05bd36b84287c359693))
* **controller:** put the commands behind a question mark ([35276c6](https://github.com/midsonlajeanty/smartrccar/commit/35276c6ec06516327e4f2fa25bc6f03482558349))
* **controller:** read the gamepad axes the pad declares, not the ones we hoped for ([5f2d489](https://github.com/midsonlajeanty/smartrccar/commit/5f2d489702c7318fea4e6158afb94bc1e8b912b9))
* **controller:** type the pairing code on the gamepad ([4237038](https://github.com/midsonlajeanty/smartrccar/commit/4237038e994f58402ace4da848b28bd995922723))
* **daemon:** film the virtual world instead of a test pattern ([b0169bc](https://github.com/midsonlajeanty/smartrccar/commit/b0169bc6aadd0ac5db1186ef16aafa3f8f181468))
* **daemon:** give the simulated car a position on a virtual ground ([fbc3bd1](https://github.com/midsonlajeanty/smartrccar/commit/fbc3bd189ff35ed046adf456492df354e93cafbe))
* **daemon:** keep the pairing link the gateway issued ([3e69724](https://github.com/midsonlajeanty/smartrccar/commit/3e697246fddb3fd67158e396fcda7d4b4ce24496))
* **daemon:** keep the simulated battery full unless asked to drain ([d980d6e](https://github.com/midsonlajeanty/smartrccar/commit/d980d6eccd45d12905f23391c5a8c7ddbd6264d0))
* **daemon:** publish the pairing screen and its QR code ([cd8f157](https://github.com/midsonlajeanty/smartrccar/commit/cd8f157014b4b1b9dafde747d478413fd4bb8ced))
* **daemon:** publish where the simulated car is, for the bench to draw ([c4075cd](https://github.com/midsonlajeanty/smartrccar/commit/c4075cd1100e23ff4159e3fa68e6700c2271659c))
* **gateway:** build the pairing link a phone can scan ([6f847d8](https://github.com/midsonlajeanty/smartrccar/commit/6f847d89423f28e4065a13a83e561639444a529f))
* **gateway:** hand the car a scannable link with its pairing code ([27a6aa0](https://github.com/midsonlajeanty/smartrccar/commit/27a6aa02df8b66c74fe8f78899f69c28ee169d08))
* **simulator:** draw the car and its line on a track page ([26599a9](https://github.com/midsonlajeanty/smartrccar/commit/26599a9a6bbc76ff24186b930850344f0dc2ed9a))
* **simulator:** fit the console in one window and link the latest app ([e2dbdfe](https://github.com/midsonlajeanty/smartrccar/commit/e2dbdfe3ff8d18d614422c30edb2c3bd65b2c9fe))
* **simulator:** give the camera the centre and send phones to a bigger screen ([009ec9b](https://github.com/midsonlajeanty/smartrccar/commit/009ec9b782a7bdba009c3819254ca73357c1376b))
* **simulator:** link the latest app through a fixed address ([fc90c51](https://github.com/midsonlajeanty/smartrccar/commit/fc90c51c8b13f25688bc2d472ea1be12c06e620c))
* **simulator:** relay the pairing screen through the console ([6664999](https://github.com/midsonlajeanty/smartrccar/commit/66649999ab086838bc5749cd403d0d348def5ed3))
* **simulator:** show the whole system on one page ([9e1d615](https://github.com/midsonlajeanty/smartrccar/commit/9e1d6158b437cd5446fa5ff5d6ac8d83cc673572))


### Fixes

* check the health of the hosted bench ([cc34b8d](https://github.com/midsonlajeanty/smartrccar/commit/cc34b8deb714b9b1061aff1aedb03f664df3721d))
* **controller:** keep the picture when a gamepad takes over the screen ([badb43f](https://github.com/midsonlajeanty/smartrccar/commit/badb43ff93de3a5e04e93b560b3ca43735fb5eb2))
* **controller:** move the speed off the middle of the road ([484e703](https://github.com/midsonlajeanty/smartrccar/commit/484e703d2a0fce401cc72acf67b369d5fcde53b8))
* **controller:** show what the driver is asking on the gamepad dashboard ([e3779b5](https://github.com/midsonlajeanty/smartrccar/commit/e3779b52e584ed606d4accdb801b5b8e6e48cf16))
* **controller:** stop offering video into a peer connection that was closed ([6443e3e](https://github.com/midsonlajeanty/smartrccar/commit/6443e3e5d9056f3e4692d6cbe6ca67c0447bf0c0))
* **daemon:** answer a driver that offers again on the same session ([771c25a](https://github.com/midsonlajeanty/smartrccar/commit/771c25a646fcd5fbc2e4a7a7c9cf6fa06d6045e0))
* **daemon:** hear a driver whose app restarted with a fresh sequence ([0ba8bd7](https://github.com/midsonlajeanty/smartrccar/commit/0ba8bd7a62745d908e1477eb3de0a33e4846443c))
* **daemon:** keep the car announcing itself when the video fails to start ([e10e4ae](https://github.com/midsonlajeanty/smartrccar/commit/e10e4aeba5abbaab980c9073eab5fa465a7148ec))
* **daemon:** name the car so a hosted gateway lets it register ([1b539af](https://github.com/midsonlajeanty/smartrccar/commit/1b539aff880da3a12f478d3907e5767ea5f13bef))
* **daemon:** turn right when the driver turns right ([fce66c4](https://github.com/midsonlajeanty/smartrccar/commit/fce66c4d4b9263209351d666a587b9aeb6cacdf9))
* **simulator:** end the relayed body so the browser stops waiting ([65d3426](https://github.com/midsonlajeanty/smartrccar/commit/65d3426d8a4860b042351bddd8bcca9a2b0b70e5))
* **simulator:** make the console title stand out ([0d48371](https://github.com/midsonlajeanty/smartrccar/commit/0d483719c32582bdeb68ddb1dc08c124192c5815))
* **simulator:** stop the track and the telemetry fighting over one id ([c32caff](https://github.com/midsonlajeanty/smartrccar/commit/c32caffba67308d3cd3d79b6e1a7026fa066be86))


### Build and dependencies

* bump actions/setup-java from 6.0.0 to 6.3.0 ([b98d2ea](https://github.com/midsonlajeanty/smartrccar/commit/b98d2eadb661880b2c23efbeedfdc9fa12681897))
* bump astral-sh/setup-uv from 10.0.1 to 10.4.0 ([8e4e045](https://github.com/midsonlajeanty/smartrccar/commit/8e4e045caa99d2124bbc8c88970d7682eb15eef1))
* bump com.android.application from 9.4.0 to 9.5.3 in /controller ([73a4d00](https://github.com/midsonlajeanty/smartrccar/commit/73a4d00469db8252db724fb01dbb386b8e7528e2))
* bump com.google.devtools.ksp from 2.3.11 to 2.3.15 in /controller ([cec5886](https://github.com/midsonlajeanty/smartrccar/commit/cec5886eccea52a6bf13643757a8e2fdd642247d))
* bump com.squareup.wire from 6.4.7 to 7.2.2 in /controller ([8d567d9](https://github.com/midsonlajeanty/smartrccar/commit/8d567d97e87b60c3b3761e1712a11f093338b5be))
* bump com.squareup.wire from 6.4.7 to 7.2.2 in /gateway ([3a4b5c3](https://github.com/midsonlajeanty/smartrccar/commit/3a4b5c38fd6d2dde3ec20155fc987086359f28fb))
* bump gradle/actions/setup-gradle from 6.3.0 to 6.4.1 ([058bbea](https://github.com/midsonlajeanty/smartrccar/commit/058bbea55c828c4363e30d79a0aa6a19c0ae260d))
* bump grpcio-tools from 1.83.1 to 1.86.0 ([a5a225f](https://github.com/midsonlajeanty/smartrccar/commit/a5a225f4394c85e7379ef1de7794e1a4631f9ea1))
* bump kotlin from 2.4.10 to 2.4.21 in /controller ([06aca46](https://github.com/midsonlajeanty/smartrccar/commit/06aca46916c971c1ccdb6d14fac6a2221e912137))
* bump mypy from 2.3.1 to 2.4.1 ([166a50d](https://github.com/midsonlajeanty/smartrccar/commit/166a50d19a7ac2ae3d24785ea400561b52e68b0a))
* bump protobuf from 7.36.1 to 7.36.2 ([e14b2a4](https://github.com/midsonlajeanty/smartrccar/commit/e14b2a4acb62bc3072c77d4721298244114b618a))
* bump ruff from 0.16.6 to 0.17.6 ([828d527](https://github.com/midsonlajeanty/smartrccar/commit/828d5270fdbd51f638e0319b74484623518c0c5f))
* bump websockets from 17.1 to 17.4 ([7934196](https://github.com/midsonlajeanty/smartrccar/commit/793419602de60d2d2356f413aeb08cfa9c69c333))
* keep ruff out of the prose documents ([cc255f4](https://github.com/midsonlajeanty/smartrccar/commit/cc255f4e71af52066786f0d19db91b998cc22d7a))
* name the compose file the way tooling expects ([0f9ffa2](https://github.com/midsonlajeanty/smartrccar/commit/0f9ffa2041abaa81fcb044cc249f5adec5863a07))
* package the bench and the pairing server as two containers ([0515b99](https://github.com/midsonlajeanty/smartrccar/commit/0515b99fa1b49d1106c38759a86030ba83b9e7a9))
* upgrade the dependencies with known vulnerabilities ([40bd170](https://github.com/midsonlajeanty/smartrccar/commit/40bd17096334235029ebc769f460f57f5abab7dc))

## [0.2.1](https://github.com/midsonlajeanty/smartrccar/compare/v0.2.0...v0.2.1) (2026-09-09)


### Fixes

* line up uv.lock with the released version ([6c3c7e7](https://github.com/midsonlajeanty/smartrccar/commit/6c3c7e7a4dd65e01c86b8b55e2e26073ac0d9509))


### Build and dependencies

* bump jvm from 2.3.21 to 2.4.10 in /gateway ([#2](https://github.com/midsonlajeanty/smartrccar/issues/2)) ([25301ff](https://github.com/midsonlajeanty/smartrccar/commit/25301ff9af422953375df6a348807fe351796b94))
* bump plugin.spring from 2.3.21 to 2.4.10 in /gateway ([#3](https://github.com/midsonlajeanty/smartrccar/issues/3)) ([41581ac](https://github.com/midsonlajeanty/smartrccar/commit/41581ac376ecd5252a641e3a47cfe79ead71e48e))

## [0.2.0](https://github.com/midsonlajeanty/smartrccar/compare/v0.1.0...v0.2.0) (2026-09-09)


### ⚠ BREAKING CHANGES

* **controller:** wire the app with Dagger Hilt
* **contract:** move rc.proto under smartrccar/v1 and reserve the zero state

### Features

* **controller:** build the driving and pairing screens from the design ([43a1914](https://github.com/midsonlajeanty/smartrccar/commit/43a1914c1d6f2fd8f95f08ffc6d5282436498b01))
* **controller:** count the pairing code down and clear it when it expires ([411e3db](https://github.com/midsonlajeanty/smartrccar/commit/411e3db8c736437dde71a9a09dd57d8634f4d052))
* **controller:** protocol, driving state and network adapters ([e83657d](https://github.com/midsonlajeanty/smartrccar/commit/e83657d94808d2077d19b2d0f4ed63182c1c1a95))
* **controller:** receive the car's video over WebRTC, with MJPEG behind it ([bae0d9f](https://github.com/midsonlajeanty/smartrccar/commit/bae0d9f9b111d668a865e60e28a97a585ee859d9))
* **daemon:** drive the simulated car end to end ([73a46a2](https://github.com/midsonlajeanty/smartrccar/commit/73a46a28c7f498b578125acabb8b156329fd544d))
* **daemon:** let the car announce itself to the pairing server ([966bbbc](https://github.com/midsonlajeanty/smartrccar/commit/966bbbca807b2f9bb6e5f0bd908631cfc6ac4d8e))
* **daemon:** publish the video over WebRTC, negotiated through the server ([ec1c6e2](https://github.com/midsonlajeanty/smartrccar/commit/ec1c6e23846163a503401549c5727079c9e05017))
* **gateway:** implement the pairing API and the session rules ([32a262d](https://github.com/midsonlajeanty/smartrccar/commit/32a262d629020c7181e3f5b6cd931d0944931b7a))
* stream the car's video in MJPEG ([6c7c675](https://github.com/midsonlajeanty/smartrccar/commit/6c7c675c3ae21b1bef1d00abfba27fb970f96c40))
* **tools:** add the test bench, session recording and replay ([38188b9](https://github.com/midsonlajeanty/smartrccar/commit/38188b9ad878616b294ceb10b4409f9e830ccc66))


### Fixes

* **controller:** make the app drive a real car, found by running it ([a833c79](https://github.com/midsonlajeanty/smartrccar/commit/a833c79e07efc2c4bae0ab8b0cf39cb93dc1bd05))
* **controller:** match the stop band of the design and stop it covering the banner ([55d3fc8](https://github.com/midsonlajeanty/smartrccar/commit/55d3fc82541128ae7ea65875351ca5a9ccf7aaef))
* **gateway:** keep caller input out of error responses ([c1e51b7](https://github.com/midsonlajeanty/smartrccar/commit/c1e51b79f880b4b7fb33cf77023ed7e2e6fa6639))
* **simulator:** check the served path is inside web/dist before touching it ([9e34a9a](https://github.com/midsonlajeanty/smartrccar/commit/9e34a9a84714a33bb1e07a148ed224003009b9f7))
* stop tracking the stale generated protobuf classes ([9fd3c30](https://github.com/midsonlajeanty/smartrccar/commit/9fd3c305ee21be1c59aff60969f35f9cd5035def))


### Refactoring

* **contract:** move rc.proto under smartrccar/v1 and reserve the zero state ([c5386fb](https://github.com/midsonlajeanty/smartrccar/commit/c5386fb654e75ba7050f50f7de2ce8c33972bd86))
* **controller:** move the screens onto view models and bundle the fonts ([ffc71cb](https://github.com/midsonlajeanty/smartrccar/commit/ffc71cbd16780eff1c167415570a63d4c32d52fe))
* flatten the Python layout to one package per directory ([cfbb0df](https://github.com/midsonlajeanty/smartrccar/commit/cfbb0df3f528cacaa46d8d79229aa1ac5c49e7dd))
* split tools into simulator, scripts and tests ([d5b5830](https://github.com/midsonlajeanty/smartrccar/commit/d5b5830e157cca824917087ca647029092c32233))


### Build and dependencies

* add a Makefile as the single entry point for every command ([a7a21f3](https://github.com/midsonlajeanty/smartrccar/commit/a7a21f3a6b677aab4cf5c321f369c782ebb99c68))
* **controller:** wire the app with Dagger Hilt ([34c2c7f](https://github.com/midsonlajeanty/smartrccar/commit/34c2c7f6b54bf0dcfebd2cfa9c1253fdfcab3c55))
* drop the bun ecosystem Dependabot cannot read yet ([d4a30b9](https://github.com/midsonlajeanty/smartrccar/commit/d4a30b9c0f6a2541631b16587aa241232e9696fb))
* let Dependabot watch the four dependency ecosystems ([9414888](https://github.com/midsonlajeanty/smartrccar/commit/9414888e14c2dd8202aa90c1b622d4b1a65cca1b))
* run the checks as git hooks with lefthook ([b6b8d7b](https://github.com/midsonlajeanty/smartrccar/commit/b6b8d7bc7edf00ab7d56ba24754138a86426bfd8))
* turn the Python side into a single uv workspace ([a543489](https://github.com/midsonlajeanty/smartrccar/commit/a5434899a6d2f702afe32e458553b92147bdd572))
