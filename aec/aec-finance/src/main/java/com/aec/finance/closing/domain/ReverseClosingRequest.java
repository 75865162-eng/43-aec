package com.aec.finance.closing.domain;

import lombok.Data;

@Data
class ReverseClosingRequest {
    private Long tenantId;
    private String period;
    private String operator;
    private String reason;
}