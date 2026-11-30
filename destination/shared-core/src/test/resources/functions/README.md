# Intrinsic functions, computed by COBOL

What the reference runtime (GnuCOBOL 3.2, image `carddemo-cobol-reference:local`, the compiler options of
`destination/tools/cobol-reference/vectors.sh`) answers for `FUNCTION TRIM`, `LENGTH`, `NUMVAL` and `NUMVAL-C` on
the argument shapes the online programs pass (issue #85): blanks, signs before and after, `CR` / `DB`, decimal
point, currency sign, group commas, LOW-VALUES, invalid text. `FunctionsReferenceTest` compares
`org.carddemo.sharedcore.codec.Functions` with every line of `output.txt`.

- `FUNCS.cbl`: reads `inputs.txt` (fixed columns, described at the top of the program), applies the function, and
  displays the input line and the result.
- `inputs.txt`: the inputs. A new input is a new line here, then the command below again.
- `output.txt`: the output of the command below, run on 2026-11-30 (standard error, which carries the line "program
  compiled against libxml" of the image, is left out).

From `destination/`:

```bash
docker compose --profile tools run --rm -T -v "$PWD/shared-core/src/test/resources/functions:/fn" -w /fn \
  --entrypoint sh cobol-reference -c \
  'cobc -x -free -std=ibm -fbinary-truncate -fsign=EBCDIC -fdefault-colseq=EBCDIC -o /tmp/funcs FUNCS.cbl &&
   DD_INFILE=/fn/inputs.txt /tmp/funcs' 2>/dev/null > shared-core/src/test/resources/functions/output.txt
```

What the run showed, beyond the valid forms:

- `NUMVAL` and `NUMVAL-C` read text that is not a valid number instead of refusing it: other characters are
  skipped (`12a` is 12, `1 2` is 12, `1,234` is 1234 for NUMVAL too, `abc` is 0), every `-` makes the value
  negative, a second decimal point is skipped (`1.2.3` is 1.23), `CR` or `DB` ends the reading. The two functions
  read every input of the file the same way. On z/OS the result for such text is undefined (Enterprise COBOL
  Language Reference, NUMVAL); the programs guard most uses (COACTUPC with TEST-NUMVAL-C, COTRTUPC and COTRN02C
  with a numeric test first), COPAUA0C:377 and CORPT00C:305-326 do not.
- `TRIM` of spaces only has length 0; LOW-VALUES are not trimmed.
- `LENGTHV`: `FUNCTION LENGTH(WS-ARG(1:WS-W))` answers 40, the length of the whole field, not WS-W; a separate
  check showed the same for a constant reference modification, `FUNCTION LENGTH(WS-ARG(1:10))`, while
  `LENGTH OF` and LENGTH of a field of 10 characters answer 10. On z/OS the length of a reference-modified argument is
  the length of the reference (Enterprise COBOL Language Reference, LENGTH; not verified by execution). No program
  applies LENGTH to a reference modification (they apply it to a field, or to FUNCTION TRIM of one, whose length is
  right), so `Functions.length` follows z/OS and the field case; the LENGTHV line is kept as a record of the runtime.
  TRIM itself takes the reference modification as written (`ab  cd` cut to 3 gives `ab`).
