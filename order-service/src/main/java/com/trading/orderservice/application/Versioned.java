package com.trading.orderservice.application;

/** A loaded value plus the persistence version it was read at. Keeps the version out of the domain (ADR 0006). */
public record Versioned<T>(T value, long version) {
}
