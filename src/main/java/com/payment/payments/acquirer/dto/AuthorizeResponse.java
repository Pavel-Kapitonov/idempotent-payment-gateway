package com.payment.payments.acquirer.dto;

import java.util.UUID;

public record AuthorizeResponse(String status, UUID operationId, String errorcode) {
}
