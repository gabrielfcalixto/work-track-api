package br.com.gfctech.project_manager.exceptions;

/** Regra de negócio violada. Vira 422 na API. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
