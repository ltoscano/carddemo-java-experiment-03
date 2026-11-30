package org.carddemo.cards.api;

import org.carddemo.sharedcore.file.Browse;

/** Reading the card master (AWS.M2.CARDDEMO.CARDDATA.VSAM.KSDS) for context export-import (interfaces.md, row 7). */
public interface Cards {

    /** Every card in card-number order (EBCDIC), from the first: CBEXPORT ({@code app/cbl/CBEXPORT.cbl:513}). */
    Browse<Card> browseByCardNumber();
}
