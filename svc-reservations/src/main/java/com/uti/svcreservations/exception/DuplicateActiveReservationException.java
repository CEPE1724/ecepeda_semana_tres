package com.uti.svcreservations.exception;

public class DuplicateActiveReservationException extends RuntimeException {
    public DuplicateActiveReservationException(String message) {
        super(message);
    }
}
