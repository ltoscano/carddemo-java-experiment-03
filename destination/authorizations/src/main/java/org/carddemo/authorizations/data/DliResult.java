package org.carddemo.authorizations.data;

import java.util.Optional;

/**
 * The answer to a get call (GU, GN, GNP): the status code ({@link DliStatus}) and, when it is {@link DliStatus#OK},
 * the bytes of the segment the program reads INTO its I/O area. On any other status the I/O area is left as it was,
 * so there is no segment.
 */
public record DliResult(String status, Optional<byte[]> segment) {

    public DliResult {
        segment = segment.map(byte[]::clone);
    }

    static DliResult found(byte[] segment) {
        return new DliResult(DliStatus.OK, Optional.of(segment));
    }

    static DliResult none(String status) {
        return new DliResult(status, Optional.empty());
    }

    public boolean ok() {
        return DliStatus.OK.equals(status);
    }

    @Override
    public Optional<byte[]> segment() {
        return segment.map(byte[]::clone);
    }
}
