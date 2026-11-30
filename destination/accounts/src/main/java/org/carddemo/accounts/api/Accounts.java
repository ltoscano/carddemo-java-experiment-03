package org.carddemo.accounts.api;

import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileResult;

/** Reading the account master (AWS.M2.CARDDEMO.ACCTDATA.VSAM.KSDS) for authorizations, export-import, transactions (interfaces.md, rows 2, 5, 10). */
public interface Accounts {

    /**
     * READ by account id: COPAUA0C ({@code app-authorization-ims-db2-mq/cbl/COPAUA0C.cbl:525}), COPAUS0C
     * ({@code COPAUS0C.cbl:869}), CBACT04C ({@code app/cbl/CBACT04C.cbl:373}), CBTRN02C ({@code CBTRN02C.cbl:395}),
     * COBIL00C ({@code COBIL00C.cbl:345}, to show the balance). NORMAL or NOT_FOUND (NOT_OPEN online while closed).
     */
    FileResult<Account> readByAccountId(long accountId);

    /** Every account in account-id order, from the first: CBEXPORT ({@code CBEXPORT.cbl:329}). */
    Browse<Account> browseByAccountId();
}
