package orderbook

import (
	"errors"
	"testing"
)

func TestSideString(t *testing.T) {
	tests := []struct {
		side Side
		want string
	}{
		{Buy, "BUY"},
		{Sell, "SELL"},
		{Side(0), "UNKNOWN"},
	}
	for _, tt := range tests {
		if got := tt.side.String(); got != tt.want {
			t.Errorf("Side(%d).String() = %q, want %q", tt.side, got, tt.want)
		}
	}
}

func TestOrderValidate(t *testing.T) {
	valid := Order{ID: "o1", Symbol: "BTC", Side: Buy, Type: Limit, Price: 100, Qty: 5}

	tests := []struct {
		name   string
		change func(o *Order)
		want   error
	}{
		{"valid limit", func(o *Order) {}, nil},
		{"valid market", func(o *Order) { o.Type, o.Price = Market, 0 }, nil},
		{"valid ioc", func(o *Order) { o.Type = IOC }, nil},

		{"missing id", func(o *Order) { o.ID = "" }, ErrMissingID},
		{"missing symbol", func(o *Order) { o.Symbol = "" }, ErrMissingSymbol},

		{"unset side", func(o *Order) { o.Side = 0 }, ErrInvalidSide},
		{"unknown side", func(o *Order) { o.Side = Side(99) }, ErrInvalidSide},
		{"unset type", func(o *Order) { o.Type = 0 }, ErrInvalidType},
		{"unknown type", func(o *Order) { o.Type = OrderType(99) }, ErrInvalidType},

		{"limit with zero price", func(o *Order) { o.Price = 0 }, ErrInvalidPrice},
		{"limit with negative price", func(o *Order) { o.Price = -1 }, ErrInvalidPrice},
		{"ioc with zero price", func(o *Order) { o.Type, o.Price = IOC, 0 }, ErrInvalidPrice},
		{"market with price", func(o *Order) { o.Type = Market }, ErrInvalidPrice},

		{"zero quantity", func(o *Order) { o.Qty = 0 }, ErrInvalidQty},
		{"negative quantity", func(o *Order) { o.Qty = -1 }, ErrInvalidQty},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			o := valid // a copy, so every case starts clean
			tt.change(&o)
			if err := o.Validate(); !errors.Is(err, tt.want) {
				t.Errorf("Validate() = %v, want %v", err, tt.want)
			}
		})
	}
}
