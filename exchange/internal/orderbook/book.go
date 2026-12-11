package orderbook

import (
	"errors"
	"slices"
)

var (
	ErrDuplicateID  = errors.New("duplicate order id")
	ErrNotLimit     = errors.New("only limit orders can rest on the book")
	ErrUnknownOrder = errors.New("unknown order id")
)

// restingOrder is the book's own record of an order waiting to be matched

type restingOrder struct {
	id         OrderID
	side       Side
	remaining  Qty
	level      *priceLevel
	prev, next *restingOrder
}

// priceLevel is the queue of orders at one price, oldest first
type priceLevel struct {
	price      Price
	head, tail *restingOrder
}

// bookSide holds either the bids or the asks
type bookSide struct {
	levels map[Price]*priceLevel //find level by its price
	prices []Price               //sorted list of prices for this side of the book
}

// Book is the order book for one symbol. It is not safe for concurrent use.
type Book struct {
	bids, asks bookSide
	orders     map[OrderID]*restingOrder // find any order by ID
}

// NewBook returns an empty book.
func NewBook() *Book {
	return &Book{
		bids:   bookSide{levels: make(map[Price]*priceLevel)},
		asks:   bookSide{levels: make(map[Price]*priceLevel)},
		orders: make(map[OrderID]*restingOrder),
	}
}

// sideFor returns the half of the book that holds orders on side s
func (b *Book) sideFor(s Side) *bookSide {
	if s == Buy {
		return &b.bids // real bids, not the copy
	}
	return &b.asks
}

// levelAt returns the queue at price, creating it if there is none

func (s *bookSide) levelAt(price Price) *priceLevel {
	if level, ok := s.levels[price]; ok {
		return level
	}

	level := &priceLevel{price: price}
	s.levels[price] = level

	i, _ := slices.BinarySearch(s.prices, price)
	s.prices = slices.Insert(s.prices, i, price)
	return level
}

// push puts o at the back of the queue.
func (l *priceLevel) push(o *restingOrder) {
	o.level = l
	o.prev = l.tail

	if l.tail == nil {
		l.head = o // the queue was empty
	} else {
		l.tail.next = o
	}
	l.tail = o
}

// add puts a limit order on the book without matching it.
func (b *Book) add(o Order) error {
	if err := o.Validate(); err != nil {
		return err
	}
	if o.Type != Limit {
		return ErrNotLimit
	}
	if _, exists := b.orders[o.ID]; exists {
		return ErrDuplicateID
	}

	resting := &restingOrder{id: o.ID, side: o.Side, remaining: o.Qty}
	b.sideFor(o.Side).levelAt(o.Price).push(resting)
	b.orders[o.ID] = resting
	return nil

}

// BestBid returns the highest bid, and false if there are no bids.
func (b *Book) BestBid() (Price, bool) {
	n := len(b.bids.prices)
	if n == 0 {
		return 0, false
	}
	return b.bids.prices[n-1], true
}

// BestAsk returns the lowest ask, and false if there are no asks.
func (b *Book) BestAsk() (Price, bool) {
	if len(b.asks.prices) == 0 {
		return 0, false
	}
	return b.asks.prices[0], true
}

// Cancel removes a resting order and returns the quantity that was still open.
// It returns ErrUnknownOrder if the order is not on the book.
func (b *Book) Cancel(id OrderID) (Qty, error) {
	r, ok := b.orders[id]
	if !ok {
		return 0, ErrUnknownOrder
	}
	level := r.level

	if r.prev == nil {
		level.head = r.next
	} else {
		r.prev.next = r.next
	}
	if r.next == nil {
		level.tail = r.prev
	} else {
		r.next.prev = r.prev
	}
	r.prev, r.next = nil, nil

	if level.head == nil {
		s := b.sideFor(r.side)
		delete(s.levels, level.price)
		i, _ := slices.BinarySearch(s.prices, level.price)
		s.prices = slices.Delete(s.prices, i, i+1)
	}

	delete(b.orders, id)
	return r.remaining, nil
}
