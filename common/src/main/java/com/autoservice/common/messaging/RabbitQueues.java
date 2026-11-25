package com.autoservice.common.messaging;

public final class RabbitQueues {

    public static final String EXCHANGE = "autoservice.direct";
    public static final String DLX = "autoservice.dlx";

    public static final String PARTS_RESERVE = "parts.reserve.queue";
    public static final String PARTS_RELEASE = "parts.release.queue";
    public static final String PARTS_CONSUME = "parts.consume.queue";
    public static final String PARTS_REQUESTS_CLOSE = "parts.requests.close.queue";
    public static final String BILLING_ESTIMATE = "billing.estimate.queue";
    public static final String BILLING_INVOICE = "billing.invoice.queue";
    public static final String SUPPLIER_ORDER = "supplier.order.queue";

    public static final String DLQ_SUFFIX = ".dlq";

    private RabbitQueues() {
    }

    public static String dlq(String queue) {
        return queue + DLQ_SUFFIX;
    }
}