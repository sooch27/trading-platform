# Go idioms

Format: **idiom** (what to do) / *avoid* (the habit it replaces) / where it showed up.

## M5-core – types

- **Named types for units** (`type Price int64`) / *avoid* bare `int64` for different meanings.
- **Enums as `const` with `iota + 1`**, leaving 0 as "unset" / *avoid* a zero value that means something.
- **Validate enum values by allowlist** (`default` returns an error) / *avoid* checking only for 0.
- **Sentinel errors named `ErrX`, tested with `errors.Is`** / *avoid* comparing error strings or panicking.
- **One `case` with several values** (`case Limit, IOC:`) and no `break` / *avoid* Java fall-through habits.
- **Doc comments start with the declared name** (`// Validate reports...`).
- **Table-driven tests with `t.Run`**, one table per behaviour / *avoid* a test function per case.
- **`got`/`want` in failure messages** / *avoid* "assertion failed".
- **US spelling `Canceled`**, as in `context.Canceled`.
- **`var ( ... )` groups declarations**; braces are for blocks and types.
