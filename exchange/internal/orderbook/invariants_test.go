package orderbook

import "testing"

// checkInvariants fails the test if the book's structures disagree with each
// other. Call it at the end of every test that changes the book.
func checkInvariants(t *testing.T, b *Book) {
	t.Helper()

	seen := make(map[*restingOrder]bool) // every order reached by walking a queue
	checkSide(t, "bids", &b.bids, Buy, b.orders, seen)
	checkSide(t, "asks", &b.asks, Sell, b.orders, seen)

	for id, r := range b.orders {
		if r.id != id {
			t.Errorf("b.orders[%q] holds order %q", id, r.id)
		}
		if !seen[r] {
			t.Errorf("order %q is in b.orders but in no queue", id)
		}
	}
}

func checkSide(t *testing.T, name string, s *bookSide, want Side, orders map[OrderID]*restingOrder, seen map[*restingOrder]bool) {
	t.Helper()

	if len(s.levels) != len(s.prices) {
		t.Errorf("%s: %d levels but %d prices", name, len(s.levels), len(s.prices))
	}
	for i := 1; i < len(s.prices); i++ {
		if s.prices[i-1] >= s.prices[i] {
			t.Errorf("%s: prices are not strictly ascending: %v", name, s.prices)
			break
		}
	}

	for _, price := range s.prices {
		level := s.levels[price]
		if level == nil {
			t.Errorf("%s: price %d has no level", name, price)
			continue
		}
		if level.price != price {
			t.Errorf("%s: level stored under %d says its price is %d", name, price, level.price)
		}
		if level.head == nil || level.tail == nil {
			t.Errorf("%s: level %d is empty", name, price)
			continue
		}
		if level.head.prev != nil {
			t.Errorf("%s: level %d: head has a prev", name, price)
		}
		if level.tail.next != nil {
			t.Errorf("%s: level %d: tail has a next", name, price)
		}

		var prev *restingOrder
		for r := level.head; r != nil; r = r.next {
			if seen[r] {
				t.Fatalf("%s: level %d: order %q is reached twice (a cycle?)", name, price, r.id)
			}
			if r.prev != prev {
				t.Errorf("%s: level %d: order %q has the wrong prev", name, price, r.id)
			}
			if r.level != level {
				t.Errorf("%s: level %d: order %q points at another level", name, price, r.id)
			}
			if r.side != want {
				t.Errorf("%s: level %d: order %q has side %v", name, price, r.id, r.side)
			}
			if orders[r.id] != r {
				t.Errorf("%s: level %d: order %q is queued but not in b.orders", name, price, r.id)
			}
			seen[r] = true
			prev = r
		}
		if prev != level.tail {
			t.Errorf("%s: level %d: tail is not the last order in the queue", name, price)
		}
	}
}
