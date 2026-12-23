package com.finops.platform.streaming;

import java.math.BigDecimal;

public class TickEvent {
    private String symbol;
    private BigDecimal price;
    private BigDecimal bid;
    private BigDecimal ask;
    private long seq;
    private long timestampMs;
    private String source;

    public void set(String symbol, BigDecimal price, BigDecimal bid, BigDecimal ask, long seq, long timestampMs, String source) {
        this.symbol = symbol;
        this.price = price;
        this.bid = bid;
        this.ask = ask;
        this.seq = seq;
        this.timestampMs = timestampMs;
        this.source = source;
    }

    public String getSymbol() { return symbol; }
    public BigDecimal getPrice() { return price; }
    public BigDecimal getBid() { return bid; }
    public BigDecimal getAsk() { return ask; }
    public long getSeq() { return seq; }
    public long getTimestampMs() { return timestampMs; }
    public String getSource() { return source; }
}
