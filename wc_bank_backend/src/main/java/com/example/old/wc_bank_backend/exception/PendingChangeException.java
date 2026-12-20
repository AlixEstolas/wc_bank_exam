package com.example.old.wc_bank_backend.exception;

public class PendingChangeException extends Exception{

    public PendingChangeException() {
        super("Ongoing Status/Control Change");
    }
}
