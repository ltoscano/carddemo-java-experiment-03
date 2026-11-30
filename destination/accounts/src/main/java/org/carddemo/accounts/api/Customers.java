package org.carddemo.accounts.api;

import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileResult;

/** Reading the customer master (AWS.M2.CARDDEMO.CUSTDATA.VSAM.KSDS) for authorizations and export-import (interfaces.md, rows 3, 6). */
public interface Customers {

    /** READ by customer id: COPAUA0C ({@code app-authorization-ims-db2-mq/cbl/COPAUA0C.cbl:573}), COPAUS0C ({@code COPAUS0C.cbl:920}). */
    FileResult<Customer> readByCustomerId(long customerId);

    /** Every customer in customer-id order, from the first: CBEXPORT ({@code app/cbl/CBEXPORT.cbl:260}). */
    Browse<Customer> browseByCustomerId();
}
