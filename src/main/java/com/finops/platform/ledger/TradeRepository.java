package com.finops.platform.ledger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradeRepository extends JpaRepository<Trade, Long> {

    Optional<Trade> findByIdempotencyKey(String idempotencyKey);

    List<Trade> findByTradeIdOrderByLedgerSeqAsc(String tradeId);

    @Query("""
            SELECT t FROM Trade t
            WHERE t.timestamp.eventTime <= :asOfEventTime
              AND t.timestamp.recordedTime <= :asOfRecordedTime
            ORDER BY t.ledgerSeq ASC
            """)
    List<Trade> findForBitemporalReplay(
            @Param("asOfEventTime") Instant asOfEventTime,
            @Param("asOfRecordedTime") Instant asOfRecordedTime);

    @Query("""
            SELECT t FROM Trade t
            WHERE t.accountId = :accountId
              AND t.timestamp.eventTime <= :asOfEventTime
              AND t.timestamp.recordedTime <= :asOfRecordedTime
            ORDER BY t.ledgerSeq ASC
            """)
    List<Trade> findForAccountBitemporalReplay(
            @Param("accountId") String accountId,
            @Param("asOfEventTime") Instant asOfEventTime,
            @Param("asOfRecordedTime") Instant asOfRecordedTime);

    default BigDecimal signedQuantity(Trade trade) {
        return trade.getSide() == Side.BUY ? trade.getQuantity() : trade.getQuantity().negate();
    }
}
