package org.carddemo.transactions.api;

import java.math.BigDecimal;

/** A record of the transaction master ({@code legacy/app/cpy/CVTRA05Y.cpy}, 350 bytes; FILLER X(20) not carried). */
public record Transaction(
        /** TRAN-ID X(16). */
        String transactionId,
        /** TRAN-TYPE-CD X(02). */
        String typeCode,
        /** TRAN-CAT-CD 9(04). */
        int categoryCode,
        String source,
        String description,
        /** TRAN-AMT S9(09)V99, scale 2. */
        BigDecimal amount,
        /** TRAN-MERCHANT-ID 9(09). */
        long merchantId,
        String merchantName,
        String merchantCity,
        String merchantZip,
        /** TRAN-CARD-NUM X(16). */
        String cardNumber,
        /** TRAN-ORIG-TS X(26), as stored. */
        String originTimestamp,
        /** TRAN-PROC-TS X(26), as stored. */
        String processingTimestamp) {
}
