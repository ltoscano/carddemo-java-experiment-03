/**
 * The keyed files of the legacy (VSAM KSDS) on the tables of the loader: the one implementation of
 * {@link org.carddemo.sharedcore.file.KeyedFile} and {@link org.carddemo.sharedcore.file.Browse} on PostgreSQL that
 * every context uses (decision M44). A context describes each table it owns in a {@link
 * org.carddemo.sharedcore.file.table.TableLayout} (columns, {@link org.carddemo.sharedcore.file.table.TableKey key},
 * alternate index, FILLER bytes) and builds a {@link org.carddemo.sharedcore.file.table.KeyedTable} under the name its
 * program uses for the file. Nothing here knows a table of the application.
 */
package org.carddemo.sharedcore.file.table;
