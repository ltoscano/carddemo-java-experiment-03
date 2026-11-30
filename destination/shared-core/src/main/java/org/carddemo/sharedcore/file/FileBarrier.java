package org.carddemo.sharedcore.file;

/**
 * Decision S5: the jobs that closed and reopened the online files around the batch window
 * ({@code legacy/app/jcl/CLOSEFIL.jcl:26-30}, OPENFIL) set and clear a flag per file. While a file is closed, online
 * access to it answers {@link FileCondition#NOT_OPEN}, the response the programs already handle.
 */
public interface FileBarrier {

    boolean isOpenForOnline(String fileName);

    /** CEMT SET FIL(name) CLO. */
    void close(String fileName);

    /** CEMT SET FIL(name) OPE. */
    void open(String fileName);
}
