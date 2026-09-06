# Smart RC Car - one entry point for every command of the project.
# Run `make` alone to list the targets.

SHELL := /bin/bash
.DEFAULT_GOAL := help

DAEMON := uv run --project daemon
GATEWAY := cd gateway && ./gradlew
CONTROLLER := cd controller && ./gradlew

.PHONY: help setup proto contract daemon gateway controller \
        check test test-gateway test-controller typecheck clean

help: ## List the available targets
	@grep -hE '^[a-z-]+:.*?## ' $(MAKEFILE_LIST) \
		| awk -F':.*?## ' '{printf "  \033[36m%-16s\033[0m %s\n", $$1, $$2}'

# --- setup ----------------------------------------------------------------

setup: proto ## Install the Python dependencies and generate the message classes
	@$(DAEMON) python -c "print('daemon environment ready')"

proto: ## Generate the Python message classes from contract/rc.proto
	@./tools/generate_proto.sh

# --- run ------------------------------------------------------------------

contract: proto ## Check the envelope and rewrite contract/vectors.json
	@PYTHONPATH=contract $(DAEMON) python contract/protocol_ref.py

daemon: proto ## Run the car software, simulated driver, no hardware needed
	@RC_DRIVER=$${RC_DRIVER:-sim} $(DAEMON) python -m daemon

gateway: ## Run the pairing server on port 8080
	@$(GATEWAY) bootRun

controller: ## Build and install the driver application on a plugged device
	@$(CONTROLLER) installDebug

# --- checks ---------------------------------------------------------------

check: contract typecheck test ## Everything that must pass before handing back

test: test-gateway test-controller ## Run the test suites of both Kotlin projects

test-gateway: ## Run the pairing server tests
	@$(GATEWAY) test

test-controller: ## Run the driver tests on the JVM, without an emulator
	@$(CONTROLLER) testDebugUnitTest

typecheck: proto ## Run mypy --strict on the daemon and the contract
	@cd daemon && uv run mypy --strict src ../contract/protocol_ref.py

# --- housekeeping ---------------------------------------------------------

clean: ## Remove the generated code and the build directories
	@rm -f contract/rc_pb2.py contract/rc_pb2.pyi
	@$(GATEWAY) clean --quiet
	@$(CONTROLLER) clean --quiet
	@echo "cleaned"
