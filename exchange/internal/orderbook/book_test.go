package orderbook

import (
	"errors"
	"slices"
	"testing"
)

// limit builds a valid limit order so each test shows only what matters for that test.
func limit(id OrderID, side Side, price Price, qty Qty) Order {
	return Order{
		ID:     id,
		Symbol: "BTC",
		Side:   side,
		Type:   Limit,
		Price:  price,
		Qty:    qty,
	}
}

func mustAdd(t *testing.T, b *Book, orders ...Order) {
	t.Helper()
	for _, o := range orders {
		if err := b.add(o); err != nil {
			t.Fatal(err)
		}
	}
	checkInvariants(t, b)
}

func TestBestPrices(t *testing.T) {
	b := NewBook()
	if price, ok := b.BestBid(); ok {
		t.Errorf("empty book: BestBid() = %d, true; want false", price)
	}

	mustAdd(t, b,
		limit("b1", Buy, 99, 5),
		limit("b2", Buy, 101, 5),
		limit("b3", Buy, 100, 5),
		limit("a1", Sell, 105, 5),
		limit("a2", Sell, 103, 5),
		limit("a3", Sell, 104, 5),
	)

	if price, ok := b.BestBid(); !ok || price != 101 {
		t.Errorf("BestBid() = %d, %t; want 101, true", price, ok)
	}
	if price, ok := b.BestAsk(); !ok || price != 103 {
		t.Errorf("BestAsk() = %d, %t; want 103, true", price, ok)
	}
}

func TestAddRejects(t *testing.T) {
	tests := []struct {
		name  string
		order Order
		want  error
	}{
		{"duplicate id", limit("b1", Buy, 100, 5), ErrDuplicateID},
		{"market order", Order{ID: "m1", Symbol: "BTC", Side: Buy, Type: Market, Qty: 5}, ErrNotLimit},
		{"invalid order", limit("b2", Buy, 100, 0), ErrInvalidQty},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			b := NewBook()
			mustAdd(t, b, limit("b1", Buy, 100, 5))
			if err := b.add(tt.order); !errors.Is(err, tt.want) {
				t.Errorf("add() = %v, want %v", err, tt.want)
			}
		})
	}
}

func TestSamePriceKeepsArrivalOrder(t *testing.T) {
	b := NewBook()
	mustAdd(t, b,
		limit("b1", Buy, 100, 5),
		limit("b2", Buy, 100, 5),
		limit("b3", Buy, 100, 5),
	)
	if n := len(b.bids.prices); n != 1 {
		t.Errorf("len(b.bids.prices) = %d; want 1", n)
	}
	var got []OrderID
	// start at `head`, follow `next`, stop at `nil`
	// Go uses `for` for every kind of loop
	for o := b.bids.levels[100].head; o != nil; o = o.next {
		got = append(got, o.id)
	}
	if want := []OrderID{"b1", "b2", "b3"}; !slices.Equal(got, want) {
		t.Errorf("queue = %v, want %v", got, want)
	}
}

// bidQueue returns the IDs waiting at a bid price, oldest first
func bidQueue(b *Book, price Price) []OrderID {
	level := b.bids.levels[price]
	if level == nil {
		return nil
	}
	var ids []OrderID
	for r := level.head; r != nil; r = r.next {
		ids = append(ids, r.id)
	}
	return ids
}

// mustCancel cancels id and checks the quantity that comes back.
func mustCancel(t *testing.T, b *Book, id OrderID, wantQty Qty) {
	t.Helper()
	got, err := b.Cancel(id)
	if err != nil {
		t.Fatalf("Cancel(%q) error = %v", id, err)
	}
	if got != wantQty {
		t.Errorf("Cancel(%q) = %d, want %d", id, got, wantQty)
	}
}

func TestCancelOnlyOrder(t *testing.T) {
	b := NewBook()
	mustAdd(t, b, limit("b1", Buy, 100, 5))

	mustCancel(t, b, "b1", 5)

	if price, ok := b.BestBid(); ok {
		t.Errorf("BestBid() = %d, true; want false", price)
	}
	if _, ok := b.bids.levels[100]; ok {
		t.Error("the level at 100 is still in b.bids.levels")
	}
	checkInvariants(t, b)
}

func TestCancelBestPriceFallsBack(t *testing.T) {
	b := NewBook()
	mustAdd(t, b,
		limit("b1", Buy, 99, 5),
		limit("b2", Buy, 101, 5),
		limit("b3", Buy, 100, 5),
		limit("a1", Sell, 105, 5),
		limit("a2", Sell, 103, 5),
		limit("a3", Sell, 104, 5),
	)

	mustCancel(t, b, "b2", 5) // the best bid
	mustCancel(t, b, "a2", 5) // the best ask

	if price, ok := b.BestBid(); !ok || price != 100 {
		t.Errorf("BestBid() = %d, %t; want 100, true", price, ok)
	}
	if price, ok := b.BestAsk(); !ok || price != 104 {
		t.Errorf("BestAsk() = %d, %t; want 104, true", price, ok)
	}
	checkInvariants(t, b)
}

func TestCancelFromQueue(t *testing.T) {
	tests := []struct {
		name    string
		cancel  OrderID
		wantQty Qty
		want    []OrderID
	}{
		{"head", "b1", 5, []OrderID{"b2", "b3"}},
		{"middle", "b2", 6, []OrderID{"b1", "b3"}},
		{"tail", "b3", 7, []OrderID{"b1", "b2"}},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			b := NewBook()
			mustAdd(t, b,
				limit("b1", Buy, 100, 5),
				limit("b2", Buy, 100, 6),
				limit("b3", Buy, 100, 7),
			)

			mustCancel(t, b, tt.cancel, tt.wantQty)

			if got := bidQueue(b, 100); !slices.Equal(got, tt.want) {
				t.Errorf("queue = %v, want %v", got, tt.want)
			}
			if price, ok := b.BestBid(); !ok || price != 100 {
				t.Errorf("BestBid() = %d, %t; want 100, true", price, ok)
			}
			checkInvariants(t, b)
		})
	}
}

func TestCancelUnknownID(t *testing.T) {
	b := NewBook()
	mustAdd(t, b, limit("b1", Buy, 100, 5))

	got, err := b.Cancel("nope")
	if !errors.Is(err, ErrUnknownOrder) {
		t.Errorf("Cancel() error = %v, want %v", err, ErrUnknownOrder)
	}
	if got != 0 {
		t.Errorf("Cancel() = %d, want 0", got)
	}
	if q := bidQueue(b, 100); !slices.Equal(q, []OrderID{"b1"}) {
		t.Errorf("queue = %v, want [b1]", q)
	}
	checkInvariants(t, b)
}

func TestCancelTwice(t *testing.T) {
	b := NewBook()
	mustAdd(t, b,
		limit("b1", Buy, 100, 5),
		limit("b2", Buy, 100, 5),
	)
	mustCancel(t, b, "b1", 5)

	if _, err := b.Cancel("b1"); !errors.Is(err, ErrUnknownOrder) {
		t.Errorf("second Cancel() error = %v, want %v", err, ErrUnknownOrder)
	}
	if q := bidQueue(b, 100); !slices.Equal(q, []OrderID{"b2"}) {
		t.Errorf("queue = %v, want [b2]", q)
	}
	checkInvariants(t, b)
}
