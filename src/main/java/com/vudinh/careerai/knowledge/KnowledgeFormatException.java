package com.vudinh.careerai.knowledge;

/** Thrown at startup when a knowledge file is malformed; the application refuses to start on bad evidence. */
public class KnowledgeFormatException extends RuntimeException {

    public KnowledgeFormatException(String message) {
        super(message);
    }
}
