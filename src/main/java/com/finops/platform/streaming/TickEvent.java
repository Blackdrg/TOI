package com.finops.platform.streaming;

public class TickEvent {
    private String symbol;
    private double price;
    private double bid;
    private double ask;
    private long seq;
    private long timestampMs;

    public void set(String symbol, double price, double bid, double ask, long seq, long timestampMs) {
        this.symbol = symbol;
        this.price = price;
        this.bid = bid;
        this.ask = ask;
        this.seq = seq;
        this.timestampMs = timestampMs;
    }

    public String getSymbol() { return symbol; }
    public double getPrice() { return price; }
    public double getBid() { return bid; }
    public double getAsk() { return ask; }
    public long getSeq() { return seq; }
    public long getTimestampMs() { return timestampMs; }
}
