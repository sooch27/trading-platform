SHELL := /bin/bash

PKG         ?= ./internal/engine
BENCH       ?= .
CPUS        ?= 1,2,4,8,16
COUNT       ?= 6
PROFILE_CPU ?= 8
FUZZTIME    ?= 30s
OUT         := out

.PHONY: test race vet fmt check fuzz bench profile flame contention clean

test:
	go test ./...

race:
	go test -race -count=1 ./...

vet:
	go vet ./...

fmt:
	gofmt -l -w .

# Fails on unformatted files, vet findings, test failures or data races.
check: vet race
	@unformatted="$$(gofmt -l .)"; if [ -n "$$unformatted" ]; then echo "gofmt needed: $$unformatted"; exit 1; fi

fuzz:
	go test -run '^$$' -fuzz . -fuzztime $(FUZZTIME) ./internal/orderbook

bench:
	@mkdir -p $(OUT)
	set -o pipefail; go test -run '^$$' -bench '$(BENCH)' -benchmem -cpu=$(CPUS) -count=$(COUNT) $(PKG) | tee $(OUT)/bench.txt

# CPU profile. Narrow it to one case, e.g. make profile BENCH='Submit/actor/symbols=64'
profile:
	@mkdir -p $(OUT)
	go test -run '^$$' -bench '$(BENCH)' -benchmem -cpu=$(PROFILE_CPU) -o $(OUT)/bench.test -cpuprofile $(OUT)/cpu.prof $(PKG)

# Web UI for the CPU profile; pick View > Flame Graph.
flame:
	go tool pprof -http=localhost:8080 $(OUT)/bench.test $(OUT)/cpu.prof

# Lock and blocking profiles, kept apart so their overhead does not skew the CPU profile.
contention:
	@mkdir -p $(OUT)
	go test -run '^$$' -bench '$(BENCH)' -cpu=$(PROFILE_CPU) -o $(OUT)/bench.test -mutexprofile $(OUT)/mutex.prof -blockprofile $(OUT)/block.prof $(PKG)

clean:
	rm -rf $(OUT)
