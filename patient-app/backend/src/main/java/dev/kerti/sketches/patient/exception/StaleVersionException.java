package dev.kerti.sketches.patient.exception;

public class StaleVersionException extends RuntimeException {

    public StaleVersionException() {
        super("Patient was changed by someone else");
    }
}
