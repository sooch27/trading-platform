package orderbook

import "errors"

// Price is a price in ticks.
type Price int64

// Qty is a quantity in lots.
type Qty int64

type OrderID string

type Side uint8

const (
	Buy Side = iota + 1 // iota counts up: Buy = 1, Sell = 2. 0 means "not set"
	Sell
)

func (s Side) String() string { // a method on Side
	switch s {
	case Buy:
		return "BUY"
	case Sell:
		return "SELL"
	default:
		return "UNKNOWN"
	}
}

type OrderType uint8

const (
	Limit OrderType = iota + 1 // iota counts up: Limit = 1, Market = 2. 0 means "not set"
	Market
	IOC // Immediate-Or-Cancel
)

// Order is what a caller submits
type Order struct {
	ID     OrderID
	Symbol string
	Side   Side
	Type   OrderType
	Price  Price
	Qty    Qty
}

var (
	ErrMissingID     = errors.New("missing order ID")
	ErrMissingSymbol = errors.New("missing order symbol")
	ErrInvalidSide   = errors.New("invalid side")
	ErrInvalidType   = errors.New("invalid order type")
	ErrInvalidPrice  = errors.New("invalid price")
	ErrInvalidQty    = errors.New("invalid quantity")
)

// Validate reports the first rule the order breaks, or nil if it is valid
func (o Order) Validate() error {
	if o.ID == "" {
		return ErrMissingID
	}
	if o.Symbol == "" {
		return ErrMissingSymbol
	}
	if o.Side != Buy && o.Side != Sell {
		return ErrInvalidSide
	}
	switch o.Type {
	case Limit, IOC:
		if o.Price <= 0 {
			return ErrInvalidPrice
		}
	case Market:
		if o.Price != 0 {
			return ErrInvalidPrice
		}
	default:
		return ErrInvalidType
	}
	if o.Qty <= 0 {
		return ErrInvalidQty
	}
	return nil
}

// Trade is one match between a resting (maker) and an incoming (taker) order
type Trade struct {
	MakerID OrderID
	TakerID OrderID
	Price   Price // the maker's price
	Qty     Qty
	Seq     uint64 // order of trades in this symbol's trade history
}

type Status uint8

const (
	StatusResting  Status = iota + 1 // remainder is on the book
	StatusFilled                     // nothing remains
	StatusCanceled                   // remainder was discarded
)

// Result tells the incoming order's owner what happened
type Result struct {
	OrderID   OrderID
	Status    Status
	Filled    Qty // quantity that was filled
	Remaining Qty // quantity that remains unfilled
	Trades    []Trade
}
