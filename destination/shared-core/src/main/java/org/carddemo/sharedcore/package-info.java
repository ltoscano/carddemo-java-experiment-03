/**
 * The shared core, the only code every context depends on: field codec ({@code codec}), comparators
 * ({@code compare}), record-file adapter ({@code file}), unit-of-work policy ({@code uow}) and the compiler-option
 * profile ({@code profile}). It knows no program, record or table of the application.
 */
package org.carddemo.sharedcore;
