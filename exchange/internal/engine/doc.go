// Package engine runs order books for many symbols: a goroutine per symbol, and a
// single-mutex baseline to compare it against.
package engine
