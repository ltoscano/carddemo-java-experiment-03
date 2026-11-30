package org.carddemo.transactions.api;

import org.carddemo.sharedcore.file.Browse;

/** Reading the transaction master (AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS) for context export-import (interfaces.md, row 9). */
public interface Transactions {

    /** Every transaction in transaction-id order (EBCDIC), from the first: CBEXPORT ({@code app/cbl/CBEXPORT.cbl:448}). */
    Browse<Transaction> browseByTransactionId();
}
