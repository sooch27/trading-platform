package com.trading.orderservice.domain;

public sealed interface AccountOwner permits CustomerOwner, SystemOwner {

}
