package com.finops.platform.connectors;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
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
import quickfix.field.AvgPx;
import quickfix.field.ClOrdID;
import quickfix.field.CumQty;
import quickfix.field.ExecID;
import quickfix.field.ExecType;
import quickfix.field.LastPx;
import quickfix.field.LastQty;
import quickfix.field.LeavesQty;
import quickfix.field.OrdStatus;
import quickfix.field.OrderQty;
import quickfix.field.Price;
import quickfix.field.Side;
import quickfix.field.Symbol;
import quickfix.field.Text;
import quickfix.fix44.ExecutionReport;
import quickfix.fix44.NewOrderSingle;

/**
 * QuickFIX/J session adapter for broker/venue FIX 4.4 connectivity.
 */
@Component
public class FixOrderGateway implements Application {

    private static final Logger log = LoggerFactory.getLogger(FixOrderGateway.class);

    private final ObjectProvider<FixExecutionReportListener> listeners;

    public FixOrderGateway() {
        this.listeners = null;
    }

    @Autowired
    public FixOrderGateway(ObjectProvider<FixExecutionReportListener> listeners) {
        this.listeners = listeners;
    }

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
        if (listeners != null) {
            listeners.orderedStream().forEach(l -> l.onSessionLogon(sessionId.toString()));
        }
    }

    @Override
    public void onLogout(SessionID sessionId) {
        log.info("FIX logout: {}", sessionId);
        if (listeners != null) {
            listeners.orderedStream().forEach(l -> l.onSessionLogout(sessionId.toString()));
        }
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
        if (message instanceof ExecutionReport er && listeners != null) {
            String clOrdId = er.isSetField(ClOrdID.FIELD) ? er.getString(ClOrdID.FIELD) : null;
            String execId = er.isSetField(ExecID.FIELD) ? er.getString(ExecID.FIELD) : null;
            char execType = er.isSetField(ExecType.FIELD) ? er.getChar(ExecType.FIELD) : ExecType.NEW;
            char ordStatus = er.isSetField(OrdStatus.FIELD) ? er.getChar(OrdStatus.FIELD) : OrdStatus.NEW;
            BigDecimal lastQty = er.isSetField(LastQty.FIELD)
                    ? BigDecimal.valueOf(er.getDouble(LastQty.FIELD))
                    : (er.isSetField(CumQty.FIELD) ? BigDecimal.valueOf(er.getDouble(CumQty.FIELD)) : BigDecimal.ZERO);
            BigDecimal lastPx = er.isSetField(LastPx.FIELD)
                    ? BigDecimal.valueOf(er.getDouble(LastPx.FIELD))
                    : (er.isSetField(AvgPx.FIELD) ? BigDecimal.valueOf(er.getDouble(AvgPx.FIELD)) : BigDecimal.ZERO);
            BigDecimal leavesQty = er.isSetField(LeavesQty.FIELD)
                    ? BigDecimal.valueOf(er.getDouble(LeavesQty.FIELD))
                    : BigDecimal.ZERO;
            String text = er.isSetField(Text.FIELD) ? er.getString(Text.FIELD) : null;
            String venue = sessionId != null ? sessionId.getTargetCompID() : "FIX_VENUE";

            FixExecutionReportEvent event = new FixExecutionReportEvent(
                    sessionId != null ? sessionId.toString() : "UNKNOWN",
                    clOrdId, execId, execType, ordStatus, lastQty, lastPx, leavesQty, venue, text);
            listeners.orderedStream().forEach(l -> l.onExecutionReport(event));
        }
    }
}
