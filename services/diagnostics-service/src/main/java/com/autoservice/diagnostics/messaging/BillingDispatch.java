package com.autoservice.diagnostics.messaging;

import com.autoservice.common.command.BillingDocumentCommand;

public record BillingDispatch(String queue, BillingDocumentCommand command) {
}
