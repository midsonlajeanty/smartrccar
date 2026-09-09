# Changelog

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
