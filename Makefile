# Smart RC Car - one entry point for every command of the project.
# Run `make` alone to list the targets.

SHELL := /bin/bash
.DEFAULT_GOAL := help

PY := uv run
GATEWAY := cd gateway && ./gradlew
CONTROLLER := cd controller && ./gradlew

.PHONY: help setup hooks proto console contract daemon pilot devstack replay \
        gateway controller check selftest layers lint format test \
        test-gateway test-controller typecheck workflows clean

help: ## List the available targets
	@grep -hE '^[a-z-]+:.*?## ' $(MAKEFILE_LIST) \
		| awk -F':.*?## ' '{printf "  \033[36m%-16s\033[0m %s\n", $$1, $$2}'

# --- setup ----------------------------------------------------------------

setup: ## Create the workspace virtual environment and generate the message classes
	@uv sync
	@$(MAKE) --no-print-directory proto
	@$(PY) python -c "print('workspace environment ready')"

hooks: ## Install the git hooks (needs lefthook)
	@lefthook install

proto: ## Generate the Python message classes from the .proto
	@./scripts/generate_proto.sh

console: ## Rebuild the web console (needs bun); dist/ is committed
	@cd simulator/web && bun install --frozen-lockfile && bun run build

# --- run ------------------------------------------------------------------

contract: proto ## Check the envelope and rewrite contract/vectors.json
	@$(PY) python contract/protocol.py

daemon: proto ## Run the car software, simulated driver, no hardware needed
	@RC_DRIVER=$${RC_DRIVER:-sim} $(PY) python -m daemon

pilot: ## Drive the car from the keyboard, same protocol as the application
	@$(PY) python scripts/pilot.py

devstack: proto ## Car, pairing server and web console, in one command
	@$(PY) python scripts/devstack.py $(ARGS)

replay: ## Replay a recorded session: make replay ARGS="session.jsonl --speed 4"
	@$(PY) python scripts/replay.py $(ARGS)

gateway: ## Run the pairing server on port 8080
	@$(GATEWAY) bootRun

controller: ## Build and install the driver application on a plugged device
	@$(CONTROLLER) installDebug

# --- checks ---------------------------------------------------------------

check: contract lint typecheck selftest test workflows ## Everything that must pass before handing back

selftest: layers ## Check the safety rules with a fake clock, no hardware
	@$(PY) python tests/selftest.py

layers: ## Fail if daemon/domain imports anything from the outside world
	@$(PY) python tests/check_layers.py

lint: ## Check formatting and lint rules
	@$(PY) ruff format --check .
	@$(PY) ruff check .

format: ## Reformat the Python code
	@$(PY) ruff format .
	@$(PY) ruff check --fix .

test: test-gateway test-controller ## Run the test suites of both Kotlin projects

test-gateway: ## Run the pairing server tests
	@$(GATEWAY) test

test-controller: ## Run the driver tests on the JVM, without an emulator
	@$(CONTROLLER) testDebugUnitTest

typecheck: proto ## Run mypy --strict on every Python package
	@$(PY) mypy --strict contract daemon simulator scripts tests

workflows: ## Lint the GitHub Actions workflows (needs actionlint)
	@actionlint

# --- housekeeping ---------------------------------------------------------

clean: ## Remove the generated code and the build directories
	@rm -f contract/smartrccar/v1/rc_pb2.py contract/smartrccar/v1/rc_pb2.pyi
	@$(GATEWAY) clean --quiet
	@$(CONTROLLER) clean --quiet
	@echo "cleaned"
