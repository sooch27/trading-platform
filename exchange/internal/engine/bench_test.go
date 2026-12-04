package engine

import (
	"fmt"
	"math/rand/v2"
	"sync/atomic"
	"testing"
)

// clientsPerProc sets the number of concurrent clients: RunParallel starts
// clientsPerProc * GOMAXPROCS goroutines.
const clientsPerProc = 8

var symbolCounts = []int{1, 8, 64, 256}

// benchTarget is one engine implementation under test.
type benchTarget struct {
	name string
	// start builds an engine for symbols. submit sends one command and waits for
	// its result; it is called from many goroutines at once. stop shuts the
	// engine down.
	start func(b *testing.B, symbols []string) (submit func(symbol string, rng *rand.Rand), stop func())
}

// benchTargets is filled in at step f, once both engines exist.
var benchTargets []benchTarget

func BenchmarkSubmit(b *testing.B) {
	if len(benchTargets) == 0 {
		b.Skip("no engines registered yet")
	}
	for _, target := range benchTargets {
		for _, n := range symbolCounts {
			b.Run(fmt.Sprintf("%s/symbols=%d", target.name, n), func(b *testing.B) {
				benchSubmit(b, target, makeSymbols(n))
			})
		}
	}
}

func benchSubmit(b *testing.B, target benchTarget, symbols []string) {
	submit, stop := target.start(b, symbols)
	defer stop()

	var clients atomic.Uint64
	b.SetParallelism(clientsPerProc)
	b.ReportAllocs()
	b.ResetTimer()
	b.RunParallel(func(pb *testing.PB) {
		// Each client has its own seeded source: reproducible, and no shared lock.
		rng := rand.New(rand.NewPCG(clients.Add(1), 0))
		for pb.Next() {
			submit(symbols[rng.IntN(len(symbols))], rng)
		}
	})
	b.StopTimer()
}

func makeSymbols(n int) []string {
	symbols := make([]string, n)
	for i := range symbols {
		symbols[i] = fmt.Sprintf("SYM%03d", i)
	}
	return symbols
}
