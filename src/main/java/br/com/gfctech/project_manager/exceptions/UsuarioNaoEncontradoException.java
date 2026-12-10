package br.com.gfctech.project_manager.exceptions;

public class UsuarioNaoEncontradoException extends ResourceNotFoundException {

    public UsuarioNaoEncontradoException(String message) {
        super(message);
    }
}
