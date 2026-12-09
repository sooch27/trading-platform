package com.trading.orderservice.domain;

/**
 * Asset
 */
public record Asset(String code, int scale) {


    // validation
    public Asset {

        if (code == null) {
            throw new NullPointerException("Asset code cannot be null");
        }
        if ("USD".equals(code) && scale != 2) {
            throw new IllegalArgumentException("USD must have scale 2");
        }
        if ("BTC".equals(code) && scale != 8) {
            throw new IllegalArgumentException("BTC must have scale 8");
        }
        if ("EUR".equals(code) && scale != 2) {
            throw new IllegalArgumentException("EUR must have scale 2");
        }
        if (!"USD".equals(code) && !"BTC".equals(code) && !"EUR".equals(code)) {
            throw new IllegalArgumentException("Unsupported asset code");
        }
    }

    public static Asset of(String code) {
    return switch (code) {
        case "USD", "EUR" -> new Asset(code, 2);
        case "BTC" -> new Asset(code, 8);
        default -> throw new IllegalArgumentException("Unsupported asset code");
    };
}




}
