package com.finops.platform.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import quickfix.Application;
import quickfix.DoNotSend;
import quickfix.FieldNotFound;
import quickfix.IncorrectDataFormat;
import quickfix.IncorrectTagValue;
import quickfix.Message;
import quickfix.RejectLogon;
import quickfix.SessionID;
import quickfix.UnsupportedMessageType;
import quickfix.field.ClOrdID;
import quickfix.field.OrderQty;
import quickfix.field.Price;
import quickfix.field.Side;
import quickfix.field.Symbol;
import quickfix.fix44.NewOrderSingle;

/**
 * QuickFIX/J session adapter for broker/venue FIX 4.4 connectivity.
 */
@Component
public class FixOrderGateway implements Application {

    private static final Logger log = LoggerFactory.getLogger(FixOrderGateway.class);

    public NewOrderSingle buildNewOrderSingle(String clOrdId, String symbol, char fixSide, double qty, double price) {
        NewOrderSingle msg = new NewOrderSingle(
                new ClOrdID(clOrdId),
                new Side(fixSide),
                new quickfix.field.TransactTime(),
                new quickfix.field.OrdType(quickfix.field.OrdType.LIMIT));
        msg.set(new Symbol(symbol));
        msg.set(new OrderQty(qty));
        msg.set(new Price(price));
        return msg;
    }

    @Override
    public void onCreate(SessionID sessionId) {
        log.info("FIX session created: {}", sessionId);
    }

    @Override
    public void onLogon(SessionID sessionId) {
        log.info("FIX logon: {}", sessionId);
    }

    @Override
    public void onLogout(SessionID sessionId) {
        log.info("FIX logout: {}", sessionId);
    }

    @Override
    public void toAdmin(Message message, SessionID sessionId) {
    }

    @Override
    public void fromAdmin(Message message, SessionID sessionId)
            throws FieldNotFound, IncorrectDataFormat, IncorrectTagValue, RejectLogon {
    }

    @Override
    public void toApp(Message message, SessionID sessionId) throws DoNotSend {
    }

    @Override
    public void fromApp(Message message, SessionID sessionId)
            throws FieldNotFound, IncorrectDataFormat, IncorrectTagValue, UnsupportedMessageType {
        log.info("FIX inbound app message on {}: {}", sessionId, message);
    }
}
